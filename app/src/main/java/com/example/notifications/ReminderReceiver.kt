package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1001)
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: NotificationHelper.CHANNEL_EVENTS
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Promemoria ScuolaGlass"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        val openCheckIn = intent.getBooleanExtra(EXTRA_OPEN_CHECKIN, false)
        val targetDate = intent.getStringExtra(EXTRA_TARGET_DATE)

        NotificationHelper.showNotification(
            context = context,
            notificationId = notifId,
            channelId = channelId,
            title = title,
            body = body,
            openCheckIn = openCheckIn,
            targetDate = targetDate
        )
    }

    companion object {
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_CHANNEL_ID = "channel_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_OPEN_CHECKIN = "open_checkin"
        const val EXTRA_TARGET_DATE = "target_date"
    }
}
