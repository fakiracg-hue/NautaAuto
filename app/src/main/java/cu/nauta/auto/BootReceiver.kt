package cu.nauta.auto

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reinicia la reconexión automática al encender el teléfono o actualizar la app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as NautaApp
        if (app.prefs.activated && app.prefs.credentials != null) {
            NautaService.schedule(context)
            ConnectService.start(context)
        }
    }
}
