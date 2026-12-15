package com.presently.app
import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build

object Notif {
    const val PAUSE = "com.presently.app.PAUSE"; const val RESUME = "com.presently.app.RESUME"
    const val DISABLE = "com.presently.app.DISABLE"; const val ENABLE = "com.presently.app.ENABLE"
    const val BRUTE_EXIT = "com.presently.app.BRUTE_EXIT"; const val PAUSE_LONG = "com.presently.app.PAUSE_LONG"
    private const val CH = "presently_status"
    private const val F = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun act(c: Context, a: String): PendingIntent =
        if (a == BRUTE_EXIT || Store.needAuth(c, a))
            PendingIntent.getActivity(c, a.hashCode(), Intent(c, AuthActivity::class.java).putExtra("act", a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), F)
        else PendingIntent.getBroadcast(c, a.hashCode(), Intent(c, ActionReceiver::class.java).setAction(a), F)

    @Suppress("DEPRECATION")
    private fun builder(c: Context, ch: String): Notification.Builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, ch) else Notification.Builder(c)
    private fun icon(c: Context) = c.resources.getIdentifier("ic_stat", "drawable", c.packageName).let { if (it != 0) it else android.R.drawable.ic_lock_idle_lock }

    fun remind(c: Context, title: String, text: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("presently_remind", "Time-left reminders", NotificationManager.IMPORTANCE_HIGH))
        val b = builder(c, "presently_remind").setSmallIcon(icon(c)).setContentTitle(title).setContentText(text).setAutoCancel(true)
        if (Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(9000) else b.setPriority(Notification.PRIORITY_HIGH)
        nm.notify(2, b.build())
    }

    fun show(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, "Presently status", NotificationManager.IMPORTANCE_LOW))
        val pu = Store.pausedUntil(c)
        val b = builder(c, CH).setSmallIcon(icon(c)).setOngoing(true).setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        when {
            Store.brute(c) -> b.setContentTitle("🔒 Brute Block is ON").setContentText("Pause and disable are locked. Stay strong!")
                .addAction(0, "Exit…", act(c, BRUTE_EXIT))
            !Store.enabled(c) -> b.setContentTitle("⛔ Presently is OFF").setContentText("Apps are not being blocked.")
                .addAction(0, "Turn on", act(c, ENABLE))
            System.currentTimeMillis() < pu -> { val fo = Store.focusOn(c)
                b.setContentTitle(if (fo) "☕ Focus break, timer paused" else "⏸ Paused, blocking resumes soon").setWhen(pu)
                    .setUsesChronometer(true).setChronometerCountDown(true).addAction(0, "Resume now", act(c, RESUME))
                if (!fo) b.addAction(0, "Disable", act(c, DISABLE)) }
            Store.focusOn(c) -> { b.setContentTitle("⏱ Focus session running").setContentText("About ${Store.focusLeftMs(c) / 60000 + 1} min left. Stay with it!")
                if (!Store.breakUsed(c) && Store.pausesLeft(c) > 0) b.addAction(0, "Break 2 min", act(c, PAUSE)) }
            else -> {
                val left = Store.pausesLeft(c)
                b.setContentTitle("Presently is protecting your focus")
                    .setStyle(Notification.BigTextStyle().bigText(if (left > 0) Quotes.current(c) else "No pauses left today. You’ve got this! 💪"))
                if (left > 0) b.addAction(0, "Pause 2 min ($left left)", act(c, PAUSE))
                b.addAction(0, "Disable", act(c, DISABLE))
            }
        }
        nm.notify(1, b.build())
    }
}
