package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import java.util.Locale

data class DailyWorkloadBar(
    val date: AppDate,
    val dayLabel: String,
    val exams: Int,
    val homework: Int,
    val other: Int
) {
    val total: Int get() = exams + homework + other
}

@Immutable
data class SubjectGradeSummary(
    val subject: String,
    val gradedEvents: List<CalendarEvent>,
    val average: Double,
    val targetAverage: Double,
    val neededNextGrade: Double?,
    val statusMessage: String
)

@Immutable
data class GradeOverview(
    val overallAverage: Double?,
    val totalGradedCount: Int,
    val subjectSummaries: List<SubjectGradeSummary>
)

data class StudyStatsSummary(
    val totalEvents: Int,
    val totalTrackedTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,
    val completionRate: Float,
    val upcomingExamsCount: Int,
    val upcomingHomeworkCount: Int,
    val eventsNext7Days: Int,
    val nextExamTitle: String?,
    val nextExamDate: AppDate?,
    val nextExamDaysUntil: Int?,
    val dailyWorkload7Days: List<DailyWorkloadBar>,
    val categoryCounts: Map<EventCategory, Int>
)

object StudyStatsCalculator {

    fun compute(
        events: List<CalendarEvent>,
        today: AppDate = AppDate.today()
    ): StudyStatsSummary {
        val tracked = events.filter {
            it.categoryEnum == EventCategory.EXAM || it.categoryEnum == EventCategory.HOMEWORK
        }
        val completedCount = tracked.count { it.completed }
        val pendingCount = (tracked.size - completedCount).coerceAtLeast(0)
        val completionRate = if (tracked.isEmpty()) 1f else {
            completedCount.toFloat() / tracked.size.toFloat()
        }

        val upcomingPending = events
            .filter { !it.completed && it.endAppDate >= today }
            .sortedWith(
                compareBy<CalendarEvent> { it.startDate }
                    .thenBy { it.startTime ?: "00:00" }
            )

        val upcomingExams = upcomingPending.filter { it.categoryEnum == EventCategory.EXAM }
        val upcomingHomework = upcomingPending.filter { it.categoryEnum == EventCategory.HOMEWORK }

        val nextExam = upcomingExams.firstOrNull()
        val nextExamEffectiveDate = nextExam?.let {
            if (it.startAppDate < today) today else it.startAppDate
        }
        val nextExamDays = nextExamEffectiveDate?.let { AppDate.daysBetween(today, it).coerceAtLeast(0) }

        val windowEnd = today.plusDays(6)
        val eventsNext7 = events.count { ev ->
            !ev.completed && ev.endAppDate >= today && ev.startAppDate <= windowEnd
        }

        val bars = (0..6).map { offset ->
            val d = today.plusDays(offset)
            val dayEvents = events.filter { !it.completed && it.occursOn(d) }
            val label = when (offset) {
                0 -> "Oggi"
                1 -> "Dom"
                else -> AppDate.italianDayShort(d.dayOfWeek())
            }
            DailyWorkloadBar(
                date = d,
                dayLabel = label,
                exams = dayEvents.count { it.categoryEnum == EventCategory.EXAM },
                homework = dayEvents.count { it.categoryEnum == EventCategory.HOMEWORK },
                other = dayEvents.count {
                    it.categoryEnum == EventCategory.GENERAL || it.categoryEnum == EventCategory.BIRTHDAY
                }
            )
        }

        val categoryCounts = EventCategory.entries.associateWith { cat ->
            events.count { it.categoryEnum == cat }
        }

        return StudyStatsSummary(
            totalEvents = events.size,
            totalTrackedTasks = tracked.size,
            completedTasks = completedCount,
            pendingTasks = pendingCount,
            completionRate = completionRate,
            upcomingExamsCount = upcomingExams.size,
            upcomingHomeworkCount = upcomingHomework.size,
            eventsNext7Days = eventsNext7,
            nextExamTitle = nextExam?.title,
            nextExamDate = nextExamEffectiveDate,
            nextExamDaysUntil = nextExamDays,
            dailyWorkload7Days = bars,
            categoryCounts = categoryCounts
        )
    }

