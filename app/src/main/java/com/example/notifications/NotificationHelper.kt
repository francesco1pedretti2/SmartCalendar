package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_CHECKIN = "school_checkin"
    const val CHANNEL_HOMEWORK = "homework_alerts"
    const val CHANNEL_EXAM = "exam_alerts"
    const val CHANNEL_EVENTS = "general_events"
    const val CHANNEL_DIGEST = "evening_digest"
    const val CHANNEL_FOCUS = "study_focus"
    const val CHANNEL_LIVE_NOW = "live_now_bar"

    const val EXTRA_OPEN_CHECKIN = "extra_open_checkin"
    const val EXTRA_TARGET_DATE = "extra_target_date"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val TEST_EVENT_ID = "__test_demo_event__"

    internal fun snoozeActionRequestCode(notificationId: Int): Int =
        1_000_000 + (kotlin.math.abs(notificationId) % 500_000)

    internal fun completeActionRequestCode(notificationId: Int): Int =
        1_500_000 + (kotlin.math.abs(notificationId) % 500_000)

    internal fun dismissActionRequestCode(notificationId: Int): Int =
        2_500_000 + (kotlin.math.abs(notificationId) % 500_000)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_CHECKIN,
                    "Check-in Post-Scuola",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Chiede ogni giorno dopo scuola se hai nuovi compiti, verifiche o eventi."
                },
                NotificationChannel(
                    CHANNEL_HOMEWORK,
                    "Promemoria Compiti",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avvisi per i compiti almeno il giorno prima."
                },
                NotificationChannel(
                    CHANNEL_EXAM,
                    "Avvisi Verifiche",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avvisi una settimana prima, 3 giorni prima e il giorno prima di ogni verifica."
                },
                NotificationChannel(
                    CHANNEL_EVENTS,
                    "Eventi e Compleanni",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Promemoria per compleanni ed eventi personali."
                },
                NotificationChannel(
                    CHANNEL_DIGEST,
                    "Riepilogo Serale e Zaino",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Riassunto serale con materie di domani, zaino, compiti e verifiche in arrivo."
                },
                NotificationChannel(
                    CHANNEL_FOCUS,
                    "Timer Focus e Pomodoro",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avvisa al termine di ogni sessione di studio Focus o pausa."
                },
                NotificationChannel(
                    CHANNEL_LIVE_NOW,
                    "Now Bar Live (Lezioni e Timer)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Mostra timer Focus, lezioni in corso e verifiche live nella Now Bar e barra di stato."
                    setSound(null, null)
                    enableVibration(false)
                }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        body: String,
        openCheckIn: Boolean = false,
        targetDate: String? = null,
        eventId: String? = null,
        silent: Boolean = false,
        persistAsActive: Boolean = true
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHECKIN, openCheckIn)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            if (!targetDate.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_DATE, targetDate)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_15_MIN
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, notificationId)
            putExtra(ReminderReceiver.EXTRA_CHANNEL_ID, channelId)
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_BODY, body)
            putExtra(ReminderReceiver.EXTRA_OPEN_CHECKIN, openCheckIn)
            if (!targetDate.isNullOrBlank()) {
                putExtra(ReminderReceiver.EXTRA_TARGET_DATE, targetDate)
            }
            if (!eventId.isNullOrBlank()) {
                putExtra(ReminderReceiver.EXTRA_EVENT_ID, eventId)
            }
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            snoozeActionRequestCode(notificationId),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DISMISS_NOTIFICATION
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, notificationId)
            if (!eventId.isNullOrBlank()) {
                putExtra(ReminderReceiver.EXTRA_EVENT_ID, eventId)
            }
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            dismissActionRequestCode(notificationId),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val quietInClass = !silent &&
            channelId != CHANNEL_LIVE_NOW &&
            channelId != CHANNEL_FOCUS &&
            com.example.data.UiPreferences.shouldSilenceAlertInClassNow(context)
        val effectiveSilent = silent || quietInClass

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (effectiveSilent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSilent(effectiveSilent)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(
                R.drawable.ic_notif_snooze,
                context.getString(R.string.notif_action_snooze_15m),
                snoozePendingIntent
            )

        if (!eventId.isNullOrBlank()) {
            val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_COMPLETE_EVENT
                putExtra(ReminderReceiver.EXTRA_NOTIF_ID, notificationId)
                putExtra(ReminderReceiver.EXTRA_EVENT_ID, eventId)
            }
            val completePendingIntent = PendingIntent.getBroadcast(
                context,
                completeActionRequestCode(notificationId),
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                R.drawable.ic_notif_complete,
                context.getString(R.string.notif_action_complete_event),
                completePendingIntent
            )
        }

        val notification = builder.build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            if (persistAsActive) {
                SchoolReminderScheduler(context.applicationContext).recordActiveNotification(
                    notificationId = notificationId,
                    channelId = channelId,
                    title = title,
                    body = body,
                    openCheckIn = openCheckIn,
                    targetDate = targetDate,
                    eventId = eventId
                )
            }
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify
        }
    }

    fun showFocusCompletedNotification(
        context: Context,
        subject: String,
        minutes: Int,
        isBreakFinished: Boolean = false
    ) {
        val title = if (isBreakFinished) {
            "Pausa terminata · Pronti a ripartire"
        } else {
            "Sessione Focus completata! (+${minutes} min)"
        }
        val body = if (isBreakFinished) {
            "La pausa è finita. Avvia la prossima sessione per $subject su SmartCalendar."
        } else {
            "Ottimo lavoro su $subject! Sessione da $minutes minuti registrata nelle statistiche."
        }
        showNotification(
            context = context,
            notificationId = 88400 + if (isBreakFinished) 1 else 0,
            channelId = CHANNEL_FOCUS,
            title = title,
            body = body,
            openCheckIn = false
        )
    }
}
