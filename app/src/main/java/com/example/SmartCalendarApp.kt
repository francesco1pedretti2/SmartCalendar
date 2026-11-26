package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import com.example.data.UiPreferences
import com.example.data.local.LocalCalendarDatabase
import com.example.notifications.NotificationHelper
import com.example.ui.components.prewarmLiquidAuroraShader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmartCalendarApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return

        val appCtx = applicationContext
        appScope.launch {
            val isGuest = UiPreferences.preload(appCtx)
            appCtx.getSharedPreferences("smartcalendar_widget_cache", Context.MODE_PRIVATE)
            appCtx.getSharedPreferences("scuolaglass_reminders", Context.MODE_PRIVATE)

            runCatching { ResourcesCompat.getFont(appCtx, R.font.space_grotesk) }
            runCatching { ResourcesCompat.getFont(appCtx, R.font.plus_jakarta_sans) }
            runCatching { NotificationHelper.ensureChannels(appCtx) }
            runCatching { prewarmLiquidAuroraShader() }

            if (isGuest || appCtx.getDatabasePath("smartcalendar_local.db").exists()) {
                runCatching {
                    LocalCalendarDatabase.getInstance(appCtx).openHelper.writableDatabase
                }
            }
        }
    }
}
