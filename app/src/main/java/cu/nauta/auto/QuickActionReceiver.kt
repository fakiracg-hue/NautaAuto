package cu.nauta.auto

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recibe los botones del widget. */
class QuickActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        QuickActions.run(context, intent.action) { pending.finish() }
    }
}