    fun computeGradesOverview(
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        defaultTarget: Double = 7.0
    ): GradeOverview {
        val graded = events.filter { ev ->
            val g = ev.grade
            g != null && g in 1.0..10.0
        }
        if (graded.isEmpty()) {
            return GradeOverview(
                overallAverage = null,
                totalGradedCount = 0,
                subjectSummaries = emptyList()
            )
        }

        val overall = graded.sumOf { it.grade!! } / graded.size.toDouble()

        val grouped = LinkedHashMap<String, MutableList<CalendarEvent>>()
        val canonicalNames = HashMap<String, String>()
        graded.sortedByDescending { it.startDate }.forEach { ev ->
            val resolvedSubject = ev.effectiveSubject()
                ?: SmartEventParser.detectSubject(ev.title, ev.categoryEnum)
                ?: "Generale"
            val key = resolvedSubject.lowercase(Locale.ITALIAN)
            if (key !in canonicalNames) canonicalNames[key] = resolvedSubject
            grouped.getOrPut(key) { mutableListOf() }.add(ev)
        }

        val summaries = grouped.entries.map { (key, list) ->
            val displayName = canonicalNames[key] ?: key
            val sum = list.sumOf { it.grade!! }
            val avg = sum / list.size.toDouble()
            val target = schedule.targetForSubject(displayName, defaultTarget)
            val needed = target * (list.size + 1) - sum
            val statusMessage = formatNeededGradeMessage(
                sum = sum,
                count = list.size,
                target = target,
                needed = needed
            )
            SubjectGradeSummary(
                subject = displayName,
                gradedEvents = list,
                average = avg,
                targetAverage = target,
                neededNextGrade = needed,
                statusMessage = statusMessage
            )
        }.sortedBy { it.subject }

        return GradeOverview(
            overallAverage = overall,
            totalGradedCount = graded.size,
            subjectSummaries = summaries
        )
    }

    fun formatNeededGradeMessage(
        sum: Double,
        count: Int,
        target: Double,
        needed: Double
    ): String {
        val targetStr = CalendarEvent.formatItalianGrade(target)
        return when {
            needed <= 1.0 ->
                "Obiettivo $targetStr al sicuro alla prossima verifica"
            needed > 10.0 -> {
                val maxNextAvg = (sum + 10.0) / (count + 1)
                val maxAvgStr = String.format(Locale.US, "%.2f", maxNextAvg).trimEnd('0').trimEnd('.')
                "Con 10 arrivi a $maxAvgStr (servirebbe ${String.format(Locale.US, "%.1f", needed)})"
            }
            else -> {
                val neededRounded = String.format(Locale.US, "%.2f", needed).trimEnd('0').trimEnd('.')
                "Prossimo voto per avere $targetStr: almeno $neededRounded"
            }
        }
    }

    fun filterEvents(
        events: List<CalendarEvent>,
        query: String,
        categoryFilter: EventCategory? = null,
        includeCompleted: Boolean = true,
        today: AppDate = AppDate.today()
    ): List<CalendarEvent> {
        val normalizedQuery = query.trim().lowercase(Locale.ITALIAN)
        val tokens = normalizedQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

        return events.asSequence()
            .filter { ev ->
                if (!includeCompleted && ev.completed) return@filter false
                if (categoryFilter != null && ev.categoryEnum != categoryFilter) return@filter false
                if (tokens.isEmpty()) return@filter true

                val haystack = buildString {
                    append(ev.title.lowercase(Locale.ITALIAN)).append(' ')
                    ev.effectiveSubject()?.let { append(it.lowercase(Locale.ITALIAN)).append(' ') }
                    ev.notes?.let { append(it.lowercase(Locale.ITALIAN)).append(' ') }
                    ev.parsedChecklist().forEach { append(it.text.lowercase(Locale.ITALIAN)).append(' ') }
                    append(ev.categoryEnum.labelItalian.lowercase(Locale.ITALIAN)).append(' ')
                    append(ev.startDate).append(' ')
                    append(ev.startAppDate.formatItalianFull().lowercase(Locale.ITALIAN)).append(' ')
                    append(ev.startAppDate.formatItalianShort().lowercase(Locale.ITALIAN))
                    ev.recurrenceLabel?.let { append(' ').append(it.lowercase(Locale.ITALIAN)) }
                }
                tokens.all { token -> haystack.contains(token) }
            }
            .sortedWith(
                compareByDescending<CalendarEvent> { !it.completed && evIsCurrentOrFuture(it, today) }
                    .thenBy { if (it.endAppDate >= today) it.startDate else "9999-99-99" }
                    .thenByDescending { if (it.endAppDate < today) it.startDate else "" }
                    .thenBy { it.startTime ?: "00:00" }
            )
            .toList()
    }

    private fun evIsCurrentOrFuture(ev: CalendarEvent, today: AppDate): Boolean =
        ev.endAppDate >= today
}
