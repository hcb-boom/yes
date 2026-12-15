package com.presently.app
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: tap it in the notification shade to start your default focus session. */
class FocusTile : TileService() {
    override fun onStartListening() = refreshTile()
    private fun a11yOn() = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains(packageName)
    private fun refreshTile() {
        val t = qsTile ?: return; val on = Store.focusOn(this)
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE; t.label = "Focus"
        val id = resources.getIdentifier("ic_stat", "drawable", packageName); if (id != 0) t.icon = Icon.createWithResource(this, id)
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (on) "${Store.focusLeftMs(this) / 60000 + 1} min left" else "${Store.num(this, "dur", 25)} min"
        t.updateTile()
    }
    override fun onClick() { if (isLocked) unlockAndRun { go() } else go() }
    private fun go() {
        val ready = !Store.focusOn(this) && !Store.brute(this) && Store.blocked(this).isNotEmpty() && a11yOn() && Store.enabled(this)
        if (ready) { Store.setPausedUntil(this, 0L); Store.startFocus(this, Store.num(this, "dur", 25)); Sfx.good(this); Notif.show(this); refreshTile() }
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}
