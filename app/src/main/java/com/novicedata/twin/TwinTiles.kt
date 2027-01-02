package com.novicedata.twin

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import java.lang.ref.WeakReference

internal object TwinSettingsBridge {
    @Volatile var liveModel: WeakReference<LauncherModel>? = null
}

/** Opens an activity from a tile and closes the pull-down (Android 14+ requires a PendingIntent). */
@Suppress("DEPRECATION")
@android.annotation.SuppressLint("StartActivityAndCollapseDeprecated") // the Intent form only runs below Android 14 // english-only
private fun TileService.openAndCollapse(intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (Build.VERSION.SDK_INT >= 34) {
        startActivityAndCollapse(PendingIntent.getActivity(this, intent.hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    } else startActivityAndCollapse(intent)
}

class SpotlightTileService : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val open = {
            SpotlightRequest.request()
            openAndCollapse(Intent(this, MainActivity::class.java))
        }
        if (isLocked) unlockAndRun(open) else open()
    }
}
