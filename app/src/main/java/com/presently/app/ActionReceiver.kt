package com.presently.app
import android.content.*

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Actions.run(c, i.action ?: return) }
}
