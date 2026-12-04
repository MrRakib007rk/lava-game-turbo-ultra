package com.rk.lavadashboard

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.rk.lavadashboard.billing.EntitlementManager
import com.rk.lavadashboard.ui.ProUnlockActivity
import com.rk.lavadashboard.ui.SetupWizardActivity

class GameTurboTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            if (OverlayService.isRunning) {
                stopService(Intent(this, OverlayService::class.java))
            }
            applyTileState(active = false, needsPermission = true)
            launchActivityFromTile(Intent(this, SetupWizardActivity::class.java))
            return
        }

        if (OverlayService.isRunning) {
            stopService(Intent(this, OverlayService::class.java))
            applyTileState(active = false, needsPermission = false)
            return
        }

        if (!EntitlementManager.isProOrTrialActive(this)) {
            Toast.makeText(this, "30-day Pro trial expired -- unlock Pro to use HUD", Toast.LENGTH_SHORT).show()
            applyTileState(active = false, needsPermission = false)
            launchActivityFromTile(Intent(this, ProUnlockActivity::class.java))
            return
        }

        val serviceIntent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_START
        }
        try {
            startForegroundService(serviceIntent)
            applyTileState(active = true, needsPermission = false)
        } catch (_: Throwable) {
            applyTileState(active = false, needsPermission = false)
        }
    }

    private fun syncTile() {
        applyTileState(
            active = OverlayService.isRunning,
            needsPermission = !Settings.canDrawOverlays(this)
        )
    }

    private fun applyTileState(active: Boolean, needsPermission: Boolean) {
        val tile = qsTile ?: return
        tile.label = TILE_LABEL
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_game_turbo)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                active -> "HUD Active"
                needsPermission -> "Needs permission"
                else -> "Tap to launch"
            }
        }
        tile.updateTile()
    }

    private fun launchActivityFromTile(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val requestCode = intent.component?.className?.hashCode() ?: 0
            val pendingIntent = PendingIntent.getActivity(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapseLegacy(intent)
        }
    }

    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseLegacy(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    companion object {
        const val TILE_LABEL = "Game Turbo"

        @JvmStatic
        fun requestTileSync(context: Context?) {
            if (context == null) return
            try {
                val appContext = context.applicationContext ?: context
                TileService.requestListeningState(
                    appContext,
                    ComponentName(appContext, GameTurboTileService::class.java)
                )
            } catch (_: Throwable) {
            }
        }
    }
}
