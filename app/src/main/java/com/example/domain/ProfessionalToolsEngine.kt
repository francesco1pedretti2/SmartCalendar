package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.FlashcardItem
import com.example.data.StudyNoteItem
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

@Immutable
data class TimeConflict(
    val title: String,
    val startTime: AppTime,
    val endTime: AppTime,
    val isSchoolLesson: Boolean
)

@Immutable
data class FreeTimeSlot(
    val startTime: AppTime,
    val endTime: AppTime,
    val label: String
)

@Immutable
data class WeeklyLoadWarning(
    val weekStart: AppDate,
    val weekEnd: AppDate,
    val examsCount: Int,
    val homeworkCount: Int,
    val heavyDaysCount: Int,
    val isOverloaded: Boolean,
    val message: String
)

@Immutable
data class StudySlotCandidate(
    val date: AppDate,
    val startTime: AppTime,
    val endTime: AppTime
)

@Immutable
data class GradeSimulationResult(
    val currentAverage: Double?,
    val currentCount: Int,
    val simulatedGrades: List<Double>,
    val resultingAverage: Double?,
    val targetAverage: Double,
    val targetMet: Boolean,
    val remainingTestsCount: Int,
    val neededAverageOnRemaining: Double?,
    val statusText: String
)

enum class StressLevel(val labelItalian: String) {
    GREEN("Verde"),
    YELLOW("Giallo"),
    RED("Rosso")
}

@Immutable
data class StressDaySummary(
    val date: AppDate,
    val examsCount: Int,
    val homeworkCount: Int,
    val generalTimedCount: Int,
    val stressScore: Int,
    val level: StressLevel
)

@Immutable
data class RescheduleMove(
    val eventId: String,
    val eventTitle: String,
    val subject: String?,
    val fromDate: AppDate,
    val toDate: AppDate,
    val suggestedStartTime: AppTime?,
    val suggestedEndTime: AppTime?
)

@Immutable
data class StressRadar14Report(
    val days: List<StressDaySummary>,
    val week1Level: StressLevel,
    val week2Level: StressLevel,
    val peakDay: StressDaySummary?,
    val redDaysCount: Int,
    val yellowDaysCount: Int,
    val summaryMessage: String,
    val suggestedMoves: List<RescheduleMove>
)

@Immutable
data class BellSprintTarget(
    val subject: String,
    val reasonLabel: String,
    val relatedExamTitle: String? = null
)

@Immutable
data class BellSprintCard(
    val front: String,
    val back: String,
    val memoryTip: String = ""
)

@Immutable
data class RecoverySlotPick(
    val date: AppDate,
    val startTime: AppTime,
    val endTime: AppTime
)

@Immutable
data class DueFlashcardEntry(
    val noteId: String,
    val noteTitle: String,
    val subject: String,
    val card: FlashcardItem,
    val overdueDays: Int
)

@Immutable
data class SubjectRecoveryItem(
    val subject: String,
    val currentAverage: Double,
    val targetGrade: Double,
    val gradesCount: Int,
    val neededNextGradeForPass: Double?,
    val recommendedWeeklyHours: Int,
    val urgencyLabel: String
)

@Immutable
data class TermRecoveryPlan(
    val termEndDate: AppDate,
    val daysRemaining: Int,
    val items: List<SubjectRecoveryItem>,
    val summaryMessage: String
)

object ProfessionalToolsEngine {

    private const val DEFAULT_FIXED_EVENT_MINUTES = 45
    private const val MAX_DAY_MINUTES = 23 * 60 + 59

