package com.ademesma.powershade.services

import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.ademesma.powershade.R
import com.ademesma.powershade.core.util.Prefs
import com.ademesma.powershade.core.util.ServiceBridge
import com.ademesma.powershade.panel.ShadeWindowManager

/**
 * A tile in the *system* quick settings panel that toggles Power Shade's master
 * switch, so the user can always get back into the app even if the custom panel
 * misbehaves.
 */
@RequiresApi(Build.VERSION_CODES.N)
class PowerShadeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = Prefs.getOrNull() ?: return
        val enabled = !prefs.masterEnabled
        prefs.masterEnabled = enabled
        if (enabled) {
            ServiceBridge.start(this)
        } else {
            ServiceBridge.stop(this)
        }
        PowerShadeAccessibilityService.setEnabled(enabled)
        if (!enabled) ShadeWindowManager.current()?.collapse()
        updateTile()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val enabled = Prefs.getOrNull()?.masterEnabled ?: false
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (enabled) "On" else "Off"
        }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.isInstant = false
        }
        tile.updateTile()
    }

    /** Convenience for deep-linking into the accessibility settings from the tile. */
    fun component(): ComponentName = ComponentName(this, PowerShadeTileService::class.java)
}
