package cu.nauta.auto

import android.app.Application

/** Instancias únicas compartidas por la UI y el Worker. */
class NautaApp : Application() {
    val prefs by lazy { SecurePrefs(this) }
    val announcer by lazy { StatusAnnouncer(this) { prefs.voice } }
    val repository by lazy { NautaRepository({ buildClient(this, pinOnFirstUse()) }, prefs) }

    /**
     * Fija el certificado la primera vez que se ve el portal. Una huella ya guardada
     * nunca se reemplaza sola. Se llama desde un hilo de E/S.
     */
    @Synchronized
    private fun pinOnFirstUse(): String? =
        prefs.certPin ?: readPortalFingerprint(this)?.also { prefs.certPin = it }
}
