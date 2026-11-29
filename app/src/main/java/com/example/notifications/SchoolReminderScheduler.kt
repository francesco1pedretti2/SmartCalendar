package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventAlertRule
import com.example.model.EventCategory
import com.example.model.SchoolScheduleSettings
import com.example.widget.SmartCalendarWidgetProvider
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class ScheduledAlarmSpec(
    val requestCode: Int,
    val triggerAtMillis: Long,
    val channelId: String,
    val title: String,
    val body: String,
    val openCheckIn: Boolean,
    val targetDate: String,
    val eventId: String = ""
)

data class ActiveNotificationRecord(
    val notificationId: Int,
    val channelId: String,
    val title: String,
    val body: String,
    val openCheckIn: Boolean,
    val targetDate: String,
    val eventId: String,
    val shownAtMillis: Long
)

class SchoolReminderScheduler(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun syncReminders(
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ) {
        NotificationHelper.ensureChannels(context)
        com.example.data.UiPreferences.cacheScheduleForQuietMode(context, schedule)
        SmartCalendarWidgetProvider.syncFromEvents(context, events)

        val now = System.currentTimeMillis()
        val today = AppDate.today()
        val specs = buildAlarmSpecs(events, schedule, now, today)

        val activeUncompletedIds = events.asSequence()
            .filter { !it.completed && it.id.isNotBlank() }
            .map { it.id }
            .toSet()
        pruneSnoozesForInactiveEvents(activeUncompletedIds)
        pruneActiveNotificationsForInactiveEvents(activeUncompletedIds)

        val persistedArray = JSONArray()
        specs.forEach { spec ->
            persistedArray.put(
                JSONObject().apply {
                    put("requestCode", spec.requestCode)
                    put("triggerAtMillis", spec.triggerAtMillis)
                    put("channelId", spec.channelId)
                    put("title", spec.title)
                    put("body", spec.body)
                    put("openCheckIn", spec.openCheckIn)
                    put("targetDate", spec.targetDate)
                    if (spec.eventId.isNotBlank()) {
                        put("eventId", spec.eventId)
                    }
                }
            )
        }
        val newJson = persistedArray.toString()
        val previousJson = prefs.getString(KEY_ALARMS_JSON, null)
        if (newJson == previousJson) return

        cancelPreviouslyScheduledAlarms()
        specs.forEach { spec ->
            scheduleSingleAlarm(spec)
        }
        prefs.edit().putString(KEY_ALARMS_JSON, newJson).apply()
    }

    fun rescheduleFromCache() {
        val raw = prefs.getString(KEY_ALARMS_JSON, null)
        val now = System.currentTimeMillis()
        if (!raw.isNullOrBlank()) {
            try {
                val array = JSONArray(raw)
                for (i in 0 until array.length().coerceAtMost(MAX_SCHEDULED_ALARMS)) {
                    val obj = array.getJSONObject(i)
                    val triggerAt = obj.getLong("triggerAtMillis")
                    if (triggerAt > now) {
                        scheduleSingleAlarm(
                            ScheduledAlarmSpec(
                                requestCode = obj.getInt("requestCode"),
                                triggerAtMillis = triggerAt,
                                channelId = obj.getString("channelId"),
                                title = obj.getString("title"),
                                body = obj.getString("body"),
                                openCheckIn = obj.optBoolean("openCheckIn", false),
                                targetDate = obj.optString("targetDate", ""),
                                eventId = obj.optString("eventId", "")
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Ignore malformed cache
            }
        }
        rescheduleSnoozesFromCache(now)
    }

    fun scheduleSnooze15Min(
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        openCheckIn: Boolean,
        targetDate: String?,
        eventId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        NotificationHelper.ensureChannels(context)
        val triggerAtMillis = nowMillis + SNOOZE_DELAY_MILLIS
        val spec = ScheduledAlarmSpec(
            requestCode = notificationId,
            triggerAtMillis = triggerAtMillis,
            channelId = channelId,
            title = title,
            body = body,
            openCheckIn = openCheckIn,
            targetDate = targetDate.orEmpty(),
            eventId = eventId.orEmpty()
        )
        scheduleSingleAlarm(
            spec = spec,
            isSnooze = true,
            overrideAlarmRequestCode = snoozeAlarmRequestCode(notificationId)
        )
        saveSnoozeEntry(spec)
    }

    fun consumeSnoozeEntry(notificationId: Int) {
        val array = readSnoozeArray() ?: return
        val remaining = JSONArray()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optInt("requestCode", -1) != notificationId) {
                remaining.put(obj)
            }
        }
        prefs.edit().putString(KEY_SNOOZED_ALARMS_JSON, remaining.toString()).apply()
    }

    fun cancelSnooze(notificationId: Int, eventId: String? = null) {
        cancelSingleAlarmByCode(snoozeAlarmRequestCode(notificationId))
        val array = readSnoozeArray() ?: return
        val remaining = JSONArray()
        val now = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val reqCode = obj.optInt("requestCode", -1)
            val entryEventId = obj.optString("eventId", "")
            val matchesNotif = reqCode == notificationId
            val matchesEvent = !eventId.isNullOrBlank() && entryEventId == eventId
            if (matchesNotif || matchesEvent) {
                cancelSingleAlarmByCode(snoozeAlarmRequestCode(reqCode))
            } else if (obj.optLong("triggerAtMillis", 0L) > now) {
                remaining.put(obj)
            }
        }
        prefs.edit().putString(KEY_SNOOZED_ALARMS_JSON, remaining.toString()).apply()
    }

    fun cancelAlarmsForEvent(eventId: String) {
        if (eventId.isBlank()) return
        cancelSnooze(-1, eventId)
        removeActiveNotification(-1, eventId)
        val raw = prefs.getString(KEY_ALARMS_JSON, null) ?: return
        try {
            val array = JSONArray(raw)
            val remaining = JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("eventId", "") == eventId) {
                    val code = obj.optInt("requestCode", -1)
                    if (code >= 0) {
                        cancelSingleAlarmByCode(code)
                    }
                } else {
                    remaining.put(obj)
                }
            }
            prefs.edit().putString(KEY_ALARMS_JSON, remaining.toString()).apply()
        } catch (_: Exception) {
            // Ignore malformed cache
        }
    }

    fun recordActiveNotification(
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        openCheckIn: Boolean,
        targetDate: String?,
        eventId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val current = readActiveNotificationRecords()
        val updated = filterValidActiveNotifications(
            records = current.filterNot { it.notificationId == notificationId } + ActiveNotificationRecord(
                notificationId = notificationId,
                channelId = channelId,
                title = title,
                body = body,
                openCheckIn = openCheckIn,
                targetDate = targetDate.orEmpty(),
                eventId = eventId.orEmpty(),
                shownAtMillis = nowMillis
            ),
            nowMillis = nowMillis
        )
        writeActiveNotificationRecords(updated)
    }

    fun removeActiveNotification(notificationId: Int, eventId: String? = null) {
        val current = readActiveNotificationRecords()
        if (current.isEmpty()) return
        val remaining = current.filterNot { rec ->
            (notificationId >= 0 && rec.notificationId == notificationId) ||
                (!eventId.isNullOrBlank() && rec.eventId == eventId)
        }
        if (remaining.size != current.size) {
            writeActiveNotificationRecords(remaining)
        }
    }

    fun repostUnfinishedNotifications(nowMillis: Long = System.currentTimeMillis()) {
        val stored = readActiveNotificationRecords()
        if (stored.isEmpty()) return
        val valid = filterValidActiveNotifications(stored, nowMillis)
        if (valid.size != stored.size) {
            writeActiveNotificationRecords(valid)
        }
        if (valid.isEmpty()) return

        val visibleIds = runCatching {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.activeNotifications?.mapTo(HashSet()) { it.id } ?: emptySet()
        }.getOrDefault(emptySet())

        valid.forEach { rec ->
            if (rec.notificationId !in visibleIds) {
                NotificationHelper.showNotification(
                    context = context,
                    notificationId = rec.notificationId,
                    channelId = rec.channelId,
                    title = rec.title,
                    body = rec.body,
                    openCheckIn = rec.openCheckIn,
                    targetDate = rec.targetDate.takeIf { it.isNotBlank() },
                    eventId = rec.eventId.takeIf { it.isNotBlank() },
                    silent = true,
                    persistAsActive = false
                )
            }
        }
    }

    private fun pruneActiveNotificationsForInactiveEvents(activeUncompletedIds: Set<String>) {
        val current = readActiveNotificationRecords()
        if (current.isEmpty()) return
        val now = System.currentTimeMillis()
        val mgr = NotificationManagerCompat.from(context)
        val kept = mutableListOf<ActiveNotificationRecord>()
        var changed = false
        current.forEach { rec ->
            val isStaleEvent = rec.eventId.isNotBlank() &&
                rec.eventId != NotificationHelper.TEST_EVENT_ID &&
                rec.eventId !in activeUncompletedIds
            val isExpired = now - rec.shownAtMillis > ACTIVE_NOTIFICATION_MAX_AGE_MILLIS
            if (isStaleEvent || isExpired) {
                changed = true
                if (isStaleEvent) {
                    runCatching { mgr.cancel(rec.notificationId) }
                }
            } else {
                kept.add(rec)
            }
        }
        if (changed) {
            writeActiveNotificationRecords(kept)
        }
    }

    private fun readActiveNotificationRecords(): List<ActiveNotificationRecord> {
        val raw = prefs.getString(KEY_ACTIVE_NOTIFICATIONS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val notifId = obj.optInt("notificationId", -1)
                    if (notifId < 0) continue
                    add(
                        ActiveNotificationRecord(
                            notificationId = notifId,
                            channelId = obj.optString("channelId", NotificationHelper.CHANNEL_EVENTS),
                            title = obj.optString("title", "Promemoria SmartCalendar"),
                            body = obj.optString("body", ""),
                            openCheckIn = obj.optBoolean("openCheckIn", false),
                            targetDate = obj.optString("targetDate", ""),
                            eventId = obj.optString("eventId", ""),
                            shownAtMillis = obj.optLong("shownAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeActiveNotificationRecords(records: List<ActiveNotificationRecord>) {
        val arr = JSONArray()
        records.takeLast(MAX_ACTIVE_NOTIFICATIONS).forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("notificationId", rec.notificationId)
                    put("channelId", rec.channelId)
                    put("title", rec.title)
                    put("body", rec.body)
                    put("openCheckIn", rec.openCheckIn)
                    put("targetDate", rec.targetDate)
                    if (rec.eventId.isNotBlank()) put("eventId", rec.eventId)
                    put("shownAtMillis", rec.shownAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_ACTIVE_NOTIFICATIONS_JSON, arr.toString()).apply()
    }

    fun sendTestCheckInNotification() {
        NotificationHelper.showNotification(
            context = context,
            notificationId = 9001,
            channelId = NotificationHelper.CHANNEL_CHECKIN,
            title = "Fine lezioni!",
            body = "Oggi hai nuove verifiche, compiti o altri eventi? Tocca qui per aggiungerli.",
            openCheckIn = true,
            targetDate = AppDate.today().toIsoString()
        )
    }

    fun sendTestExamNotification() {
        NotificationHelper.showNotification(
            context = context,
            notificationId = 9002,
            channelId = NotificationHelper.CHANNEL_EXAM,
            title = "Tra 3 giorni: Verifica di Matematica",
            body = "Promemoria automatico (-7g / -3g / -1g) attivo su SmartCalendar.",
            openCheckIn = false,
            targetDate = AppDate.today().plusDays(3).toIsoString(),
            eventId = NotificationHelper.TEST_EVENT_ID
        )
    }

    fun sendTestEveningDigestNotification(
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings
    ) {
        val tomorrow = AppDate.today().plusDays(1)
        val summary = buildEveningDigestSummary(tomorrow, events, schedule)
            ?: ("Zaino e impegni di domani (${tomorrow.formatItalianShort()})" to
                "Nessun compito urgente domani: goditi la serata o controlla il calendario.")
        NotificationHelper.showNotification(
            context = context,
            notificationId = 9003,
            channelId = NotificationHelper.CHANNEL_DIGEST,
            title = summary.first,
            body = summary.second,
            openCheckIn = false,
            targetDate = tomorrow.toIsoString()
        )
    }

    private fun scheduleSingleAlarm(
        spec: ScheduledAlarmSpec,
        isSnooze: Boolean = false,
        overrideAlarmRequestCode: Int? = null
    ) {
        val mgr = alarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, spec.requestCode)
            putExtra(ReminderReceiver.EXTRA_CHANNEL_ID, spec.channelId)
            putExtra(ReminderReceiver.EXTRA_TITLE, spec.title)
            putExtra(ReminderReceiver.EXTRA_BODY, spec.body)
            putExtra(ReminderReceiver.EXTRA_OPEN_CHECKIN, spec.openCheckIn)
            putExtra(ReminderReceiver.EXTRA_TARGET_DATE, spec.targetDate)
            if (spec.eventId.isNotBlank()) {
                putExtra(ReminderReceiver.EXTRA_EVENT_ID, spec.eventId)
            }
            if (isSnooze) {
                putExtra(ReminderReceiver.EXTRA_IS_SNOOZE, true)
            }
        }
        val pi = PendingIntent.getBroadcast(
            context,
            overrideAlarmRequestCode ?: spec.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, spec.triggerAtMillis, pi)
            } else {
                mgr.set(AlarmManager.RTC_WAKEUP, spec.triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            runCatching { mgr.set(AlarmManager.RTC_WAKEUP, spec.triggerAtMillis, pi) }
        } catch (_: IllegalStateException) {
            // Defensive guard against OS concurrent alarm cap
        }
    }

    private fun cancelSingleAlarmByCode(requestCode: Int) {
        val mgr = alarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            mgr.cancel(pi)
            pi.cancel()
        }
    }

    private fun readSnoozeArray(): JSONArray? {
        val raw = prefs.getString(KEY_SNOOZED_ALARMS_JSON, null) ?: return null
        return runCatching { JSONArray(raw) }.getOrNull()
    }

    private fun saveSnoozeEntry(spec: ScheduledAlarmSpec) {
        val existing = readSnoozeArray() ?: JSONArray()
        val updated = JSONArray()
        val now = System.currentTimeMillis()
        for (i in 0 until existing.length()) {
            val obj = existing.optJSONObject(i) ?: continue
            val code = obj.optInt("requestCode", -1)
            val triggerAt = obj.optLong("triggerAtMillis", 0L)
            if (code != spec.requestCode && triggerAt > now) {
                updated.put(obj)
            }
        }
        updated.put(
            JSONObject().apply {
                put("requestCode", spec.requestCode)
                put("triggerAtMillis", spec.triggerAtMillis)
                put("channelId", spec.channelId)
                put("title", spec.title)
                put("body", spec.body)
                put("openCheckIn", spec.openCheckIn)
                put("targetDate", spec.targetDate)
                if (spec.eventId.isNotBlank()) {
                    put("eventId", spec.eventId)
                }
            }
        )
        prefs.edit().putString(KEY_SNOOZED_ALARMS_JSON, updated.toString()).apply()
    }

    private fun rescheduleSnoozesFromCache(now: Long) {
        val array = readSnoozeArray() ?: return
        val active = JSONArray()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val triggerAt = obj.optLong("triggerAtMillis", 0L)
            val reqCode = obj.optInt("requestCode", -1)
            if (reqCode < 0) continue
            val channelId = obj.optString("channelId", NotificationHelper.CHANNEL_EVENTS)
            val title = obj.optString("title", "Promemoria SmartCalendar")
            val body = obj.optString("body", "")
            val openCheckIn = obj.optBoolean("openCheckIn", false)
            val targetDate = obj.optString("targetDate", "")
            val eventId = obj.optString("eventId", "")

            if (triggerAt > now) {
                scheduleSingleAlarm(
                    spec = ScheduledAlarmSpec(
                        requestCode = reqCode,
                        triggerAtMillis = triggerAt,
                        channelId = channelId,
                        title = title,
                        body = body,
                        openCheckIn = openCheckIn,
                        targetDate = targetDate,
                        eventId = eventId
                    ),
                    isSnooze = true,
                    overrideAlarmRequestCode = snoozeAlarmRequestCode(reqCode)
                )
                active.put(obj)
            } else if (now - triggerAt <= ACTIVE_NOTIFICATION_MAX_AGE_MILLIS) {
                // Snooze deadline elapsed while phone was turned off or updating -> show now
                NotificationHelper.showNotification(
                    context = context,
                    notificationId = reqCode,
                    channelId = channelId,
                    title = title,
                    body = body,
                    openCheckIn = openCheckIn,
                    targetDate = targetDate.takeIf { it.isNotBlank() },
                    eventId = eventId.takeIf { it.isNotBlank() },
                    silent = false,
                    persistAsActive = true
                )
            }
        }
        prefs.edit().putString(KEY_SNOOZED_ALARMS_JSON, active.toString()).apply()
    }

    private fun pruneSnoozesForInactiveEvents(activeUncompletedIds: Set<String>) {
        val array = readSnoozeArray() ?: return
        val now = System.currentTimeMillis()
        val kept = JSONArray()
        var changed = false
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val triggerAt = obj.optLong("triggerAtMillis", 0L)
            val eventId = obj.optString("eventId", "")
            val reqCode = obj.optInt("requestCode", -1)
            val isStaleEvent = eventId.isNotBlank() &&
                eventId != NotificationHelper.TEST_EVENT_ID &&
                eventId !in activeUncompletedIds
            if (triggerAt <= now || isStaleEvent) {
                if (isStaleEvent && reqCode >= 0) {
                    cancelSingleAlarmByCode(snoozeAlarmRequestCode(reqCode))
                }
                changed = true
            } else {
                kept.put(obj)
            }
        }
        if (changed) {
            prefs.edit().putString(KEY_SNOOZED_ALARMS_JSON, kept.toString()).apply()
        }
    }

    private fun cancelPreviouslyScheduledAlarms() {
        val mgr = alarmManager ?: return
        val raw = prefs.getString(KEY_ALARMS_JSON, null) ?: return
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val code = obj.getInt("requestCode")
                val intent = Intent(context, ReminderReceiver::class.java)
                val pi = PendingIntent.getBroadcast(
                    context,
                    code,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    mgr.cancel(pi)
                    pi.cancel()
                }
            }
        } catch (_: Exception) {
            // Ignore malformed cache
        }
    }

    companion object {
        private const val PREFS_NAME = "scuolaglass_reminders"
        private const val KEY_ALARMS_JSON = "scheduled_alarms_json"
        private const val KEY_SNOOZED_ALARMS_JSON = "snoozed_alarms_json"
        private const val KEY_ACTIVE_NOTIFICATIONS_JSON = "active_notifications_json"
        const val MAX_SCHEDULED_ALARMS = 250
        const val MAX_ACTIVE_NOTIFICATIONS = 40
        const val SNOOZE_DELAY_MILLIS = 15L * 60L * 1000L
        const val ACTIVE_NOTIFICATION_MAX_AGE_MILLIS = 7L * 24L * 60L * 60L * 1000L

        internal fun snoozeAlarmRequestCode(notificationId: Int): Int =
            2_000_000 + (abs(notificationId) % 500_000)

        internal fun filterValidActiveNotifications(
            records: List<ActiveNotificationRecord>,
            nowMillis: Long
        ): List<ActiveNotificationRecord> = records
            .filter { rec ->
                rec.notificationId >= 0 &&
                    rec.shownAtMillis > 0L &&
                    (nowMillis - rec.shownAtMillis) in 0L..ACTIVE_NOTIFICATION_MAX_AGE_MILLIS
            }
            .distinctBy { it.notificationId }
            .sortedBy { it.shownAtMillis }
            .takeLast(MAX_ACTIVE_NOTIFICATIONS)

        internal fun buildAlarmSpecs(
            events: List<CalendarEvent>,
            schedule: SchoolScheduleSettings,
            now: Long,
            today: AppDate
        ): List<ScheduledAlarmSpec> {
            val specs = mutableListOf<ScheduledAlarmSpec>()
            val usedCodes = HashSet<Int>()

            fun allocateCode(key: String): Int {
                var candidate = 10000 + (abs(key.hashCode()) % 800000)
                while (!usedCodes.add(candidate)) {
                    candidate = 10000 + ((candidate + 1) % 800000)
                }
                return candidate
            }

            // 1. Event reminders within a 120-day rolling horizon (per-event custom alerts or category defaults)
            val alarmHorizonEnd = today.plusDays(120)
            events.asSequence()
                .filter { !it.completed }
                .forEach { event ->
                    val eventDate = event.startAppDate
                    if (eventDate > alarmHorizonEnd) return@forEach
                    val customRules = event.customAlertRules()
                    if (customRules != null) {
                        val channel = when (event.categoryEnum) {
                            EventCategory.EXAM -> NotificationHelper.CHANNEL_EXAM
                            EventCategory.HOMEWORK -> NotificationHelper.CHANNEL_HOMEWORK
                            else -> NotificationHelper.CHANNEL_EVENTS
                        }
                        customRules.forEachIndexed { idx, rule ->
                            val triggerMillis: Long = when (rule) {
                                is EventAlertRule.DaysBefore -> {
                                    eventDate.minusDays(rule.days)
                                        .toCalendar(rule.time.hour, rule.time.minute)
                                        .timeInMillis
                                }
                                is EventAlertRule.MinutesBefore -> {
                                    val sTime = event.startAppTime
                                    if (!event.allDay && sTime != null) {
                                        eventDate.toCalendar(sTime.hour, sTime.minute).timeInMillis -
                                            rule.minutes * 60L * 1000L
                                    } else {
                                        eventDate.toCalendar(8, 30).timeInMillis - rule.minutes * 60L * 1000L
                                    }
                                }
                                is EventAlertRule.ExactDateTime -> {
                                    rule.date.toCalendar(rule.time.hour, rule.time.minute).timeInMillis
                                }
                            }
                            if (triggerMillis > now) {
                                val notifTitle = when (rule) {
                                    is EventAlertRule.DaysBefore -> when (rule.days) {
                                        0 -> "Oggi: ${event.title}"
                                        1 -> "Domani: ${event.title}"
                                        7 -> "Tra 1 settimana: ${event.title}"
                                        else -> "Tra ${rule.days} giorni: ${event.title}"
                                    }
                                    is EventAlertRule.MinutesBefore -> "Promemoria (${rule.formatItalian()}): ${event.title}"
                                    is EventAlertRule.ExactDateTime -> "Promemoria: ${event.title}"
                                }
                                val timeInfo = event.startTime?.let { " alle $it" } ?: ""
                                specs.add(
                                    ScheduledAlarmSpec(
                                        requestCode = allocateCode("custom_${event.id}_${idx}_${rule.encode()}"),
                                        triggerAtMillis = triggerMillis,
                                        channelId = channel,
                                        title = notifTitle,
                                        body = "${event.categoryEnum.labelItalian} · ${eventDate.formatItalianDayMonth()}$timeInfo",
                                        openCheckIn = false,
                                        targetDate = event.startDate,
                                        eventId = event.id
                                    )
                                )
                            }
                        }
                        return@forEach
                    }

                    when (event.categoryEnum) {
                        EventCategory.EXAM -> {
                            schedule.effectiveDateAlertRules(EventCategory.EXAM).forEachIndexed { idx, rule ->
                                val daysBefore = rule.days
                                val triggerDate = eventDate.minusDays(daysBefore)
                                var triggerMillis = triggerDate.toCalendar(rule.time.hour, rule.time.minute).timeInMillis
                                if (daysBefore == 1 && triggerMillis <= now && eventDate > today) {
                                    val morningOf = eventDate.toCalendar(7, 30).timeInMillis
                                    if (morningOf > now) triggerMillis = morningOf
                                }
                                if (triggerMillis > now) {
                                    val notifTitle = when (daysBefore) {
                                        0 -> "Oggi hai: ${event.title}"
                                        1 -> "Domani hai: ${event.title}"
                                        7 -> "Tra 1 settimana: ${event.title}"
                                        14 -> "Tra 2 settimane: ${event.title}"
                                        else -> "Tra $daysBefore giorni: ${event.title}"
                                    }
                                    val body = buildString {
                                        append("Verifica fissata per ${eventDate.formatItalianDayMonth()}")
                                        event.startTime?.let { append(" alle $it") }
                                        append(". Prepara ripasso e materiale!")
                                    }
                                    specs.add(
                                        ScheduledAlarmSpec(
                                            requestCode = allocateCode("exam_${event.id}_${idx}_${rule.encode()}"),
                                            triggerAtMillis = triggerMillis,
                                            channelId = NotificationHelper.CHANNEL_EXAM,
                                            title = notifTitle,
                                            body = body,
                                            openCheckIn = false,
                                            targetDate = event.startDate,
                                            eventId = event.id
                                        )
                                    )
                                }
                            }
                        }

                        EventCategory.HOMEWORK -> {
                            schedule.effectiveDateAlertRules(EventCategory.HOMEWORK).forEachIndexed { idx, rule ->
                                val daysBefore = rule.days
                                val triggerDate = eventDate.minusDays(daysBefore)
                                var triggerMillis = triggerDate.toCalendar(rule.time.hour, rule.time.minute).timeInMillis
                                if (daysBefore == 1 && triggerMillis <= now && eventDate > today) {
                                    val morningOf = eventDate.toCalendar(7, 30).timeInMillis
                                    if (morningOf > now) triggerMillis = morningOf
                                }
                                if (triggerMillis > now) {
                                    val notifTitle = when (daysBefore) {
                                        0 -> "Compito per oggi: ${event.title}"
                                        1 -> "Compito per domani: ${event.title}"
                                        7 -> "Compito tra 1 settimana: ${event.title}"
                                        else -> "Compito tra $daysBefore giorni: ${event.title}"
                                    }
                                    specs.add(
                                        ScheduledAlarmSpec(
                                            requestCode = allocateCode("hw_${event.id}_${idx}_${rule.encode()}"),
                                            triggerAtMillis = triggerMillis,
                                            channelId = NotificationHelper.CHANNEL_HOMEWORK,
                                            title = notifTitle,
                                            body = "Consegna prevista per ${eventDate.formatItalianDayMonth()}. Ricordati di completarlo!",
                                            openCheckIn = false,
                                            targetDate = event.startDate,
                                            eventId = event.id
                                        )
                                    )
                                }
                            }
                        }

                        EventCategory.BIRTHDAY -> {
                            schedule.effectiveDateAlertRules(EventCategory.BIRTHDAY).forEachIndexed { idx, rule ->
                                val daysBefore = rule.days
                                val triggerDate = eventDate.minusDays(daysBefore)
                                val triggerMillis = triggerDate.toCalendar(rule.time.hour, rule.time.minute).timeInMillis
                                if (triggerMillis > now) {
                                    val notifTitle = when (daysBefore) {
                                        0 -> "Oggi è: ${event.title}!"
                                        1 -> "Domani è: ${event.title}!"
                                        7 -> "Tra 1 settimana: ${event.title}"
                                        else -> "Tra $daysBefore giorni: ${event.title}"
                                    }
                                    specs.add(
                                        ScheduledAlarmSpec(
                                            requestCode = allocateCode("bday_${event.id}_${idx}_${rule.encode()}"),
                                            triggerAtMillis = triggerMillis,
                                            channelId = NotificationHelper.CHANNEL_EVENTS,
                                            title = notifTitle,
                                            body = "Compleanno su SmartCalendar (${eventDate.formatItalianDayMonth()}). Non dimenticare gli auguri!",
                                            openCheckIn = false,
                                            targetDate = event.startDate,
                                            eventId = event.id
                                        )
                                    )
                                }
                            }
                        }

                        EventCategory.GENERAL -> {
                            val startAppTime = event.startAppTime
                            if (!event.allDay && startAppTime != null) {
                                schedule.effectiveTimedAlertRules().forEachIndexed { idx, rule ->
                                    val minsBefore = rule.minutes.toLong()
                                    val triggerMillis = eventDate.toCalendar(startAppTime.hour, startAppTime.minute)
                                        .timeInMillis - minsBefore * 60L * 1000L
                                    if (triggerMillis > now) {
                                        val leadLabel = SchoolScheduleSettings.formatTimedMinutesShort(minsBefore)
                                        specs.add(
                                            ScheduledAlarmSpec(
                                                requestCode = allocateCode("gen_timed_${event.id}_${idx}_${rule.encode()}"),
                                                triggerAtMillis = triggerMillis,
                                                channelId = NotificationHelper.CHANNEL_EVENTS,
                                                title = "Promemoria: ${event.title}",
                                                body = "${eventDate.formatItalianDayMonth()} alle ${event.startTime} ($leadLabel)",
                                                openCheckIn = false,
                                                targetDate = event.startDate,
                                                eventId = event.id
                                            )
                                        )
                                    }
                                }
                            } else {
                                schedule.effectiveDateAlertRules(EventCategory.GENERAL).forEachIndexed { idx, rule ->
                                    val daysBefore = rule.days
                                    val triggerDate = eventDate.minusDays(daysBefore)
                                    val triggerMillis = triggerDate.toCalendar(rule.time.hour, rule.time.minute).timeInMillis
                                    if (triggerMillis > now) {
                                        val notifTitle = when (daysBefore) {
                                            0 -> "Oggi: ${event.title}"
                                            1 -> "Domani: ${event.title}"
                                            7 -> "Tra 1 settimana: ${event.title}"
                                            else -> "Tra $daysBefore giorni: ${event.title}"
                                        }
                                        val spanNote = if (event.isMultiDay) {
                                            "Dal ${event.startAppDate.formatItalianDayMonth()} al ${event.endAppDate.formatItalianDayMonth()}"
                                        } else {
                                            "${eventDate.formatItalianDayMonth()} (tutto il giorno)"
                                        }
                                        specs.add(
                                            ScheduledAlarmSpec(
                                                requestCode = allocateCode("gen_date_${event.id}_${idx}_${rule.encode()}"),
                                                triggerAtMillis = triggerMillis,
                                                channelId = NotificationHelper.CHANNEL_EVENTS,
                                                title = notifTitle,
                                                body = spanNote,
                                                openCheckIn = false,
                                                targetDate = event.startDate,
                                                eventId = event.id
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

            // 2. Daily after-school check-in alarms for the next 7 days
            if (schedule.dailyCheckInEnabled) {
                for (offset in 0..7) {
                    val date = today.plusDays(offset)
                    val daySched = schedule.effectiveDaySchedule(date)
                    if (daySched.enabled) {
                        val endTime = AppTime.parse(daySched.endTime) ?: AppTime(13, 20)
                        val triggerMillis = date.toCalendar(endTime.hour, endTime.minute).timeInMillis
                        if (triggerMillis > now) {
                            specs.add(
                                ScheduledAlarmSpec(
                                    requestCode = allocateCode("checkin_${date.toIsoString()}"),
                                    triggerAtMillis = triggerMillis,
                                    channelId = NotificationHelper.CHANNEL_CHECKIN,
                                    title = "Fine lezioni (${daySched.endTime})!",
                                    body = "Oggi sono state aggiunte verifiche, compiti o altri eventi? Tocca per segnarli subito.",
                                    openCheckIn = true,
                                    targetDate = date.toIsoString()
                                )
                            )
                        }
                    }
                }
            }

            // 3. Evening summary digest for tomorrow's backpack, homework and exams
            if (schedule.eveningDigestEnabled) {
                val digestHour = schedule.eveningDigestHour.toInt().coerceIn(0, 23)
                val digestMinute = schedule.eveningDigestMinute.toInt().coerceIn(0, 59)
                for (offset in 0..6) {
                    val date = today.plusDays(offset)
                    val triggerMillis = date.toCalendar(digestHour, digestMinute).timeInMillis
                    if (triggerMillis > now) {
                        val tomorrow = date.plusDays(1)
                        val summary = buildEveningDigestSummary(tomorrow, events, schedule)
                        if (summary != null) {
                            specs.add(
                                ScheduledAlarmSpec(
                                    requestCode = allocateCode("digest_${date.toIsoString()}"),
                                    triggerAtMillis = triggerMillis,
                                    channelId = NotificationHelper.CHANNEL_DIGEST,
                                    title = summary.first,
                                    body = summary.second,
                                    openCheckIn = false,
                                    targetDate = tomorrow.toIsoString()
                                )
                            )
                        }
                    }
                }
            }

            return specs
                .sortedBy { it.triggerAtMillis }
                .take(MAX_SCHEDULED_ALARMS)
        }

        internal fun buildEveningDigestSummary(
            tomorrow: AppDate,
            events: List<CalendarEvent>,
            schedule: SchoolScheduleSettings
        ): Pair<String, String>? {
            val tomorrowEvents = events.filter { it.occursOn(tomorrow) }
            val backpack = schedule.tomorrowBackpackItems(tomorrow, tomorrowEvents)
            val upcomingExam = events
                .filter { !it.completed && it.categoryEnum == EventCategory.EXAM && it.startAppDate >= tomorrow }
                .minWithOrNull(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
            val daysToExam = upcomingExam?.let { AppDate.daysBetween(tomorrow.minusDays(1), it.startAppDate) }

            val parts = mutableListOf<String>()
            if (backpack.isNotEmpty()) {
                val shown = backpack.take(5).joinToString(", ")
                val extra = if (backpack.size > 5) " (+${backpack.size - 5})" else ""
                parts.add("Zaino/domani: $shown$extra")
            }
            if (upcomingExam != null && daysToExam != null && daysToExam in 1..7) {
                val whenLabel = if (daysToExam == 1) "domani" else "tra $daysToExam giorni"
                val examLine = "Verifica $whenLabel: ${upcomingExam.title}"
                if (parts.none { it.contains(upcomingExam.title) }) {
                    parts.add(examLine)
                }
            }
            if (parts.isEmpty()) return null
            val title = "Riepilogo domani · ${tomorrow.formatItalianShort()}"
            return title to parts.joinToString("\n")
        }
    }
}
