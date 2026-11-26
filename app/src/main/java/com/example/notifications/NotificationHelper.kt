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

    const val EXTRA_OPEN_CHECKIN = "extra_open_checkin"
    const val EXTRA_TARGET_DATE = "extra_target_date"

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
        targetDate: String? = null
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHECKIN, openCheckIn)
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

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify
        }
    }
}
