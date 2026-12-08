package cu.nauta.auto

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Botón en los ajustes rápidos (Android 7+): encendido = reconexión automática activa. */
@RequiresApi(Build.VERSION_CODES.N)
class ConnectTileService : TileService() {
    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        val s = CoroutineScope(Dispatchers.Main)
        scope = s
        s.launch { ConnectService.events.collect { refresh() } }
        refresh()
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
    }

    override fun onClick() {
        val app = application as NautaApp
        if (app.prefs.manualOff) QuickActions.connect(this) else QuickActions.disconnectAsync(this)
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val app = application as NautaApp
        val on = app.prefs.activated && app.prefs.credentials != null && !app.prefs.manualOff
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "NautaAuto"
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = if (!on) "Desconectado" else ConnectService.events.value?.indicator?.label ?: "Activo"
        }
        tile.updateTile()
    }
}
