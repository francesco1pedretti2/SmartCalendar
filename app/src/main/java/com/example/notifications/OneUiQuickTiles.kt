package com.example.notifications

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.widget.ExamCountdownWidgetProvider

object OneUiQuickTileHelper {

    fun requestTilesRefresh(context: Context) {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        val appCtx = context.applicationContext
        runCatching {
            TileService.requestListeningState(
                appCtx,
                ComponentName(appCtx, FocusQuickTileService::class.java)
            )
            TileService.requestListeningState(
                appCtx,
                ComponentName(appCtx, NowBarQuickTileService::class.java)
            )
        }
    }

    fun requestAddFocusTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(
            context = context,
            serviceClass = FocusQuickTileService::class.java,
            label = "Focus Studio",
            iconRes = R.drawable.ic_notif_play,
            onResult = onResult
        )
    }

    fun requestAddNowBarTile(context: Context, onResult: (String) -> Unit) {
        requestAddTile(
            context = context,
            serviceClass = NowBarQuickTileService::class.java,
            label = "Now Bar Live",
            iconRes = R.drawable.ic_notif_live,
            onResult = onResult
        )
    }

    private fun requestAddTile(
        context: Context,
        serviceClass: Class<out TileService>,
        label: String,
        iconRes: Int,
        onResult: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult("Trascina \"$label\" dalla tendina Pannello Rapido modificando i pulsanti.")
            return
        }
        val statusBar = context.getSystemService(StatusBarManager::class.java)
        if (statusBar == null) {
            onResult("Modifica i pulsanti nel Pannello Rapido Samsung per aggiungere \"$label\".")
            return
        }
        val component = ComponentName(context, serviceClass)
        val icon = Icon.createWithResource(context, iconRes)
        runCatching {
            statusBar.requestAddTileService(
                component,
                label,
                icon,
                ContextCompat.getMainExecutor(context)
            ) { resultCode ->
                val msg = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        "Pulsante \"$label\" aggiunto al Pannello Rapido Samsung!"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        "Pulsante \"$label\" è già presente nel Pannello Rapido."
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED ->
                        "Aggiunta di \"$label\" annullata."
                    else ->
                        "Puoi aggiungere \"$label\" modificando il Pannello Rapido."
                }
                onResult(msg)
            }
        }.onFailure {
            onResult("Apri la tendina Samsung -> Modifica pulsanti -> aggiungi \"$label\".")
        }
    }
}

class FocusQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        NotificationHelper.ensureChannels(this)
        val current = FocusTimerController.ensureLoaded(this)
        if (current.isRunning) {
            FocusTimerController.pause(this)
        } else {
            FocusTimerController.startOrResume(this)
        }
        refreshTileState()
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val st = FocusTimerController.ensureLoaded(this)
        val remSec = st.remainingSecondsAt(System.currentTimeMillis())
        val remMins = (remSec + 59) / 60
        tile.state = if (st.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (st.isRunning) {
            "Focus ${remMins}m"
        } else if (st.pausedRemainingSeconds < st.phaseTotalSeconds) {
            "Focus in pausa"
        } else {
            "Focus Studio"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (st.isRunning) st.subject else "${st.preset.focusMinutes}m · ${st.subject}"
        }
        tile.icon = Icon.createWithResource(
            this,
            if (st.isRunning) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
        )
        runCatching { tile.updateTile() }
    }
}

class NowBarQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        NotificationHelper.ensureChannels(this)
        val isActive = LiveNowBarManager.isActivityLiveActive(this)
        if (isActive) {
            LiveNowBarManager.unpinLiveNowBar(this)
        } else {
            val pinned = ExamCountdownWidgetProvider.loadCachedEventsAndPinNowBar(this)
            if (pinned == null) {
                val launch = Intent(this, MainActivity::class.java).apply {
                    action = ACTION_SHORTCUT_PIN_NOW_BAR
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = android.app.PendingIntent.getActivity(
                        this,
                        88591,
                        launch,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                    runCatching { startActivityAndCollapse(pi) }
                } else {
                    @Suppress("DEPRECATION")
                    runCatching { startActivityAndCollapse(launch) }
                }
                return
            }
        }
        refreshTileState()
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val active = LiveNowBarManager.isActivityLiveActive(this)
        val pinned = LiveNowBarManager.currentPinnedCandidate(this)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "Now Bar Live" else "Fissa Now Bar"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) {
                pinned?.title ?: "Attiva su schermata blocco"
            } else {
                "Lezione / verifica"
            }
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_notif_live)
        runCatching { tile.updateTile() }
    }

    companion object {
        const val ACTION_SHORTCUT_PIN_NOW_BAR = "com.example.action.SHORTCUT_PIN_NOW_BAR"
    }
}
