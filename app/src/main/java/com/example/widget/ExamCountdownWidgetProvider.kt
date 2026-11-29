package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.UiPreferences
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import com.example.notifications.LiveNowBarManager
import java.util.Calendar

data class ExamCountdownSnapshot(
    val daysBadge: String,
    val examTitle: String,
    val examSubtitle: String,
    val hasExam: Boolean,
    val lessonTitle: String,
    val lessonSubtitle: String,
    val expandedHeader: String = "Orario del giorno",
    val expandedLines: String = ""
)

class ExamCountdownWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> requestUpdate(context)

            ACTION_WIDGET_PIN_LIVE_NOW -> {
                val events = SmartCalendarWidgetProvider.loadRawCachedEvents(context)
                val lessons = loadCachedLessons(context)
                val sched = SchoolScheduleSettings.defaultForUser("").copy(
                    weeklyTimetable = SchoolLesson.encodeList(lessons) ?: ""
                )
                LiveNowBarManager.pinCurrentOrNextToNowBar(context, events, sched)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            updateAppWidget(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateAppWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    companion object {
        const val ACTION_WIDGET_PIN_LIVE_NOW = "com.example.widget.ACTION_PIN_LIVE_NOW"

        private const val PREFS_NAME = "smartcalendar_countdown_widget_cache"
        private const val KEY_TIMETABLE_RAW = "weekly_timetable_raw"

        fun syncSchedule(context: Context, schedule: SchoolScheduleSettings) {
            val raw = schedule.weeklyTimetable
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prev = prefs.getString(KEY_TIMETABLE_RAW, null)
            if (raw != prev) {
                prefs.edit().putString(KEY_TIMETABLE_RAW, raw).apply()
                requestUpdate(context)
            }
        }

        fun loadCachedEventsAndPinNowBar(context: Context) = run {
            val events = SmartCalendarWidgetProvider.loadRawCachedEvents(context)
            val lessons = loadCachedLessons(context)
            val sched = SchoolScheduleSettings.defaultForUser("").copy(
                weeklyTimetable = SchoolLesson.encodeList(lessons) ?: ""
            )
            LiveNowBarManager.pinCurrentOrNextToNowBar(context, events, sched)
        }

        fun loadCachedLessons(context: Context): List<SchoolLesson> {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_TIMETABLE_RAW, null)
            return SchoolLesson.decodeList(raw)
        }

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, ExamCountdownWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            ids.forEach { id -> updateAppWidget(context, manager, id) }
        }

        fun computeCountdownSnapshot(
            events: List<CalendarEvent>,
            lessons: List<SchoolLesson>,
            nowMillis: Long = System.currentTimeMillis()
        ): ExamCountdownSnapshot {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val today = AppDate(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val dow = today.dayOfWeek()

            val nextExam = events
                .filter { !it.completed && it.categoryEnum == EventCategory.EXAM && it.startAppDate >= today }
                .minWithOrNull(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })

            val daysBadge: String
            val examTitle: String
            val examSubtitle: String
            val hasExam: Boolean
            if (nextExam != null) {
                hasExam = true
                val days = AppDate.daysBetween(today, nextExam.startAppDate)
                daysBadge = when (days) {
                    0 -> "OGGI"
                    1 -> "-1g"
                    else -> "-${days}g"
                }
                examTitle = nextExam.title
                examSubtitle = buildString {
                    append(nextExam.startAppDate.formatItalianFull())
                    if (!nextExam.allDay && !nextExam.startTime.isNullOrBlank()) {
                        append(" · ${nextExam.startTime}")
                    }
                    if (!nextExam.subject.isNullOrBlank()) {
                        append(" · ${nextExam.subject}")
                    }
                }
            } else {
                hasExam = false
                daysBadge = "OK"
                examTitle = "Nessuna verifica in programma"
                examSubtitle = "Ottimo! Aggiungi una verifica quando serve"
            }

            val todayLessons = lessons
                .filter { it.dayOfWeek == dow }
                .sortedBy { it.startTime }

            val currentLesson = todayLessons.firstOrNull { l ->
                val st = AppTime.parse(l.startTime) ?: return@firstOrNull false
                val et = AppTime.parse(l.endTime) ?: st.plusMinutes(55)
                val sMin = st.hour * 60 + st.minute
                val eMin = et.hour * 60 + et.minute
                nowMin in sMin until eMin
            }
            val nextTodayLesson = todayLessons.firstOrNull { l ->
                val st = AppTime.parse(l.startTime) ?: return@firstOrNull false
                (st.hour * 60 + st.minute) > nowMin
            }

            val lessonTitle: String
            val lessonSubtitle: String
            when {
                currentLesson != null -> {
                    lessonTitle = "Ora: ${currentLesson.subject} (${currentLesson.startTime}–${currentLesson.endTime})"
                    val roomPart = if (currentLesson.room.isNotBlank()) " · ${currentLesson.room}" else ""
                    val nextPart = if (nextTodayLesson != null) " · Poi ${nextTodayLesson.subject}" else ""
                    lessonSubtitle = ("In corso$roomPart$nextPart").trim()
                }
                nextTodayLesson != null -> {
                    lessonTitle = "Prossima: ${nextTodayLesson.subject} alle ${nextTodayLesson.startTime}"
                    val matPart = if (nextTodayLesson.materials.isNotBlank()) {
                        "Zaino: ${nextTodayLesson.materials}"
                    } else if (nextTodayLesson.room.isNotBlank()) {
                        "Aula: ${nextTodayLesson.room}"
                    } else {
                        "Oggi in programma"
                    }
                    lessonSubtitle = matPart
                }
                else -> {
                    val tomorrowDow = today.plusDays(1).dayOfWeek()
                    val tomorrowLessons = lessons
                        .filter { it.dayOfWeek == tomorrowDow }
                        .sortedBy { it.startTime }
                    if (tomorrowLessons.isNotEmpty()) {
                        val first = tomorrowLessons.first()
                        lessonTitle = "Domani: ${first.subject} alle ${first.startTime}"
                        val subjectsPreview = tomorrowLessons.map { it.subject }.distinct().take(3).joinToString(", ")
                        lessonSubtitle = "${tomorrowLessons.size} ore · $subjectsPreview"
                    } else {
                        lessonTitle = "Nessuna lezione in programma"
                        lessonSubtitle = "Configura l'orario settimanale in SmartCalendar"
                    }
                }
            }

            val (expandedHeader, expandedLines) = if (todayLessons.isNotEmpty()) {
                val lines = todayLessons.take(6).joinToString("\n") { l ->
                    val extra = when {
                        l.materials.isNotBlank() -> " · Zaino: ${l.materials.take(24)}"
                        l.room.isNotBlank() -> " · ${l.room}"
                        else -> ""
                    }
                    "${l.startTime} ${l.subject}$extra"
                }
                "Orario di oggi (${todayLessons.size} ore)" to lines
            } else {
                val tomorrowDow = today.plusDays(1).dayOfWeek()
                val tomorrowLessons = lessons.filter { it.dayOfWeek == tomorrowDow }.sortedBy { it.startTime }
                if (tomorrowLessons.isNotEmpty()) {
                    val lines = tomorrowLessons.take(6).joinToString("\n") { l ->
                        val extra = if (l.materials.isNotBlank()) " · Zaino: ${l.materials.take(24)}" else ""
                        "${l.startTime} ${l.subject}$extra"
                    }
                    "Orario di domani (${tomorrowLessons.size} ore)" to lines
                } else {
                    "Orario scolastico" to "Configura le lezioni settimanali nell'app per vederle qui."
                }
            }

            return ExamCountdownSnapshot(
                daysBadge = daysBadge,
                examTitle = examTitle,
                examSubtitle = examSubtitle,
                hasExam = hasExam,
                lessonTitle = lessonTitle,
                lessonSubtitle = lessonSubtitle,
                expandedHeader = expandedHeader,
                expandedLines = expandedLines
            )
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            explicitOptions: Bundle? = null
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_exam_countdown)
            val themeColors = UiPreferences.readWidgetThemeColors(context)
            val events = SmartCalendarWidgetProvider.loadRawCachedEvents(context)
            val lessons = loadCachedLessons(context)
            val snap = computeCountdownSnapshot(events, lessons)

            runCatching {
                views.setImageViewBitmap(
                    R.id.countdown_widget_bg,
                    SmartCalendarWidgetProvider.createLiquidGlassBackgroundBitmap(themeColors)
                )
            }

            views.setTextColor(R.id.countdown_widget_header, themeColors.primaryArgb)
            views.setTextColor(R.id.countdown_pin_live_btn, themeColors.tertiaryArgb)
            views.setTextViewText(R.id.countdown_days_badge, snap.daysBadge)
            views.setTextColor(
                R.id.countdown_days_badge,
                if (snap.hasExam) {
                    UiPreferences.readWidgetCategoryColorArgb(context, EventCategory.EXAM)
                } else {
                    themeColors.tertiaryArgb
                }
            )
            views.setTextViewText(R.id.countdown_exam_title, snap.examTitle)
            views.setTextViewText(R.id.countdown_exam_subtitle, snap.examSubtitle)
            views.setTextViewText(R.id.countdown_lesson_title, snap.lessonTitle)
            views.setTextViewText(R.id.countdown_lesson_subtitle, snap.lessonSubtitle)

            val options = explicitOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val isExpandedTall = minHeightDp >= 165
            views.setViewVisibility(
                R.id.countdown_today_schedule_container,
                if (isExpandedTall && snap.expandedLines.isNotBlank()) View.VISIBLE else View.GONE
            )
            if (isExpandedTall && snap.expandedLines.isNotBlank()) {
                views.setTextColor(R.id.countdown_today_schedule_header, themeColors.primaryArgb)
                views.setTextViewText(R.id.countdown_today_schedule_header, snap.expandedHeader)
                views.setTextViewText(R.id.countdown_today_schedule_lines, snap.expandedLines)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(SmartCalendarWidgetProvider.EXTRA_WIDGET_OPEN_UPCOMING, true)
            }
            val openPi = PendingIntent.getActivity(
                context,
                9300,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.countdown_exam_card, openPi)
            views.setOnClickPendingIntent(R.id.countdown_lesson_card, openPi)
            views.setOnClickPendingIntent(R.id.countdown_today_schedule_container, openPi)

            val pinLiveIntent = Intent(context, ExamCountdownWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_PIN_LIVE_NOW
            }
            val pinLivePi = PendingIntent.getBroadcast(
                context,
                9301,
                pinLiveIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.countdown_pin_live_btn, pinLivePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
