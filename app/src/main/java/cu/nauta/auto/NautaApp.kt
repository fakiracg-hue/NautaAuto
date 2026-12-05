package cu.nauta.auto

import android.app.Application

/** Instancias únicas compartidas por la UI y el Worker. */
class NautaApp : Application() {
    val prefs by lazy { SecurePrefs(this) }
    val repository by lazy { NautaRepository({ buildClient(this, prefs.certPin) }, prefs) }
}
