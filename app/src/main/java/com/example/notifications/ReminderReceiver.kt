package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.widget.SmartCalendarWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: NotificationHelper.CHANNEL_EVENTS
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Promemoria SmartCalendar"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        val openCheckIn = intent.getBooleanExtra(EXTRA_OPEN_CHECKIN, false)
        val targetDate = intent.getStringExtra(EXTRA_TARGET_DATE)
        val eventId = intent.getStringExtra(EXTRA_EVENT_ID)?.takeIf { it.isNotBlank() }

        when (intent.action) {
            ACTION_DISMISS_NOTIFICATION -> {
                SchoolReminderScheduler(appContext).removeActiveNotification(notifId)
            }

            ACTION_SNOOZE_15_MIN -> {
                NotificationManagerCompat.from(appContext).cancel(notifId)
                val scheduler = SchoolReminderScheduler(appContext)
                scheduler.removeActiveNotification(notifId)
                scheduler.scheduleSnooze15Min(
                    notificationId = notifId,
                    channelId = channelId,
                    title = title,
                    body = body,
                    openCheckIn = openCheckIn,
                    targetDate = targetDate,
                    eventId = eventId
                )
            }

            ACTION_COMPLETE_EVENT -> {
                NotificationManagerCompat.from(appContext).cancel(notifId)
                val scheduler = SchoolReminderScheduler(appContext)
                scheduler.removeActiveNotification(notifId, eventId)
                scheduler.cancelSnooze(notifId, eventId)
                if (notifId == LiveNowBarManager.LIVE_ACTIVITY_NOTIF_ID) {
                    LiveNowBarManager.unpinLiveNowBar(appContext, eventId?.let { "event_$it" })
                }
                if (!eventId.isNullOrBlank() && eventId != NotificationHelper.TEST_EVENT_ID) {
                    scheduler.cancelAlarmsForEvent(eventId)
                    val pendingResult = goAsync()
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        try {
                            SmartCalendarWidgetProvider.markEventCompletedFromWidget(appContext, eventId)
                        } finally {
                            pendingResult?.finish()
                        }
                    }
                }
            }

            ACTION_FOCUS_PAUSE_RESUME -> {
                val st = FocusTimerController.ensureLoaded(appContext)
                if (st.isRunning) {
                    FocusTimerController.pause(appContext)
                } else {
                    FocusTimerController.startOrResume(appContext)
                }
            }

            ACTION_FOCUS_STOP -> {
                FocusTimerController.stopAndReset(appContext)
            }

            ACTION_FOCUS_FINISHED_ALARM -> {
                FocusTimerController.handleFinishIfElapsed(appContext)
            }

            ACTION_UNPIN_LIVE_NOW,
            ACTION_DISMISS_LIVE_NOW -> {
                val liveKey = intent.getStringExtra(EXTRA_LIVE_KEY)
                LiveNowBarManager.unpinLiveNowBar(appContext, liveKey)
            }

            else -> {
                if (intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)) {
                    SchoolReminderScheduler(appContext).consumeSnoozeEntry(notifId)
                }
                NotificationHelper.showNotification(
                    context = appContext,
                    notificationId = notifId,
                    channelId = channelId,
                    title = title,
                    body = body,
                    openCheckIn = openCheckIn,
                    targetDate = targetDate,
                    eventId = eventId
                )
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE_15_MIN = "com.example.notifications.ACTION_SNOOZE_15_MIN"
        const val ACTION_COMPLETE_EVENT = "com.example.notifications.ACTION_COMPLETE_EVENT"
        const val ACTION_DISMISS_NOTIFICATION = "com.example.notifications.ACTION_DISMISS_NOTIFICATION"
        const val ACTION_FOCUS_PAUSE_RESUME = "com.example.notifications.ACTION_FOCUS_PAUSE_RESUME"
        const val ACTION_FOCUS_STOP = "com.example.notifications.ACTION_FOCUS_STOP"
        const val ACTION_FOCUS_FINISHED_ALARM = "com.example.notifications.ACTION_FOCUS_FINISHED_ALARM"
        const val ACTION_UNPIN_LIVE_NOW = "com.example.notifications.ACTION_UNPIN_LIVE_NOW"
        const val ACTION_DISMISS_LIVE_NOW = "com.example.notifications.ACTION_DISMISS_LIVE_NOW"

        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_CHANNEL_ID = "channel_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_OPEN_CHECKIN = "open_checkin"
        const val EXTRA_TARGET_DATE = "target_date"
        const val EXTRA_EVENT_ID = "event_id"
        const val EXTRA_IS_SNOOZE = "is_snooze"
        const val EXTRA_LIVE_KEY = "live_key"
    }
}