    fun findTimeConflicts(
        date: AppDate,
        startTime: AppTime,
        endTime: AppTime?,
        excludeEventId: String?,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ): List<TimeConflict> {
        val candidateStart = startTime.toTotalMinutes()
        val candidateEnd = (endTime?.toTotalMinutes() ?: (candidateStart + DEFAULT_FIXED_EVENT_MINUTES))
            .coerceAtLeast(candidateStart + 15)
            .coerceAtMost(MAX_DAY_MINUTES)

        val conflicts = mutableListOf<TimeConflict>()

        // 1. Check timed calendar events occurring on the date
        events.forEach { ev ->
            if (!excludeEventId.isNullOrBlank() && ev.id == excludeEventId) return@forEach
            if (ev.completed || ev.allDay || !ev.occursOn(date)) return@forEach
            val evStart = ev.startAppTime ?: return@forEach
            val evStartMin = evStart.toTotalMinutes()
            val evEnd = ev.endAppTime ?: evStart.plusMinutes(DEFAULT_FIXED_EVENT_MINUTES)
            val evEndMin = evEnd.toTotalMinutes().coerceAtLeast(evStartMin + 15)

            if (intervalsOverlap(candidateStart, candidateEnd, evStartMin, evEndMin)) {
                conflicts.add(
                    TimeConflict(
                        title = ev.title.ifBlank { ev.categoryEnum.labelItalian },
                        startTime = evStart,
                        endTime = evEnd,
                        isSchoolLesson = false
                    )
                )
            }
        }

        // 2. Check school timetable lessons or school window if not skipped
        val daySched = schedule.effectiveDaySchedule(date)
        if (daySched.enabled) {
            val dayLessons = schedule.lessonsForDay(date.dayOfWeek())
            if (dayLessons.isNotEmpty()) {
                dayLessons.forEach { lesson ->
                    val lStart = AppTime.parse(lesson.startTime) ?: return@forEach
                    val lEnd = AppTime.parse(lesson.endTime) ?: lStart.plusMinutes(55)
                    if (intervalsOverlap(candidateStart, candidateEnd, lStart.toTotalMinutes(), lEnd.toTotalMinutes())) {
                        conflicts.add(
                            TimeConflict(
                                title = "Lezione: ${lesson.subject}",
                                startTime = lStart,
                                endTime = lEnd,
                                isSchoolLesson = true
                            )
                        )
                    }
                }
            } else {
                val sStart = AppTime.parse(daySched.startTime)
                val sEnd = AppTime.parse(daySched.endTime)
                if (sStart != null && sEnd != null && sEnd > sStart) {
                    if (intervalsOverlap(candidateStart, candidateEnd, sStart.toTotalMinutes(), sEnd.toTotalMinutes())) {
                        conflicts.add(
                            TimeConflict(
                                title = "Orario scolastico",
                                startTime = sStart,
                                endTime = sEnd,
                                isSchoolLesson = true
                            )
                        )
                    }
                }
            }
        }

        return conflicts.sortedBy { it.startTime.toTotalMinutes() }
    }

    fun suggestFreeSlots(
        date: AppDate,
        durationMinutes: Int = 60,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        excludeEventId: String? = null,
        maxSuggestions: Int = 4
    ): List<FreeTimeSlot> {
        val cleanDuration = durationMinutes.coerceIn(20, 180)
        val daySched = schedule.effectiveDaySchedule(date)
        val earliestStartMin = if (daySched.enabled) {
            val latestLessonEnd = schedule.lessonsForDay(date.dayOfWeek())
                .mapNotNull { AppTime.parse(it.endTime)?.toTotalMinutes() }
                .maxOrNull()
            val schoolEnd = AppTime.parse(daySched.endTime)?.toTotalMinutes() ?: (13 * 60 + 30)
            maxOf(latestLessonEnd ?: schoolEnd, 14 * 60)
        } else {
            9 * 60 + 30
        }
        val latestEndMin = 21 * 60 + 30

        val busyIntervals = buildBusyIntervals(date, excludeEventId, events, schedule)
        val result = mutableListOf<FreeTimeSlot>()
        var cursor = roundUpToHalfHour(earliestStartMin)

        while (cursor + cleanDuration <= latestEndMin && result.size < maxSuggestions) {
            val end = cursor + cleanDuration
            val hasConflict = busyIntervals.any { (bStart, bEnd) ->
                intervalsOverlap(cursor, end, bStart, bEnd)
            }
            if (!hasConflict) {
                val sTime = AppTime(cursor / 60, cursor % 60)
                val eTime = AppTime(end / 60, end % 60)
                result.add(
                    FreeTimeSlot(
                        startTime = sTime,
                        endTime = eTime,
                        label = "${sTime.formatHHmm()}–${eTime.formatHHmm()}"
                    )
                )
                cursor += cleanDuration + 30
            } else {
                cursor += 30
            }
        }
        return result
    }

    fun analyzeWeeklyOverload(
        date: AppDate,
        events: List<CalendarEvent>
    ): WeeklyLoadWarning? {
        val dow = date.dayOfWeek() // 1..7
        val weekStart = date.minusDays(dow - 1)
        val weekEnd = weekStart.plusDays(6)

        val weekEvents = events.filter { ev ->
            !ev.completed && ev.endAppDate >= weekStart && ev.startAppDate <= weekEnd
        }
        if (weekEvents.isEmpty()) return null

        val examsCount = weekEvents.count { it.categoryEnum == EventCategory.EXAM }
        val homeworkCount = weekEvents.count { it.categoryEnum == EventCategory.HOMEWORK }
        var heavyDaysCount = 0
        for (offset in 0..6) {
            val d = weekStart.plusDays(offset)
            val countOnDay = weekEvents.count {
                it.occursOn(d) && (it.categoryEnum == EventCategory.EXAM || it.categoryEnum == EventCategory.HOMEWORK)
            }
            if (countOnDay >= 3) heavyDaysCount++
        }

        val isOverloaded = examsCount >= 3 || (examsCount >= 2 && homeworkCount >= 3) || heavyDaysCount >= 1
        if (!isOverloaded && examsCount < 2) return null

        val msg = when {
            examsCount >= 3 ->
                "Settimana intensa (${weekStart.formatItalianShort()}–${weekEnd.formatItalianShort()}): $examsCount verifiche in programma."
            heavyDaysCount > 0 ->
                "Carico elevato: hai almeno un giorno con 3+ compiti/verifiche in questa settimana."
            examsCount >= 2 ->
                "Settimana impegnativa: $examsCount verifiche e $homeworkCount compiti in questa settimana."
            else -> return null
        }

        return WeeklyLoadWarning(
            weekStart = weekStart,
            weekEnd = weekEnd,
            examsCount = examsCount,
            homeworkCount = homeworkCount,
            heavyDaysCount = heavyDaysCount,
            isOverloaded = isOverloaded,
            message = msg
        )
    }

