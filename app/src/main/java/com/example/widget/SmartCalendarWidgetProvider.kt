package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.CalendarRepository
import com.example.data.UiPreferences
import com.example.data.WidgetThemeColors
import com.example.data.local.LocalCalendarDatabase
import com.example.data.local.LocalCalendarRepository
import com.example.model.AppDate
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.notifications.SchoolReminderScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class WidgetEventItem(
    val title: String,
    val subtitle: String,
    val startDate: String,
    val categoryName: String,
    val eventId: String = ""
)

class SmartCalendarWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> requestUpdate(context)

            ACTION_WIDGET_TOGGLE_COMPLETE -> {
                val eventId = intent.getStringExtra(EXTRA_WIDGET_EVENT_ID).orEmpty()
                if (eventId.isBlank()) return
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        markEventCompletedFromWidget(context, eventId)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val EXTRA_WIDGET_OPEN_EDITOR = "extra_widget_open_editor"
        const val EXTRA_WIDGET_SELECT_DATE = "extra_widget_select_date"
        const val EXTRA_WIDGET_OPEN_UPCOMING = "extra_widget_open_upcoming"
        const val ACTION_WIDGET_TOGGLE_COMPLETE = "com.example.widget.ACTION_TOGGLE_COMPLETE"
        const val EXTRA_WIDGET_EVENT_ID = "extra_widget_event_id"

        private const val PREFS_NAME = "smartcalendar_widget_cache"
        private const val KEY_EVENTS_JSON = "upcoming_events_json"
        private const val KEY_RAW_EVENTS_JSON = "upcoming_raw_events_json"
        private const val KEY_NEXT_EXAM_TITLE = "next_exam_title"
        private const val KEY_NEXT_EXAM_DATE = "next_exam_date"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        private const val KEY_IS_GUEST_MODE = "active_is_guest"
        private const val MAX_ROWS = 4
        private const val MAX_RAW_CACHED = 20

        fun computeNextExamCountdownLabel(
            events: List<CalendarEvent>,
            today: AppDate = AppDate.today()
        ): String? {
            val nextExam = events
                .filter { !it.completed && it.categoryEnum == EventCategory.EXAM && it.startAppDate >= today }
                .minWithOrNull(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
                ?: return null
            val days = AppDate.daysBetween(today, nextExam.startAppDate)
            val prefix = when (days) {
                0 -> "Verifica oggi"
                1 -> "Verifica domani"
                else -> "Verifica tra ${days}g"
            }
            return "$prefix · ${nextExam.title}"
        }

        fun syncUserContext(context: Context, userId: String, isGuestMode: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACTIVE_USER_ID, userId)
                .putBoolean(KEY_IS_GUEST_MODE, isGuestMode)
                .apply()
        }

        fun buildUpcomingItems(
            events: List<CalendarEvent>,
            today: AppDate = AppDate.today()
        ): List<WidgetEventItem> {
            return events
                .filter { !it.completed && it.endAppDate >= today }
                .sortedWith(
                    compareBy<CalendarEvent> { it.startDate }
                        .thenByDescending { it.allDay }
                        .thenBy { it.startTime ?: "00:00" }
                )
                .take(MAX_ROWS)
                .map { ev ->
                    val effectiveDate = if (ev.startAppDate < today) today else ev.startAppDate
                    val diff = AppDate.daysBetween(today, effectiveDate)
                    val datePrefix = when (diff) {
                        0 -> "Oggi"
                        1 -> "Domani"
                        else -> effectiveDate.formatItalianShort()
                    }
                    val timePart = when {
                        ev.isMultiDay -> "${ev.startAppDate.formatItalianShort()}–${ev.endAppDate.formatItalianShort()}"
                        ev.allDay -> "Tutto il giorno"
                        ev.startTime != null && ev.endTime != null -> "${ev.startTime}–${ev.endTime}"
                        ev.startTime != null -> "Ore ${ev.startTime}"
                        else -> "Tutto il giorno"
                    }
                    WidgetEventItem(
                        title = ev.title,
                        subtitle = "$datePrefix · $timePart · ${ev.categoryEnum.labelItalian}",
                        startDate = ev.startDate,
                        categoryName = ev.categoryEnum.name,
                        eventId = ev.id
                    )
                }
        }

        fun syncFromEvents(context: Context, events: List<CalendarEvent>) {
            val today = AppDate.today()
            val items = buildUpcomingItems(events, today)
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.eventId)
                        put("title", item.title)
                        put("subtitle", item.subtitle)
                        put("startDate", item.startDate)
                        put("categoryName", item.categoryName)
                    }
                )
            }
            val rawArr = JSONArray()
            events
                .filter { !it.completed && it.endAppDate >= today }
                .sortedWith(
                    compareBy<CalendarEvent> { it.startDate }
                        .thenByDescending { it.allDay }
                        .thenBy { it.startTime ?: "00:00" }
                )
                .take(MAX_RAW_CACHED)
                .forEach { ev ->
                    rawArr.put(
                        JSONObject().apply {
                            put("id", ev.id)
                            put("title", ev.title)
                            put("startDate", ev.startDate)
                            put("endDate", ev.endDate)
                            put("allDay", ev.allDay)
                            put("startTime", ev.startTime ?: JSONObject.NULL)
                            put("endTime", ev.endTime ?: JSONObject.NULL)
                            put("category", ev.category)
                            put("completed", ev.completed)
                        }
                    )
                }
            val nextExam = events
                .filter { !it.completed && it.categoryEnum == EventCategory.EXAM && it.startAppDate >= today }
                .minWithOrNull(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
            val nextExamTitle = nextExam?.title.orEmpty()
            val nextExamDate = nextExam?.startDate.orEmpty()

            val newEventsJson = arr.toString()
            val newRawJson = rawArr.toString()
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevEventsJson = prefs.getString(KEY_EVENTS_JSON, null)
            val prevRawJson = prefs.getString(KEY_RAW_EVENTS_JSON, null)
            val prevExamTitle = prefs.getString(KEY_NEXT_EXAM_TITLE, "").orEmpty()
            val prevExamDate = prefs.getString(KEY_NEXT_EXAM_DATE, "").orEmpty()

            if (newEventsJson != prevEventsJson || newRawJson != prevRawJson ||
                nextExamTitle != prevExamTitle || nextExamDate != prevExamDate
            ) {
                prefs.edit()
                    .putString(KEY_EVENTS_JSON, newEventsJson)
                    .putString(KEY_RAW_EVENTS_JSON, newRawJson)
                    .putString(KEY_NEXT_EXAM_TITLE, nextExamTitle)
                    .putString(KEY_NEXT_EXAM_DATE, nextExamDate)
                    .apply()
            }

            if (prevEventsJson == null || newEventsJson != prevEventsJson ||
                nextExamTitle != prevExamTitle || nextExamDate != prevExamDate
            ) {
                requestUpdate(context)
            }
        }

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, SmartCalendarWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                ids.forEach { id -> updateAppWidget(context, manager, id) }
            }
            ExamCountdownWidgetProvider.requestUpdate(context)
        }

        internal suspend fun markEventCompletedFromWidget(context: Context, eventId: String) {
            val cachedEvents = loadRawCachedEvents(context)
            val updatedCache = cachedEvents.filterNot { it.id == eventId }
            syncFromEvents(context, updatedCache)

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val uiPrefs = context.getSharedPreferences("smartcalendar_ui_prefs", Context.MODE_PRIVATE)
            val isGuest = prefs.getBoolean(KEY_IS_GUEST_MODE, false) || uiPrefs.getBoolean("guest_mode", false)
            val cachedUserId = prefs.getString(KEY_ACTIVE_USER_ID, null)

            runCatching {
                if (isGuest || cachedUserId == LocalCalendarRepository.LOCAL_GUEST_USER_ID) {
                    val dao = LocalCalendarDatabase.getInstance(context.applicationContext).calendarDao()
                    val repo = LocalCalendarRepository(dao)
                    repo.toggleEventCompleted(LocalCalendarRepository.LOCAL_GUEST_USER_ID, eventId, true)
                    val freshEvents = dao.getEventsSnapshot(LocalCalendarRepository.LOCAL_GUEST_USER_ID).map { it.toModel() }
                    val freshSched = dao.getScheduleSnapshot(LocalCalendarRepository.LOCAL_GUEST_USER_ID)?.toModel()
                    if (freshSched != null) {
                        SchoolReminderScheduler(context.applicationContext).syncReminders(freshEvents, freshSched)
                    } else {
                        syncFromEvents(context, freshEvents)
                    }
                } else {
                    val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                        ?: cachedUserId
                        ?: return
                    val dbId = context.getString(R.string.firestore_database_id)
                    val repo = CalendarRepository(FirebaseFirestore.getInstance(dbId))
                    repo.toggleEventCompleted(uid, eventId, true)
                    SchoolReminderScheduler(context.applicationContext).cancelAlarmsForEvent(eventId)
                }
            }
        }

        internal fun loadRawCachedEvents(context: Context): List<CalendarEvent> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val rawEventsJson = prefs.getString(KEY_RAW_EVENTS_JSON, null) ?: return emptyList()
            return try {
                val arr = JSONArray(rawEventsJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                        val startDate = obj.optString("startDate").takeIf { it.isNotBlank() } ?: continue
                        val endDate = obj.optString("endDate").takeIf { it.isNotBlank() } ?: startDate
                        val startTime = if (obj.isNull("startTime")) null else obj.optString("startTime").takeIf { it.isNotBlank() }
                        val endTime = if (obj.isNull("endTime")) null else obj.optString("endTime").takeIf { it.isNotBlank() }
                        add(
                            CalendarEvent(
                                id = obj.optString("id"),
                                title = title,
                                startDate = startDate,
                                endDate = endDate,
                                allDay = obj.optBoolean("allDay", true),
                                startTime = startTime,
                                endTime = endTime,
                                category = obj.optString("category", EventCategory.GENERAL.name),
                                completed = obj.optBoolean("completed", false)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        internal fun loadCachedItems(context: Context, today: AppDate): List<WidgetEventItem> {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val rawEventsJson = prefs.getString(KEY_RAW_EVENTS_JSON, null)
            if (!rawEventsJson.isNullOrBlank()) {
                val parsedRaw = loadRawCachedEvents(context)
                return buildUpcomingItems(parsedRaw, today)
            }

            val raw = prefs.getString(KEY_EVENTS_JSON, null) ?: return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                        val subtitle = obj.optString("subtitle")
                        val startDate = obj.optString("startDate")
                        val categoryName = obj.optString("categoryName", EventCategory.GENERAL.name)
                        val id = obj.optString("id")
                        add(WidgetEventItem(title, subtitle, startDate, categoryName, id))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_smart_calendar)
            val today = AppDate.today()
            val themeColors = UiPreferences.readWidgetThemeColors(context)

            runCatching {
                views.setImageViewBitmap(
                    R.id.widget_bg_image,
                    createLiquidGlassBackgroundBitmap(themeColors)
                )
                views.setImageViewBitmap(
                    R.id.widget_add_button_bg,
                    createAddButtonBitmap(themeColors)
                )
            }

            views.setTextViewText(R.id.widget_today_label, "Oggi · ${today.formatItalianDayMonth()}")
            views.setTextColor(R.id.widget_today_label, themeColors.primaryArgb)

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cachedExamTitle = prefs.getString(KEY_NEXT_EXAM_TITLE, "").orEmpty()
            val cachedExamDate = prefs.getString(KEY_NEXT_EXAM_DATE, "")?.let { AppDate.parseIso(it) }
            val examCountdownLabel = if (cachedExamTitle.isNotBlank() && cachedExamDate != null && cachedExamDate >= today) {
                val days = AppDate.daysBetween(today, cachedExamDate)
                val prefix = when (days) {
                    0 -> "Verifica oggi"
                    1 -> "Verifica domani"
                    else -> "Verifica tra ${days}g"
                }
                "$prefix · $cachedExamTitle"
            } else {
                computeNextExamCountdownLabel(loadRawCachedEvents(context), today)
            }
            if (!examCountdownLabel.isNullOrBlank()) {
                views.setViewVisibility(R.id.widget_exam_countdown, View.VISIBLE)
                views.setTextViewText(R.id.widget_exam_countdown, examCountdownLabel)
                views.setTextColor(R.id.widget_exam_countdown, dotColorFor(context, EventCategory.EXAM.name))
            } else {
                views.setViewVisibility(R.id.widget_exam_countdown, View.GONE)
            }

            val openUpcomingIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_WIDGET_OPEN_UPCOMING, true)
            }
            val openUpcomingPi = PendingIntent.getActivity(
                context,
                9100,
                openUpcomingIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header, openUpcomingPi)
            views.setOnClickPendingIntent(R.id.widget_empty_text, openUpcomingPi)

            val addIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_WIDGET_OPEN_EDITOR, true)
            }
            val addPi = PendingIntent.getActivity(
                context,
                9101,
                addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_button, addPi)

            val items = loadCachedItems(context, today)
            val rowIds = listOf(
                RowIds(
                    containerId = R.id.widget_row_0,
                    bodyId = R.id.widget_row_0_body,
                    dotId = R.id.widget_row_0_dot,
                    titleId = R.id.widget_row_0_title,
                    subtitleId = R.id.widget_row_0_subtitle,
                    checkId = R.id.widget_row_0_check
                ),
                RowIds(
                    containerId = R.id.widget_row_1,
                    bodyId = R.id.widget_row_1_body,
                    dotId = R.id.widget_row_1_dot,
                    titleId = R.id.widget_row_1_title,
                    subtitleId = R.id.widget_row_1_subtitle,
                    checkId = R.id.widget_row_1_check
                ),
                RowIds(
                    containerId = R.id.widget_row_2,
                    bodyId = R.id.widget_row_2_body,
                    dotId = R.id.widget_row_2_dot,
                    titleId = R.id.widget_row_2_title,
                    subtitleId = R.id.widget_row_2_subtitle,
                    checkId = R.id.widget_row_2_check
                ),
                RowIds(
                    containerId = R.id.widget_row_3,
                    bodyId = R.id.widget_row_3_body,
                    dotId = R.id.widget_row_3_dot,
                    titleId = R.id.widget_row_3_title,
                    subtitleId = R.id.widget_row_3_subtitle,
                    checkId = R.id.widget_row_3_check
                )
            )

            if (items.isEmpty()) {
                views.setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
                rowIds.forEach { views.setViewVisibility(it.containerId, View.GONE) }
            } else {
                views.setViewVisibility(R.id.widget_empty_text, View.GONE)
                rowIds.forEachIndexed { idx, row ->
                    val item = items.getOrNull(idx)
                    if (item == null) {
                        views.setViewVisibility(row.containerId, View.GONE)
                    } else {
                        views.setViewVisibility(row.containerId, View.VISIBLE)
                        views.setTextViewText(row.titleId, item.title)
                        views.setTextViewText(row.subtitleId, item.subtitle)
                        val dotColor = dotColorFor(context, item.categoryName)
                        views.setTextColor(row.dotId, dotColor)

                        val rowIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(EXTRA_WIDGET_SELECT_DATE, item.startDate)
                        }
                        val rowPi = PendingIntent.getActivity(
                            context,
                            9110 + idx,
                            rowIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(row.bodyId, rowPi)

                        if (item.eventId.isNotBlank()) {
                            views.setViewVisibility(row.checkId, View.VISIBLE)
                            views.setTextColor(row.checkId, themeColors.tertiaryArgb)
                            val completeIntent = Intent(context, SmartCalendarWidgetProvider::class.java).apply {
                                action = ACTION_WIDGET_TOGGLE_COMPLETE
                                putExtra(EXTRA_WIDGET_EVENT_ID, item.eventId)
                            }
                            val completePi = PendingIntent.getBroadcast(
                                context,
                                9210 + idx,
                                completeIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            views.setOnClickPendingIntent(row.checkId, completePi)
                        } else {
                            views.setViewVisibility(row.checkId, View.GONE)
                        }
                    }
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        internal fun createLiquidGlassBackgroundBitmap(colors: WidgetThemeColors): Bitmap {
            val w = 360
            val h = 240
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val rect = RectF(2f, 2f, w - 2f, h - 2f)
            val radius = 34f

            val deepTranslucent = withAlpha(colors.deepArgb, 208)
            val surfaceTranslucent = withAlpha(colors.surfaceArgb, 214)
            val glowCorner = blendColors(colors.surfaceArgb, colors.primaryArgb, 0.24f).let {
                withAlpha(it, 212)
            }

            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(glowCorner, surfaceTranslucent, deepTranslucent),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, basePaint)

            val gleamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h * 0.42f,
                    intArrayOf(withAlpha(Color.WHITE, 46), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, gleamPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(
                        withAlpha(Color.WHITE, 150),
                        withAlpha(colors.primaryArgb, 130),
                        withAlpha(colors.tertiaryArgb, 95)
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
            return bmp
        }

        private fun createAddButtonBitmap(colors: WidgetThemeColors): Bitmap {
            val size = 76
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val r = size / 2f
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    colors.primaryArgb,
                    colors.tertiaryArgb,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(r, r, r - 2f, fillPaint)
            return bmp
        }

        private fun withAlpha(argb: Int, alpha: Int): Int =
            (argb and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

        private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
            val r1 = Color.red(c1)
            val g1 = Color.green(c1)
            val b1 = Color.blue(c1)
            val r2 = Color.red(c2)
            val g2 = Color.green(c2)
            val b2 = Color.blue(c2)
            val r = (r1 + (r2 - r1) * ratio).toInt().coerceIn(0, 255)
            val g = (g1 + (g2 - g1) * ratio).toInt().coerceIn(0, 255)
            val b = (b1 + (b2 - b1) * ratio).toInt().coerceIn(0, 255)
            return Color.rgb(r, g, b)
        }

        private fun dotColorFor(context: Context, categoryName: String): Int =
            UiPreferences.readWidgetCategoryColorArgb(context, EventCategory.fromRaw(categoryName))

        private data class RowIds(
            val containerId: Int,
            val bodyId: Int,
            val dotId: Int,
            val titleId: Int,
            val subtitleId: Int,
            val checkId: Int
        )
    }
}
