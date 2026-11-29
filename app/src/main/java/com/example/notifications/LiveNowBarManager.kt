package com.example.notifications

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.UiPreferences
import com.example.model.AppDate
import com.example.model.AppTime
import com.example.model.CalendarEvent
import com.example.model.EventCategory
import com.example.model.SchoolLesson
import com.example.model.SchoolScheduleSettings
import java.util.Calendar

data class LiveBarActionSpec(
    val iconRes: Int,
    val label: String,
    val pendingIntent: PendingIntent
)

data class LiveNowCandidate(
    val key: String,
    val title: String,
    val body: String,
    val chipText: String,
    val startMillis: Long,
    val endMillis: Long,
    val useChronometer: Boolean,
    val isCountdown: Boolean,
    val targetDateIso: String?,
    val eventId: String? = null,
    val accentArgb: Int = 0xFF38BDF8.toInt()
) {
    fun progressOutOf1000(nowMillis: Long): Int {
        val total = (endMillis - startMillis).coerceAtLeast(1L)
        val elapsed = (nowMillis - startMillis).coerceIn(0L, total)
        return ((elapsed * 1000L) / total).toInt().coerceIn(0, 1000)
    }
}

object LiveNowBarManager {

    const val LIVE_FOCUS_NOTIF_ID = 88500
    const val LIVE_ACTIVITY_NOTIF_ID = 88510