    fun computePreExamFreeSlots(
        examDate: AppDate,
        today: AppDate,
        sessionMinutes: Int = 45,
        maxSessions: Int = 5,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ): List<StudySlotCandidate> {
        val daysUntil = AppDate.daysBetween(today, examDate)
        if (daysUntil <= 0) return emptyList()

        val lastStudyDate = examDate.minusDays(1)
        val span = AppDate.daysBetween(today, lastStudyDate).coerceIn(0, 13)
        val candidates = mutableListOf<StudySlotCandidate>()

        for (offset in 0..span) {
            val d = today.plusDays(offset)
            val slots = suggestFreeSlots(
                date = d,
                durationMinutes = sessionMinutes,
                events = events,
                schedule = schedule,
                maxSuggestions = 2
            )
            val preferred = slots.firstOrNull { it.startTime.hour >= 15 } ?: slots.firstOrNull()
            if (preferred != null) {
                candidates.add(
                    StudySlotCandidate(
                        date = d,
                        startTime = preferred.startTime,
                        endTime = preferred.endTime
                    )
                )
            }
        }

        return if (candidates.size <= maxSessions) {
            candidates
        } else {
            // Evenly spread across the available window + always include day before exam
            val picked = linkedSetOf<StudySlotCandidate>()
            val step = (candidates.size - 1).toDouble() / (maxSessions - 1).coerceAtLeast(1)
            for (i in 0 until maxSessions - 1) {
                val idx = (i * step).roundToInt().coerceIn(0, candidates.lastIndex)
                picked.add(candidates[idx])
            }
            picked.add(candidates.last())
            picked.toList().sortedWith(compareBy<StudySlotCandidate> { it.date }.thenBy { it.startTime.toTotalMinutes() })
        }
    }

    fun simulateGrades(
        currentGrades: List<Double>,
        hypotheticalGrades: List<Double>,
        targetAverage: Double,
        remainingTestsCount: Int = 1
    ): GradeSimulationResult {
        val cleanCurrent = currentGrades.filter { it in 1.0..10.0 }
        val cleanHypothetical = hypotheticalGrades.filter { it in 1.0..10.0 }
        val cleanTarget = targetAverage.coerceIn(1.0, 10.0)
        val cleanRemaining = remainingTestsCount.coerceIn(1, 5)

        val currentAvg = if (cleanCurrent.isEmpty()) null else cleanCurrent.sum() / cleanCurrent.size
        val combined = cleanCurrent + cleanHypothetical
        val resultingAvg = if (combined.isEmpty()) null else combined.sum() / combined.size

        val combinedSum = combined.sum()
        val combinedCount = combined.size
        val neededTotalSum = cleanTarget * (combinedCount + cleanRemaining) - combinedSum
        val neededPerTest = neededTotalSum / cleanRemaining.toDouble()

        val targetMet = resultingAvg != null && resultingAvg + 1e-6 >= cleanTarget
        val targetLabel = formatDecimal(cleanTarget)

        val statusText = when {
            combined.isEmpty() ->
                "Per avere la media del $targetLabel ti basta iniziare con almeno $targetLabel."
            targetMet ->
                "Obiettivo $targetLabel raggiunto! Con ${if (cleanRemaining == 1) "la prossima prova" else "le prossime $cleanRemaining prove"} ti basta mantenere almeno ${formatDecimal(neededPerTest.coerceAtLeast(1.0))}."
            neededPerTest <= 10.0 -> {
                val neededRoundedUp = ceil(neededPerTest * 4.0) / 4.0
                if (cleanRemaining == 1) {
                    "Per raggiungere $targetLabel alla prossima verifica ti serve almeno ${formatDecimal(neededRoundedUp.coerceAtMost(10.0))}."
                } else {
                    "Per raggiungere $targetLabel nelle prossime $cleanRemaining verifiche devi tenere una media di almeno ${formatDecimal(neededRoundedUp.coerceAtMost(10.0))}."
                }
            }
            else -> {
                val maxPossible = (combinedSum + 10.0 * cleanRemaining) / (combinedCount + cleanRemaining)
                "Anche prendendo tutti 10 nelle prossime $cleanRemaining verifiche arriveresti a ${formatDecimal(maxPossible)} (servirebbe ${formatDecimal(neededPerTest)})."
            }
        }

        return GradeSimulationResult(
            currentAverage = currentAvg,
            currentCount = cleanCurrent.size,
            simulatedGrades = cleanHypothetical,
            resultingAverage = resultingAvg,
            targetAverage = cleanTarget,
            targetMet = targetMet,
            remainingTestsCount = cleanRemaining,
            neededAverageOnRemaining = neededPerTest,
            statusText = statusText
        )
    }

