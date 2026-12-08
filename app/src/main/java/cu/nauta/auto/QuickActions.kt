package cu.nauta.auto

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Conectar y desconectar sin abrir la app: lo usan el mosaico, los atajos y el widget. */
object QuickActions {
    const val ACTION_CONNECT = "cu.nauta.auto.CONNECT"
    const val ACTION_DISCONNECT = "cu.nauta.auto.DISCONNECT"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Vuelve a activar la reconexión automática y conecta ya. */
    fun connect(context: Context) {
        val app = context.applicationContext as NautaApp
        if (!app.prefs.activated || app.prefs.credentials == null) return
        app.prefs.manualOff = false
        ConnectService.start(context)
        ConnectService.kick()
        runCatching { ConnectWidget.refresh(context) }
    }

    /** Cierra la sesión y deja la reconexión apagada hasta pulsar Conectar. */
    fun disconnectAsync(context: Context, done: () -> Unit = {}) {
        val app = context.applicationContext as NautaApp
        if (!app.prefs.activated) { done(); return }
        app.prefs.manualOff = true
        ConnectService.kick()
        scope.launch {
            try {
                app.repository.logout()
            } finally {
                runCatching { ConnectWidget.refresh(context) }
                done()
            }
        }
    }

    fun run(context: Context, action: String?, done: () -> Unit = {}) {
        when (action) {
            ACTION_CONNECT -> { connect(context); done() }
            ACTION_DISCONNECT -> disconnectAsync(context, done)
            else -> done()
        }
    }
}
