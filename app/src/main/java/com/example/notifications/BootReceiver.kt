package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appCtx = context.applicationContext
            val scheduler = SchoolReminderScheduler(appCtx)
            scheduler.rescheduleFromCache()
            scheduler.repostUnfinishedNotifications()
            FocusTimerController.refreshLiveNotificationIfActive(appCtx)
            com.example.widget.ExamCountdownWidgetProvider.requestUpdate(appCtx)
        }
    }
}