    fun computeStressRadar14Days(
        today: AppDate,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ): StressRadar14Report {
        val activeEvents = events.filter { !it.completed }
        val dayScores = mutableMapOf<AppDate, Int>()
        val daySummaries = (0..13).map { offset ->
            val d = today.plusDays(offset)
            val dayEvents = activeEvents.filter { it.occursOn(d) }
            val exams = dayEvents.count { it.categoryEnum == EventCategory.EXAM }
            val homeworks = dayEvents.count { it.categoryEnum == EventCategory.HOMEWORK }
            val timedGeneral = dayEvents.count {
                it.categoryEnum == EventCategory.GENERAL && !it.allDay && !SmartEventParser.detectTurnsOffSchool(it.title)
            }
            val score = exams * 4 + homeworks * 2 + timedGeneral
            val level = classifyDayStress(exams, homeworks, score)
            dayScores[d] = score
            StressDaySummary(
                date = d,
                examsCount = exams,
                homeworkCount = homeworks,
                generalTimedCount = timedGeneral,
                stressScore = score,
                level = level
            )
        }

        val week1Days = daySummaries.take(7)
        val week2Days = daySummaries.drop(7)
        val week1Level = aggregateWeekStress(week1Days)
        val week2Level = aggregateWeekStress(week2Days)
        val redCount = daySummaries.count { it.level == StressLevel.RED }
        val yellowCount = daySummaries.count { it.level == StressLevel.YELLOW }
        val peak = daySummaries.filter { it.stressScore > 0 }.maxByOrNull { it.stressScore }

        val suggestedMoves = buildAutoReschedulePlan(
            today = today,
            daySummaries = daySummaries,
            dayScores = dayScores,
            events = activeEvents,
            schedule = schedule
        )

        val message = when {
            redCount >= 2 ->
                "Allerta semaforo rosso: $redCount giornate sovraccariche nei prossimi 14 giorni."
            redCount == 1 && peak != null ->
                "Picco rosso il ${peak.date.formatItalianShort()} (${peak.examsCount} verifiche, ${peak.homeworkCount} compiti)."
            yellowCount >= 2 ->
                "Carico moderato ($yellowCount giorni gialli): qualche ripasso può essere anticipato."
            else ->
                "Semaforo verde: le prossime 2 settimane sono ben bilanciate."
        }

        return StressRadar14Report(
            days = daySummaries,
            week1Level = week1Level,
            week2Level = week2Level,
            peakDay = peak,
            redDaysCount = redCount,
            yellowDaysCount = yellowCount,
            summaryMessage = message,
            suggestedMoves = suggestedMoves
        )
    }

    fun pickNextBellSprintTarget(
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        today: AppDate,
        currentHour: Int,
        currentMinute: Int
    ): BellSprintTarget {
        val nowMinutes = (currentHour.coerceIn(0, 23) * 60) + currentMinute.coerceIn(0, 59)
        if (!schedule.isSchoolSkippedOn(today)) {
            val todayLessons = schedule.lessonsForDay(today.dayOfWeek())
            val nextToday = todayLessons.firstOrNull { lesson ->
                val startM = AppTime.parse(lesson.startTime)?.toTotalMinutes() ?: return@firstOrNull false
                // Include lesson starting in next few hours or started at most 15 min ago
                startM >= nowMinutes - 15
            }
            if (nextToday != null) {
                val matchingExam = events.firstOrNull { ev ->
                    !ev.completed &&
                        ev.categoryEnum == EventCategory.EXAM &&
                        ev.startAppDate >= today &&
                        (ev.effectiveSubject()?.equals(nextToday.subject, ignoreCase = true) == true ||
                            ev.title.contains(nextToday.subject, ignoreCase = true))
                }
                return BellSprintTarget(
                    subject = nextToday.subject,
                    reasonLabel = "Prossima ora oggi (${nextToday.startTime})",
                    relatedExamTitle = matchingExam?.title
                )
            }
        }

        val nearestExam = events
            .filter { !it.completed && it.categoryEnum == EventCategory.EXAM && it.endAppDate >= today }
            .minByOrNull { it.startAppDate }
        if (nearestExam != null) {
            val sub = nearestExam.effectiveSubject()
                ?: SmartEventParser.detectSubject(nearestExam.title, nearestExam.categoryEnum)
                ?: nearestExam.title.take(36)
            val days = AppDate.daysBetween(today, nearestExam.startAppDate)
            val whenLabel = when (days) {
                0 -> "Verifica oggi"
                1 -> "Verifica domani"
                else -> "Verifica tra $days gg"
            }
            return BellSprintTarget(
                subject = sub,
                reasonLabel = whenLabel,
                relatedExamTitle = nearestExam.title
            )
        }

        val tomorrow = today.plusDays(1)
        if (!schedule.isSchoolSkippedOn(tomorrow)) {
            val firstTomorrow = schedule.lessonsForDay(tomorrow.dayOfWeek()).firstOrNull()
            if (firstTomorrow != null) {
                return BellSprintTarget(
                    subject = firstTomorrow.subject,
                    reasonLabel = "Domani 1ª ora (${firstTomorrow.startTime})"
                )
            }
        }

        val firstKnown = schedule.knownSubjects(events).firstOrNull() ?: "Ripasso Generale"
        return BellSprintTarget(
            subject = firstKnown,
            reasonLabel = "Ripasso lampo 60 secondi"
        )
    }