    private const val PREFS_NAME = "smartcalendar_live_now_bar"
    private const val KEY_PINNED_JSON = "pinned_live_key"
    private const val KEY_PINNED_TITLE = "pinned_live_title"
    private const val KEY_PINNED_BODY = "pinned_live_body"
    private const val KEY_PINNED_CHIP = "pinned_live_chip"
    private const val KEY_PINNED_START = "pinned_live_start"
    private const val KEY_PINNED_END = "pinned_live_end"
    private const val KEY_PINNED_DATE = "pinned_live_date"
    private const val KEY_PINNED_EVENT_ID = "pinned_live_event_id"
    private const val KEY_DISMISSED_KEYS = "dismissed_live_keys"

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (!NotificationHelper.hasNotificationPermission(context)) return false
        return if (Build.VERSION.SDK_INT >= 36) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.canPostPromotedNotifications() ?: false
        } else {
            true
        }
    }

    fun isLiveNowBarEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences("smartcalendar_ui_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("live_now_bar_enabled", true)
    }

    fun isAutoLiveLessonsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences("smartcalendar_ui_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("auto_live_lessons", false)
    }

    fun openLiveNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= 36) {
            Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS").apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun postPromotedLiveNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        shortChipText: String,
        progressOutOf1000: Int,
        whenMillis: Long,
        useChronometer: Boolean,
        isCountdown: Boolean,
        accentArgb: Int,
        contentIntent: PendingIntent,
        deleteIntent: PendingIntent,
        actions: List<LiveBarActionSpec>
    ) {
        NotificationHelper.ensureChannels(context)
        if (!NotificationHelper.hasNotificationPermission(context)) return

        val clampedProgress = progressOutOf1000.coerceIn(0, 1000)
        val cleanChip = shortChipText.trim().take(7).ifBlank { "Live" }
        val cleanTitle = title.trim().ifBlank { "SmartCalendar Live" }

        val notification: Notification = if (Build.VERSION.SDK_INT >= 36) {
            val progressStyle = Notification.ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(clampedProgress)
                .setProgressSegments(
                    listOf(
                        Notification.ProgressStyle.Segment(1000)
                            .setColor(accentArgb)
                    )
                )

            val builder = Notification.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notif_live)
                .setContentTitle(cleanTitle)
                .setContentText(body)
                .setStyle(progressStyle)
                .setOngoing(true)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(cleanChip)
                .setOnlyAlertOnce(true)
                .setWhen(whenMillis)
                .setShowWhen(true)
                .setUsesChronometer(useChronometer)
                .setChronometerCountDown(isCountdown)
                .setContentIntent(contentIntent)
                .setDeleteIntent(deleteIntent)

            actions.take(3).forEach { act ->
                val nAction = Notification.Action.Builder(
                    Icon.createWithResource(context, act.iconRes),
                    act.label,
                    act.pendingIntent
                ).build()
                builder.addAction(nAction)
            }
            builder.build()
        } else {
            val compatExtras = Bundle().apply {
                putBoolean("android.requestPromotedOngoing", true)
                putString("android.shortCriticalText", cleanChip)
            }
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notif_live)
                .setContentTitle(cleanTitle)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setProgress(1000, clampedProgress, false)
                .setWhen(whenMillis)
                .setShowWhen(true)
                .setUsesChronometer(useChronometer)
                .setChronometerCountDown(isCountdown)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(contentIntent)
                .setDeleteIntent(deleteIntent)
                .addExtras(compatExtras)

            actions.take(3).forEach { act ->
                builder.addAction(act.iconRes, act.label, act.pendingIntent)
            }
            builder.build()
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify
        }
    }

    fun pinEventToNowBar(context: Context, event: CalendarEvent, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val candidate = buildCandidateForEvent(event, nowMillis) ?: return false
        savePinnedCandidate(context, candidate)
        clearDismissedKey(context, candidate.key)
        postCandidate(context, candidate, nowMillis)
        return true
    }

    fun pinCurrentOrNextToNowBar(
        context: Context,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): LiveNowCandidate? {
        val candidate = computeAutoLiveCandidate(events, schedule, nowMillis)
            ?: events.filter { !it.completed }
                .sortedWith(compareBy<CalendarEvent> { it.startDate }.thenBy { it.startTime ?: "00:00" })
                .firstNotNullOfOrNull { buildCandidateForEvent(it, nowMillis) }
            ?: return null
        savePinnedCandidate(context, candidate)
        clearDismissedKey(context, candidate.key)
        postCandidate(context, candidate, nowMillis)
        OneUiQuickTileHelper.requestTilesRefresh(context)
        return candidate
    }

    fun showDemoNowBarNotification(context: Context): Boolean {
        if (!NotificationHelper.hasNotificationPermission(context)) return false
        val now = System.currentTimeMillis()
        val endMillis = now + 25L * 60L * 1000L
        val candidate = LiveNowCandidate(
            key = "demo_now_bar",
            title = "Live Now Bar attiva",
            body = "Esempio di aggiornamento in tempo reale nella Samsung Now Bar e barra di stato.",
            chipText = "Live",
            startMillis = now - 5L * 60L * 1000L,
            endMillis = endMillis,
            useChronometer = true,
            isCountdown = true,
            targetDateIso = AppDate.today().toIsoString(),
            eventId = null,
            accentArgb = UiPreferences.readWidgetThemeColors(context).primaryArgb
        )
        clearDismissedKey(context, candidate.key)
        savePinnedCandidate(context, candidate)
        postCandidate(context, candidate, now)
        OneUiQuickTileHelper.requestTilesRefresh(context)
        return true
    }

    fun syncAutoLiveIfEnabled(
        context: Context,
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!isLiveNowBarEnabled(context)) {
            cancelActivityLiveNotification(context)
            return
        }

        val pinned = loadPinnedCandidate(context)
        if (pinned != null) {
            if (nowMillis <= pinned.endMillis + 60_000L && !isDismissedKey(context, pinned.key)) {
                val stillActive = pinned.eventId == null || events.none { it.id == pinned.eventId && it.completed }
                if (stillActive) {
                    postCandidate(context, pinned, nowMillis)
                    return
                }
            }
            clearPinnedCandidate(context)
        }

        if (!isAutoLiveLessonsEnabled(context)) return

        val autoCandidate = computeAutoLiveCandidate(events, schedule, nowMillis)
        if (autoCandidate != null && !isDismissedKey(context, autoCandidate.key)) {
            postCandidate(context, autoCandidate, nowMillis)
        } else {
            cancelActivityLiveNotification(context)
        }
    }

    fun currentPinnedCandidate(context: Context): LiveNowCandidate? = loadPinnedCandidate(context)

    fun isActivityLiveActive(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        val hasNotif = nm?.activeNotifications?.any { it.id == LIVE_ACTIVITY_NOTIF_ID } == true
        return hasNotif || loadPinnedCandidate(context) != null
    }

    fun unpinLiveNowBar(context: Context, keyToDismiss: String? = null) {
        val pinned = loadPinnedCandidate(context)
        val dismissTarget = keyToDismiss ?: pinned?.key
        if (!dismissTarget.isNullOrBlank()) {
            markDismissedKey(context, dismissTarget)
        }
        clearPinnedCandidate(context)
        cancelActivityLiveNotification(context)
        OneUiQuickTileHelper.requestTilesRefresh(context)
    }

    fun cancelActivityLiveNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(LIVE_ACTIVITY_NOTIF_ID)
        OneUiQuickTileHelper.requestTilesRefresh(context)
    }

    private fun postCandidate(context: Context, candidate: LiveNowCandidate, nowMillis: Long) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!candidate.targetDateIso.isNullOrBlank()) {
                putExtra(NotificationHelper.EXTRA_TARGET_DATE, candidate.targetDateIso)
            }
        }
        val contentPi = PendingIntent.getActivity(
            context,
            88511,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val unpinIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_UNPIN_LIVE_NOW
            putExtra(ReminderReceiver.EXTRA_LIVE_KEY, candidate.key)
        }
        val unpinPi = PendingIntent.getBroadcast(
            context,
            88512,
            unpinIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DISMISS_LIVE_NOW
            putExtra(ReminderReceiver.EXTRA_LIVE_KEY, candidate.key)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            88513,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actions = buildList {
            if (!candidate.eventId.isNullOrBlank()) {
                val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ReminderReceiver.ACTION_COMPLETE_EVENT
                    putExtra(ReminderReceiver.EXTRA_NOTIF_ID, LIVE_ACTIVITY_NOTIF_ID)
                    putExtra(ReminderReceiver.EXTRA_EVENT_ID, candidate.eventId)
                }
                val completePi = PendingIntent.getBroadcast(
                    context,
                    88514,
                    completeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                add(
                    LiveBarActionSpec(
                        iconRes = R.drawable.ic_notif_complete,
                        label = context.getString(R.string.notif_action_complete_event),
                        pendingIntent = completePi
                    )
                )
            }
            add(
                LiveBarActionSpec(
                    iconRes = R.drawable.ic_notif_stop,
                    label = context.getString(R.string.notif_action_unpin_live),
                    pendingIntent = unpinPi
                )
            )
        }

        postPromotedLiveNotification(
            context = context,
            notificationId = LIVE_ACTIVITY_NOTIF_ID,
            channelId = NotificationHelper.CHANNEL_LIVE_NOW,
            title = candidate.title,
            body = candidate.body,
            shortChipText = candidate.chipText,
            progressOutOf1000 = candidate.progressOutOf1000(nowMillis),
            whenMillis = candidate.endMillis,
            useChronometer = candidate.useChronometer,
            isCountdown = candidate.isCountdown,
            accentArgb = candidate.accentArgb,
            contentIntent = contentPi,
            deleteIntent = dismissPi,
            actions = actions
        )
    }

    fun computeAutoLiveCandidate(
        events: List<CalendarEvent>,
        schedule: SchoolScheduleSettings,
        nowMillis: Long
    ): LiveNowCandidate? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = AppDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val dow = today.dayOfWeek()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        // 1. Check ongoing timed event today
        val ongoingTimed = events.firstOrNull { ev ->
            if (ev.completed || ev.allDay) return@firstOrNull false
            if (ev.startAppDate != today) return@firstOrNull false
            val st = ev.startAppTime ?: return@firstOrNull false
            val startMin = st.hour * 60 + st.minute
            val et = ev.endAppTime ?: st.plusMinutes(60)
            val endMin = (et.hour * 60 + et.minute).coerceAtLeast(startMin + 15)
            nowMinutes in (startMin - 20)..endMin
        }
        if (ongoingTimed != null) {
            return buildCandidateForEvent(ongoingTimed, nowMillis)
        }

        // 2. Check ongoing or imminent (within 15 min) weekly lesson
        if (!schedule.isSchoolSkippedOn(today)) {
            val todayLessons = schedule.parsedLessons()
                .filter { it.dayOfWeek == dow }
                .sortedBy { it.startTime }
            val activeLesson = todayLessons.firstOrNull { lesson ->
                val st = AppTime.parse(lesson.startTime) ?: return@firstOrNull false
                val et = AppTime.parse(lesson.endTime) ?: st.plusMinutes(55)
                val startMin = st.hour * 60 + st.minute
                val endMin = (et.hour * 60 + et.minute).coerceAtLeast(startMin + 10)
                nowMinutes in (startMin - 10)..endMin
            }
            if (activeLesson != null) {
                return buildCandidateForLesson(activeLesson, today, nowMillis)
            }
        }

        return null
    }

    fun buildCandidateForLesson(
        lesson: SchoolLesson,
        date: AppDate,
        nowMillis: Long
    ): LiveNowCandidate? {
        val st = AppTime.parse(lesson.startTime) ?: return null
        val et = AppTime.parse(lesson.endTime) ?: st.plusMinutes(55)
        val startMillis = date.toCalendar(st.hour, st.minute).timeInMillis
        val endMillis = date.toCalendar(et.hour, et.minute).timeInMillis.coerceAtLeast(startMillis + 60_000L)
        val isStartingSoon = nowMillis < startMillis
        val chip = lesson.subject.trim().take(6).uppercase()
        val body = buildString {
            append(if (isStartingSoon) "Inizia alle ${lesson.startTime}" else "In corso · fine ore ${lesson.endTime}")
            if (lesson.room.isNotBlank()) append(" · ${lesson.room}")
            if (lesson.materials.isNotBlank()) append(" · Zaino: ${lesson.materials}")
        }
        return LiveNowCandidate(
            key = "lesson_${date.toIsoString()}_${lesson.id}",
            title = lesson.subject,
            body = body,
            chipText = chip,
            startMillis = startMillis,
            endMillis = if (isStartingSoon) startMillis else endMillis,
            useChronometer = true,
            isCountdown = true,
            targetDateIso = date.toIsoString(),
            eventId = null,
            accentArgb = 0xFF38BDF8.toInt()
        )
    }

    fun buildCandidateForEvent(event: CalendarEvent, nowMillis: Long): LiveNowCandidate? {
        val startDate = event.startAppDate
        val st = event.startAppTime
        val et = event.endAppTime
        val startMillis: Long
        val endMillis: Long
        val useCountdown: Boolean
        if (!event.allDay && st != null) {
            startMillis = startDate.toCalendar(st.hour, st.minute).timeInMillis
            val resolvedEnd = et ?: st.plusMinutes(60)
            val candidateEnd = startDate.toCalendar(resolvedEnd.hour, resolvedEnd.minute).timeInMillis
            endMillis = if (nowMillis < startMillis) startMillis else candidateEnd.coerceAtLeast(startMillis + 60_000L)
            useCountdown = true
        } else {
            startMillis = nowMillis
            endMillis = event.endAppDate.toCalendar(23, 59).timeInMillis.coerceAtLeast(nowMillis + 60_000L)
            useCountdown = false
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = AppDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val daysLeft = AppDate.daysBetween(today, startDate)
        val chip = when {
            event.categoryEnum == EventCategory.EXAM && daysLeft > 0 -> "-${daysLeft}g"
            !event.allDay && st != null -> st.formatHHmm()
            daysLeft == 0 -> "Oggi"
            daysLeft == 1 -> "Domani"
            else -> "-${daysLeft}g"
        }
        val subtitle = buildString {
            append(event.categoryEnum.labelItalian)
            if (!event.subject.isNullOrBlank()) append(" · ${event.subject}")
            if (!event.allDay && st != null) {
                append(" · ${st.formatHHmm()}")
                if (et != null) append("–${et.formatHHmm()}")
            } else {
                append(" · ${startDate.formatItalianShort()}")
            }
        }
        val accent = when (event.categoryEnum) {
            EventCategory.EXAM -> 0xFFFFAA00.toInt()
            EventCategory.HOMEWORK -> 0xFF00E5B4.toInt()
            EventCategory.BIRTHDAY -> 0xFFF472B6.toInt()
            EventCategory.GENERAL -> 0xFF38BDF8.toInt()
        }
        return LiveNowCandidate(
            key = "event_${event.id}",
            title = event.title,
            body = subtitle,
            chipText = chip,
            startMillis = startMillis,
            endMillis = endMillis,
            useChronometer = useCountdown,
            isCountdown = useCountdown,
            targetDateIso = event.startDate,
            eventId = event.id.takeIf { it.isNotBlank() },
            accentArgb = accent
        )
    }

    private fun savePinnedCandidate(context: Context, c: LiveNowCandidate) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PINNED_JSON, c.key)
            .putString(KEY_PINNED_TITLE, c.title)
            .putString(KEY_PINNED_BODY, c.body)
            .putString(KEY_PINNED_CHIP, c.chipText)
            .putLong(KEY_PINNED_START, c.startMillis)
            .putLong(KEY_PINNED_END, c.endMillis)
            .putString(KEY_PINNED_DATE, c.targetDateIso)
            .putString(KEY_PINNED_EVENT_ID, c.eventId)
            .apply()
    }

    private fun loadPinnedCandidate(context: Context): LiveNowCandidate? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = prefs.getString(KEY_PINNED_JSON, null) ?: return null
        val title = prefs.getString(KEY_PINNED_TITLE, null) ?: return null
        val body = prefs.getString(KEY_PINNED_BODY, "").orEmpty()
        val chip = prefs.getString(KEY_PINNED_CHIP, "Live").orEmpty()
        val start = prefs.getLong(KEY_PINNED_START, 0L)
        val end = prefs.getLong(KEY_PINNED_END, 0L)
        if (end <= 0L) return null
        return LiveNowCandidate(
            key = key,
            title = title,
            body = body,
            chipText = chip,
            startMillis = start,
            endMillis = end,
            useChronometer = true,
            isCountdown = true,
            targetDateIso = prefs.getString(KEY_PINNED_DATE, null),
            eventId = prefs.getString(KEY_PINNED_EVENT_ID, null)
        )
    }

    private fun clearPinnedCandidate(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PINNED_JSON)
            .remove(KEY_PINNED_TITLE)
            .remove(KEY_PINNED_BODY)
            .remove(KEY_PINNED_CHIP)
            .remove(KEY_PINNED_START)
            .remove(KEY_PINNED_END)
            .remove(KEY_PINNED_DATE)
            .remove(KEY_PINNED_EVENT_ID)
            .apply()
    }

    private fun markDismissedKey(context: Context, key: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_DISMISSED_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add(key)
        while (existing.size > 30) {
            existing.remove(existing.first())
        }
        prefs.edit().putStringSet(KEY_DISMISSED_KEYS, existing).apply()
    }

    private fun clearDismissedKey(context: Context, key: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_DISMISSED_KEYS, emptySet()) ?: return
        if (key in existing) {
            prefs.edit().putStringSet(KEY_DISMISSED_KEYS, existing - key).apply()
        }
    }

    private fun isDismissedKey(context: Context, key: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_DISMISSED_KEYS, emptySet())?.contains(key) == true
    }
}
