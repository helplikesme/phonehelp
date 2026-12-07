package com.vivek.phonehelper.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.vivek.phonehelper.data.ShieldPreferences

/**
 * Quick Settings Tile for 1-tap Quiet Shield On/Off from the notification shade.
 */
class ShieldTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val prefs = ShieldPreferences(this)
        prefs.isShieldEnabled = !prefs.isShieldEnabled
        syncTileState()
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val enabled = ShieldPreferences(this).isShieldEnabled
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (enabled) "VIP Only" else "All On"
        tile.updateTile()
    }
}