    fun findLightestRecoverySlot(
        today: AppDate,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        durationMinutes: Int = 45
    ): RecoverySlotPick? {
        val activeEvents = events.filter { !it.completed }
        val candidates = (0..6).mapNotNull { offset ->
            val date = today.plusDays(offset)
            val load = activeEvents.count { it.occursOn(date) }
            val slots = suggestFreeSlots(
                date = date,
                durationMinutes = durationMinutes,
                events = activeEvents,
                schedule = schedule,
                maxSuggestions = 2
            )
            val slot = slots.firstOrNull { it.startTime.hour >= 15 } ?: slots.firstOrNull()
            if (slot != null) Triple(date, load, slot) else null
        }
        val best = candidates.minByOrNull { (_, load, _) -> load } ?: return null
        return RecoverySlotPick(
            date = best.first,
            startTime = best.third.startTime,
            endTime = best.third.endTime
        )
    }

    /**
     * Spaced Repetition (SM-2) update for flashcards:
     * quality: 0 = Ripeti, 2 = Difficile, 3 = Bene, 5 = Facile
     */
    fun reviewFlashcardSm2(
        card: FlashcardItem,
        quality: Int,
        today: AppDate
    ): FlashcardItem {
        val q = quality.coerceIn(0, 5)
        var ef = card.easeFactor.coerceIn(1.3, 3.5)
        ef = (ef + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))).coerceIn(1.3, 3.5)

        val nextReps: Int
        val nextInterval: Int
        if (q < 2) {
            nextReps = 0
            nextInterval = 0
        } else {
            nextReps = card.repetitions + 1
            nextInterval = when (q) {
                2 -> if (card.intervalDays <= 1) 1 else ceil(card.intervalDays * 1.2).toInt().coerceAtLeast(2)
                5 -> when (nextReps) {
                    1 -> 4
                    2 -> 8
                    else -> (card.intervalDays * ef * 1.3).roundToInt().coerceAtLeast(card.intervalDays + 2)
                }
                else -> when (nextReps) {
                    1 -> 1
                    2 -> 6
                    else -> (card.intervalDays * ef).roundToInt().coerceAtLeast(card.intervalDays + 1)
                }
            }
        }
        val nextDue = today.plusDays(nextInterval).toIsoString()
        val isNowMastered = nextReps >= 2 && nextInterval >= 6 && q >= 3
        return card.copy(
            mastered = isNowMastered,
            easeFactor = ef,
            intervalDays = nextInterval,
            repetitions = nextReps,
            nextReviewDateIso = nextDue
        )
    }

    fun dueFlashcards(
        notes: List<StudyNoteItem>,
        today: AppDate
    ): List<DueFlashcardEntry> {
        val due = mutableListOf<DueFlashcardEntry>()
        notes.forEach { note ->
            note.flashcards.forEach { card ->
                val dueDate = card.nextReviewDateIso?.let { AppDate.parseIso(it) }
                if (dueDate == null) {
                    if (!card.mastered) {
                        due.add(
                            DueFlashcardEntry(
                                noteId = note.id,
                                noteTitle = note.title,
                                subject = note.subject,
                                card = card,
                                overdueDays = 1
                            )
                        )
                    }
                } else if (dueDate <= today) {
                    val overdue = AppDate.daysBetween(dueDate, today).coerceAtLeast(0)
                    due.add(
                        DueFlashcardEntry(
                            noteId = note.id,
                            noteTitle = note.title,
                            subject = note.subject,
                            card = card,
                            overdueDays = overdue
                        )
                    )
                }
            }
        }
        return due.sortedWith(
            compareByDescending<DueFlashcardEntry> { it.overdueDays }
                .thenBy { it.card.repetitions }
        )
    }

    fun detectCurrentSubjectForPhoto(
        schedule: SchoolScheduleSettings,
        today: AppDate,
        currentHour: Int,
        currentMinute: Int
    ): String? {
        val skipped = schedule.isSchoolSkippedOn(today)
        val todayLessons = if (skipped) emptyList() else schedule.lessonsForDay(today.dayOfWeek())
        return detectCurrentSubjectFromLessons(
            lessons = todayLessons,
            isSchoolSkipped = skipped,
            currentHour = currentHour,
            currentMinute = currentMinute
        )
    }

    fun detectCurrentSubjectFromLessons(
        lessons: List<com.example.model.SchoolLesson>,
        isSchoolSkipped: Boolean,
        currentHour: Int,
        currentMinute: Int
    ): String? {
        if (isSchoolSkipped || lessons.isEmpty()) return null
        val nowMin = currentHour.coerceIn(0, 23) * 60 + currentMinute.coerceIn(0, 59)

        // 1. Currently ongoing lesson
        lessons.firstOrNull { l ->
            val st = AppTime.parse(l.startTime)?.toTotalMinutes() ?: return@firstOrNull false
            val et = AppTime.parse(l.endTime)?.toTotalMinutes() ?: (st + 55)
            nowMin in st..et
        }?.let { return it.subject }

        // 2. Lesson finished within last 25 minutes (right after photographing board at end of hour)
        lessons.lastOrNull { l ->
            val st = AppTime.parse(l.startTime)?.toTotalMinutes() ?: return@lastOrNull false
            val et = AppTime.parse(l.endTime)?.toTotalMinutes() ?: (st + 55)
            nowMin in et..(et + 25)
        }?.let { return it.subject }

        // 3. Lesson starting within 10 minutes
        lessons.firstOrNull { l ->
            val st = AppTime.parse(l.startTime)?.toTotalMinutes() ?: return@firstOrNull false
            nowMin in (st - 10)..st
        }?.let { return it.subject }

        return null
    }

    fun matchCanonicalSubject(rawSubject: String, knownSubjects: List<String>): String {
        val cleaned = rawSubject.trim().replace(Regex("\\s+"), " ").take(50)
        if (cleaned.isBlank()) return knownSubjects.firstOrNull() ?: "Generale"
        val cleanLower = cleaned.lowercase(Locale.ITALIAN)

        knownSubjects.firstOrNull { it.trim().equals(cleaned, ignoreCase = true) }?.let { return it }

        val aliasMap = mapOf(
            "mat" to "Matematica",
            "mate" to "Matematica",
            "ita" to "Italiano",
            "lettere" to "Italiano",
            "ing" to "Inglese",
            "lingua inglese" to "Inglese",
            "sto" to "Storia",
            "geo" to "Geografia",
            "fis" to "Fisica",
            "sci" to "Scienze",
            "scienze naturali" to "Scienze",
            "bio" to "Biologia",
            "chim" to "Chimica",
            "fil" to "Filosofia",
            "lat" to "Latino",
            "gre" to "Greco",
            "inf" to "Informatica",
            "dir" to "Diritto",
            "eco" to "Economia",
            "dis" to "Disegno",
            "arte" to "Storia dell'Arte",
            "storia dell arte" to "Storia dell'Arte",
            "ed. fisica" to "Scienze Motorie",
            "ed fisica" to "Scienze Motorie",
            "educazione fisica" to "Scienze Motorie",
            "motoria" to "Scienze Motorie",
            "rel" to "Religione",
            "irc" to "Religione",
            "fra" to "Francese",
            "spa" to "Spagnolo",
            "ted" to "Tedesco",
            "ed. civica" to "Educazione Civica"
        )
        val expanded = aliasMap[cleanLower] ?: aliasMap.entries.firstOrNull { (k, _) ->
            cleanLower.startsWith("$k ") || cleanLower == "$k."
        }?.value

        if (expanded != null) {
            knownSubjects.firstOrNull { it.equals(expanded, ignoreCase = true) }?.let { return it }
            knownSubjects.firstOrNull { it.contains(expanded, ignoreCase = true) }?.let { return it }
        }

        // Substring or prefix match against known subjects
        knownSubjects.firstOrNull { known ->
            val kl = known.lowercase(Locale.ITALIAN)
            (kl.length >= 3 && cleanLower.contains(kl)) ||
                (cleanLower.length >= 3 && kl.startsWith(cleanLower))
        }?.let { return it }

        if (expanded != null) return expanded
        return cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ITALIAN) else it.toString() }
    }

    fun suggestDefaultTermEndDate(today: AppDate): AppDate {
        return when (today.month) {
            in 9..12 -> AppDate(today.year + 1, 1, 31)
            1 -> AppDate(today.year, 1, 31)
            else -> AppDate(today.year, 6, 8)
        }
    }

    fun computeInsufficientSubjectsRecoveryPlan(
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        termEndDate: AppDate,
        today: AppDate
    ): TermRecoveryPlan {
        val overview = StudyStatsCalculator.computeGradesOverview(events, schedule)
        val daysRemaining = AppDate.daysBetween(today, termEndDate).coerceAtLeast(1)

        val candidates = overview.subjectSummaries
            .filter { it.average < 6.0 || it.average + 1e-6 < it.targetAverage.coerceAtMost(6.25) }
            .sortedWith(compareBy<SubjectGradeSummary> { it.average }.thenByDescending { it.targetAverage - it.average })

        val items = candidates.map { sub ->
            val passTarget = maxOf(6.0, sub.targetAverage.coerceAtMost(6.5))
            val sim = simulateGrades(
                currentGrades = sub.gradedEvents.mapNotNull { it.grade },
                hypotheticalGrades = emptyList(),
                targetAverage = 6.0,
                remainingTestsCount = 1
            )
            val neededForSix = sim.neededAverageOnRemaining?.let {
                ceil(it * 4.0) / 4.0
            }?.coerceAtLeast(1.0)
            val weeklyHours = when {
                sub.average < 5.0 -> 3
                sub.average < 5.75 -> 2
                else -> 1
            }
            val urgency = when {
                sub.average < 5.0 -> "Priorità alta"
                sub.average < 6.0 -> "Sotto il 6"
                else -> "Margine sottile"
            }
            SubjectRecoveryItem(
                subject = sub.subject,
                currentAverage = sub.average,
                targetGrade = passTarget,
                gradesCount = sub.gradedEvents.size,
                neededNextGradeForPass = neededForSix,
                recommendedWeeklyHours = weeklyHours,
                urgencyLabel = urgency
            )
        }

        val insufficientCount = items.count { it.currentAverage < 6.0 }
        val summary = when {
            items.isEmpty() ->
                "Tutte le materie sono sopra il 6 in vista del ${termEndDate.formatItalianShort()}!"
            insufficientCount > 0 ->
                "$insufficientCount ${if (insufficientCount == 1) "materia sotto il 6" else "materie sotto il 6"} · Mancano $daysRemaining giorni alla chiusura quadrimestre."
            else ->
                "${items.size} ${if (items.size == 1) "materia al limite" else "materie al limite"} (6.0–6.25) · Rafforza la media in $daysRemaining giorni."
        }

        return TermRecoveryPlan(
            termEndDate = termEndDate,
            daysRemaining = daysRemaining,
            items = items,
            summaryMessage = summary
        )
    }

    private fun buildAutoReschedulePlan(
        today: AppDate,
        daySummaries: List<StressDaySummary>,
        dayScores: MutableMap<AppDate, Int>,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ): List<RescheduleMove> {
        val heavyDates = daySummaries
            .filter { it.level == StressLevel.RED || (it.level == StressLevel.YELLOW && it.stressScore >= 4) }
            .sortedByDescending { it.stressScore }
        if (heavyDates.isEmpty()) return emptyList()

        val movableCandidates = mutableListOf<CalendarEvent>()
        val seenIds = HashSet<String>()
        heavyDates.forEach { summary ->
            events.filter { ev ->
                ev.id.isNotBlank() &&
                    ev.id !in seenIds &&
                    ev.occursOn(summary.date) &&
                    !ev.isMultiDay &&
                    ev.categoryEnum == EventCategory.HOMEWORK
            }.forEach { ev ->
                if (seenIds.add(ev.id)) {
                    movableCandidates.add(ev)
                }
            }
        }
        if (movableCandidates.isEmpty()) return emptyList()

        val workingEvents = events.toMutableList()
        val moves = mutableListOf<RescheduleMove>()

        for (ev in movableCandidates) {
            if (moves.size >= 5) break
            val fromDate = ev.startAppDate
            val currentDayScore = dayScores[fromDate] ?: 0
            if (currentDayScore <= 2) continue

            // Look for an earlier GREEN/light day first (from today up to fromDate - 1),
            // or if fromDate is today/tomorrow, look within the next 13 days for a clearly lighter day.
            val windowOffsets = (0..13).map { today.plusDays(it) }
            val earlierLight = windowOffsets
                .filter { it < fromDate && (dayScores[it] ?: 99) + 2 < currentDayScore }
                .sortedWith(compareBy<AppDate> { dayScores[it] ?: 99 }.thenByDescending { it })
            val laterLight = if (earlierLight.isEmpty()) {
                windowOffsets
                    .filter { it > fromDate && (dayScores[it] ?: 99) + 2 < currentDayScore }
                    .sortedWith(compareBy<AppDate> { dayScores[it] ?: 99 }.thenBy { it })
            } else {
                emptyList()
            }

            val candidateTargetDates = earlierLight + laterLight
            var chosenMove: RescheduleMove? = null
            for (targetDate in candidateTargetDates) {
                val duration = ev.durationMinutes.takeIf { it in 20..120 } ?: 45
                val freeSlots = suggestFreeSlots(
                    date = targetDate,
                    durationMinutes = duration,
                    events = workingEvents,
                    schedule = schedule,
                    excludeEventId = ev.id,
                    maxSuggestions = 2
                )
                val preferredSlot = freeSlots.firstOrNull { it.startTime.hour >= 15 } ?: freeSlots.firstOrNull()
                if (preferredSlot != null) {
                    chosenMove = RescheduleMove(
                        eventId = ev.id,
                        eventTitle = ev.title,
                        subject = ev.effectiveSubject(),
                        fromDate = fromDate,
                        toDate = targetDate,
                        suggestedStartTime = preferredSlot.startTime,
                        suggestedEndTime = preferredSlot.endTime
                    )
                    // Update simulated state so next move doesn't overload same day/slot
                    dayScores[fromDate] = (currentDayScore - 2).coerceAtLeast(0)
                    dayScores[targetDate] = (dayScores[targetDate] ?: 0) + 2
                    val idx = workingEvents.indexOfFirst { it.id == ev.id }
                    if (idx >= 0) {
                        workingEvents[idx] = ev.copy(
                            startDate = targetDate.toIsoString(),
                            endDate = targetDate.toIsoString(),
                            allDay = false,
                            startTime = preferredSlot.startTime.formatHHmm(),
                            endTime = preferredSlot.endTime.formatHHmm()
                        )
                    }
                    break
                }
            }
            if (chosenMove != null) {
                moves.add(chosenMove)
            }
        }
        return moves
    }

    private fun classifyDayStress(examsCount: Int, homeworkCount: Int, score: Int): StressLevel = when {
        examsCount >= 2 || (examsCount >= 1 && homeworkCount >= 2) || score >= 6 -> StressLevel.RED
        examsCount == 1 || score >= 3 -> StressLevel.YELLOW
        else -> StressLevel.GREEN
    }

    private fun aggregateWeekStress(days: List<StressDaySummary>): StressLevel {
        val redDays = days.count { it.level == StressLevel.RED }
        val totalExams = days.sumOf { it.examsCount }
        val totalHomework = days.sumOf { it.homeworkCount }
        val yellowDays = days.count { it.level == StressLevel.YELLOW }
        return when {
            redDays >= 1 || totalExams >= 3 || (totalExams >= 2 && totalHomework >= 3) -> StressLevel.RED
            totalExams >= 1 || yellowDays >= 2 || totalHomework >= 4 -> StressLevel.YELLOW
            else -> StressLevel.GREEN
        }
    }

    private fun buildBusyIntervals(
        date: AppDate,
        excludeEventId: String?,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ): List<Pair<Int, Int>> {
        val intervals = mutableListOf<Pair<Int, Int>>()
        events.forEach { ev ->
            if (!excludeEventId.isNullOrBlank() && ev.id == excludeEventId) return@forEach
            if (ev.completed || ev.allDay || !ev.occursOn(date)) return@forEach
            val s = ev.startAppTime?.toTotalMinutes() ?: return@forEach
            val e = ev.endAppTime?.toTotalMinutes()?.coerceAtLeast(s + 15) ?: (s + DEFAULT_FIXED_EVENT_MINUTES)
            intervals.add(s to e)
        }
        val daySched = schedule.effectiveDaySchedule(date)
        if (daySched.enabled) {
            val lessons = schedule.lessonsForDay(date.dayOfWeek())
            if (lessons.isNotEmpty()) {
                lessons.forEach { lesson ->
                    val s = AppTime.parse(lesson.startTime)?.toTotalMinutes() ?: return@forEach
                    val e = AppTime.parse(lesson.endTime)?.toTotalMinutes() ?: (s + 55)
                    intervals.add(s to e)
                }
            } else {
                val s = AppTime.parse(daySched.startTime)?.toTotalMinutes()
                val e = AppTime.parse(daySched.endTime)?.toTotalMinutes()
                if (s != null && e != null && e > s) {
                    intervals.add(s to e)
                }
            }
        }
        return intervals
    }

    private fun intervalsOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean =
        startA < endB && endA > startB

    private fun roundUpToHalfHour(minutes: Int): Int {
        val rem = minutes % 30
        return if (rem == 0) minutes else minutes + (30 - rem)
    }

    private fun formatDecimal(v: Double): String =
        String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}
