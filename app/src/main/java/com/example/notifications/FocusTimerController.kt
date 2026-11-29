package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.StudyFocusSession
import com.example.data.StudyToolsStore
import com.example.data.local.LocalCalendarRepository
import com.example.model.AppDate
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class FocusPresetOption(
    val label: String,
    val focusMinutes: Int,
    val breakMinutes: Int
) {
    QUICK_SPRINT("15/5 Veloce", 15, 5),
    CLASSIC_POMODORO("25/5 Pomodoro", 25, 5),
    DEEP_STUDY("50/10 Deep", 50, 10);

    companion object {
        fun fromRaw(raw: String?): FocusPresetOption =
            entries.firstOrNull { it.name == raw } ?: CLASSIC_POMODORO
    }
}

data class FocusTimerState(
    val preset: FocusPresetOption = FocusPresetOption.CLASSIC_POMODORO,
    val subject: String = "Studio Generale",
    val linkedEventId: String? = null,
    val linkedEventTitle: String? = null,
    val isBreakPhase: Boolean = false,
    val isRunning: Boolean = false,
    val endTimeMillis: Long = 0L,
    val pausedRemainingSeconds: Int = FocusPresetOption.CLASSIC_POMODORO.focusMinutes * 60
) {
    val phaseTotalSeconds: Int
        get() = (if (isBreakPhase) preset.breakMinutes else preset.focusMinutes) * 60

    fun remainingSecondsAt(nowMillis: Long): Int {
        return if (isRunning && endTimeMillis > 0L) {
            ((endTimeMillis - nowMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
        } else {
            pausedRemainingSeconds.coerceIn(0, phaseTotalSeconds)
        }
    }
}

object FocusTimerController {

    private const val PREFS_NAME = "smartcalendar_focus_live_state"
    private const val KEY_PRESET = "preset"
    private const val KEY_SUBJECT = "subject"
    private const val KEY_EVENT_ID = "event_id"
    private const val KEY_EVENT_TITLE = "event_title"
    private const val KEY_IS_BREAK = "is_break"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_END_TIME = "end_time"
    private const val KEY_PAUSED_SEC = "paused_sec"

    private const val ALARM_REQUEST_CODE = 88590

    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()
    private var loaded = false

    fun ensureLoaded(context: Context): FocusTimerState {
        if (!loaded) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val preset = FocusPresetOption.fromRaw(prefs.getString(KEY_PRESET, null))
            val isBreak = prefs.getBoolean(KEY_IS_BREAK, false)
            val defaultSec = (if (isBreak) preset.breakMinutes else preset.focusMinutes) * 60
            _state.value = FocusTimerState(
                preset = preset,
                subject = prefs.getString(KEY_SUBJECT, "Studio Generale").orEmpty().ifBlank { "Studio Generale" },
                linkedEventId = prefs.getString(KEY_EVENT_ID, null),
                linkedEventTitle = prefs.getString(KEY_EVENT_TITLE, null),
                isBreakPhase = isBreak,
                isRunning = prefs.getBoolean(KEY_IS_RUNNING, false),
                endTimeMillis = prefs.getLong(KEY_END_TIME, 0L),
                pausedRemainingSeconds = prefs.getInt(KEY_PAUSED_SEC, defaultSec).coerceIn(0, defaultSec)
            )
            loaded = true
        }
        return _state.value
    }

    fun bindSubjectAndEvent(context: Context, subject: String, eventId: String?, eventTitle: String?) {
        val current = ensureLoaded(context)
        if (!current.isRunning && current.pausedRemainingSeconds == current.phaseTotalSeconds) {
            val updated = current.copy(
                subject = subject.ifBlank { current.subject },
                linkedEventId = eventId ?: current.linkedEventId,
                linkedEventTitle = eventTitle ?: current.linkedEventTitle
            )
            saveAndPublish(context, updated)
        }
    }

    fun selectPreset(context: Context, preset: FocusPresetOption) {
        val current = ensureLoaded(context)
        cancelFinishAlarm(context)
        cancelLiveNotification(context)
        val updated = current.copy(
            preset = preset,
            isBreakPhase = false,
            isRunning = false,
            endTimeMillis = 0L,
            pausedRemainingSeconds = preset.focusMinutes * 60
        )
        saveAndPublish(context, updated)
    }

    fun selectSubject(context: Context, subject: String) {
        val current = ensureLoaded(context)
        val clean = subject.trim().ifBlank { "Studio Generale" }
        val updated = current.copy(subject = clean)
        saveAndPublish(context, updated)
        if (updated.isRunning) {
            postLiveNotification(context, updated, System.currentTimeMillis())
        }
    }

    fun togglePhase(context: Context) {
        val current = ensureLoaded(context)
        cancelFinishAlarm(context)
        cancelLiveNotification(context)
        val nextBreak = !current.isBreakPhase
        val nextSec = (if (nextBreak) current.preset.breakMinutes else current.preset.focusMinutes) * 60
        val updated = current.copy(
            isBreakPhase = nextBreak,
            isRunning = false,
            endTimeMillis = 0L,
            pausedRemainingSeconds = nextSec
        )
        saveAndPublish(context, updated)
    }

    fun startOrResume(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val current = ensureLoaded(context)
        if (current.isRunning) return
        val rem = current.pausedRemainingSeconds.coerceAtLeast(1)
        val endMillis = nowMillis + rem * 1000L
        val updated = current.copy(
            isRunning = true,
            endTimeMillis = endMillis,
            pausedRemainingSeconds = rem
        )
        saveAndPublish(context, updated)
        scheduleFinishAlarm(context, endMillis)
        postLiveNotification(context, updated, nowMillis)
    }

    fun pause(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val current = ensureLoaded(context)
        if (!current.isRunning) return
        val rem = current.remainingSecondsAt(nowMillis).coerceAtLeast(1)
        cancelFinishAlarm(context)
        val updated = current.copy(
            isRunning = false,
            endTimeMillis = 0L,
            pausedRemainingSeconds = rem
        )
        saveAndPublish(context, updated)
        postLiveNotification(context, updated, nowMillis)
    }

    fun stopAndReset(context: Context) {
        val current = ensureLoaded(context)
        cancelFinishAlarm(context)
        cancelLiveNotification(context)
        val updated = current.copy(
            isRunning = false,
            endTimeMillis = 0L,
            pausedRemainingSeconds = current.phaseTotalSeconds
        )
        saveAndPublish(context, updated)
    }

    fun handleFinishIfElapsed(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        onRecordedSession: ((subject: String, minutes: Int) -> Unit)? = null
    ): Boolean {
        val current = ensureLoaded(context)
        if (!current.isRunning || current.endTimeMillis <= 0L) return false
        if (nowMillis + 400L < current.endTimeMillis) return false

        cancelFinishAlarm(context)
        cancelLiveNotification(context)

        val finishedFocus = !current.isBreakPhase
        if (finishedFocus) {
            recordSessionToStore(context, current)
            onRecordedSession?.invoke(current.subject, current.preset.focusMinutes)
            NotificationHelper.showFocusCompletedNotification(
                context = context,
                subject = current.subject,
                minutes = current.preset.focusMinutes,
                isBreakFinished = false
            )
            val nextBreakSec = current.preset.breakMinutes * 60
            saveAndPublish(
                context,
                current.copy(
                    isBreakPhase = true,
                    isRunning = false,
                    endTimeMillis = 0L,
                    pausedRemainingSeconds = nextBreakSec
                )
            )
        } else {
            NotificationHelper.showFocusCompletedNotification(
                context = context,
                subject = current.subject,
                minutes = current.preset.breakMinutes,
                isBreakFinished = true
            )
            val nextFocusSec = current.preset.focusMinutes * 60
            saveAndPublish(
                context,
                current.copy(
                    isBreakPhase = false,
                    isRunning = false,
                    endTimeMillis = 0L,
                    pausedRemainingSeconds = nextFocusSec
                )
            )
        }
        return true
    }

    fun refreshLiveNotificationIfActive(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val current = ensureLoaded(context)
        if (current.isRunning) {
            if (!handleFinishIfElapsed(context, nowMillis)) {
                postLiveNotification(context, current, nowMillis)
            }
        }
    }

    private fun recordSessionToStore(context: Context, st: FocusTimerState) {
        val uiPrefs = context.applicationContext.getSharedPreferences("smartcalendar_ui_prefs", Context.MODE_PRIVATE)
        val isGuest = uiPrefs.getBoolean("guest_mode_enabled", false)
        val uid = if (isGuest) {
            LocalCalendarRepository.LOCAL_GUEST_USER_ID
        } else {
            runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                ?: LocalCalendarRepository.LOCAL_GUEST_USER_ID
        }
        val store = StudyToolsStore(context.applicationContext)
        store.addFocusSession(
            userId = uid,
            session = StudyFocusSession(
                id = "focus_${UUID.randomUUID().toString().take(10)}",
                subject = st.subject,
                eventId = st.linkedEventId,
                eventTitle = st.linkedEventTitle,
                durationMinutes = st.preset.focusMinutes,
                dateIso = AppDate.today().toIsoString(),
                completedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun postLiveNotification(
        context: Context,
        st: FocusTimerState,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!LiveNowBarManager.isLiveNowBarEnabled(context)) return

        val remSec = st.remainingSecondsAt(nowMillis)
        val totalSec = st.phaseTotalSeconds.coerceAtLeast(1)
        val progress = (((totalSec - remSec).toFloat() / totalSec.toFloat()) * 1000f)
            .toInt()
            .coerceIn(0, 1000)

        val mins = remSec / 60
        val secs = remSec % 60
        val remFormatted = String.format("%02d:%02d", mins, secs)
        val chipText = if (st.isRunning) {
            if (mins >= 1) "${mins}m" else "${secs}s"
        } else {
            "Pausa"
        }

        val title = if (st.isBreakPhase) {
            "Pausa · ${st.subject}"
        } else {
            "Focus · ${st.subject}"
        }
        val body = if (st.isRunning) {
            if (st.isBreakPhase) {
                "Pausa in corso (${st.preset.label}) · riprendi quando sei pronto"
            } else {
                "Sessione di studio attiva (${st.preset.focusMinutes} min) · resta concentrato!"
            }
        } else {
            "In pausa a $remFormatted · tocca Riprendi per continuare"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            88501,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FOCUS_PAUSE_RESUME
        }
        val pauseResumePi = PendingIntent.getBroadcast(
            context,
            88502,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FOCUS_STOP
        }
        val stopPi = PendingIntent.getBroadcast(
            context,
            88503,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val accent = if (st.isBreakPhase) Color.parseColor("#00E5B4") else Color.parseColor("#38BDF8")

        LiveNowBarManager.postPromotedLiveNotification(
            context = context,
            notificationId = LiveNowBarManager.LIVE_FOCUS_NOTIF_ID,
            channelId = NotificationHelper.CHANNEL_LIVE_NOW,
            title = title,
            body = body,
            shortChipText = chipText,
            progressOutOf1000 = progress,
            whenMillis = if (st.isRunning) st.endTimeMillis else nowMillis,
            useChronometer = st.isRunning,
            isCountdown = st.isRunning,
            accentArgb = accent,
            contentIntent = openPi,
            deleteIntent = stopPi,
            actions = listOf(
                LiveBarActionSpec(
                    iconRes = if (st.isRunning) R.drawable.ic_notif_pause else R.drawable.ic_notif_play,
                    label = context.getString(
                        if (st.isRunning) R.string.notif_action_pause else R.string.notif_action_resume
                    ),
                    pendingIntent = pauseResumePi
                ),
                LiveBarActionSpec(
                    iconRes = R.drawable.ic_notif_stop,
                    label = context.getString(R.string.notif_action_stop),
                    pendingIntent = stopPi
                )
            )
        )
    }

    fun cancelLiveNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(LiveNowBarManager.LIVE_FOCUS_NOTIF_ID)
    }

    private fun scheduleFinishAlarm(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FOCUS_FINISHED_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    private fun cancelFinishAlarm(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FOCUS_FINISHED_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    private fun saveAndPublish(context: Context, st: FocusTimerState) {
        _state.value = st
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESET, st.preset.name)
            .putString(KEY_SUBJECT, st.subject)
            .putString(KEY_EVENT_ID, st.linkedEventId)
            .putString(KEY_EVENT_TITLE, st.linkedEventTitle)
            .putBoolean(KEY_IS_BREAK, st.isBreakPhase)
            .putBoolean(KEY_IS_RUNNING, st.isRunning)
            .putLong(KEY_END_TIME, st.endTimeMillis)
            .putInt(KEY_PAUSED_SEC, st.pausedRemainingSeconds)
            .apply()
        OneUiQuickTileHelper.requestTilesRefresh(context)
    }
}
