package cu.nauta.auto

import android.app.Application

/** Instancias únicas compartidas por la UI y el Worker. */
class NautaApp : Application() {
    val prefs by lazy { SecurePrefs(this) }
    val announcer by lazy { StatusAnnouncer(this) { prefs.voice } }
    val repository by lazy {
        NautaRepository({ buildClient(this, pinOnFirstUse()) }, prefs, onCertProblem = { refreshPin() })
    }

    /** Obtiene y fija el certificado la primera vez que se ve el portal. Hilo de E/S. */
    @Synchronized
    private fun pinOnFirstUse(): String? =
        prefs.certPin ?: readPortalFingerprint(this)?.also { prefs.certPin = it }

    /**
     * Renovación automática: si el portal presenta otro certificado, se lee y se fija de nuevo.
     * Devuelve true solo si la huella cambió. No se envían datos antes de que el TLS acabe.
     */
    @Synchronized
    private fun refreshPin(): Boolean {
        val fresh = readPortalFingerprint(this) ?: return false
        if (fresh == prefs.certPin) return false
        prefs.certPin = fresh
        announcer.info("Certificado del portal actualizado automáticamente")
        return true
    }
}
