package cu.nauta.auto

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Credenciales, sesión y ajustes cifrados.
 * Nota: Google marcó security-crypto como obsoleta en 1.1.0; aquí se usa porque es requisito.
 */
class SecurePrefs(context: Context) : SessionStore {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "nauta_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private fun put(block: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(block).apply()

    var credentials: Credentials?
        get() {
            val u = prefs.getString("user", null) ?: return null
            val p = prefs.getString("pass", null) ?: return null
            return Credentials(u, p)
        }
        set(value) = put {
            if (value == null) { remove("user"); remove("pass") }
            else { putString("user", value.username); putString("pass", value.password) }
        }

    override var session: Session?
        get() {
            val u = prefs.getString("s_user", null) ?: return null
            return Session(
                u,
                prefs.getString("s_uuid", "")!!,
                prefs.getString("s_csrf", "")!!,
                prefs.getString("s_ip", "")!!,
            )
        }
        set(v) = put {
            if (v == null) listOf("s_user", "s_uuid", "s_csrf", "s_ip").forEach { remove(it) }
            else {
                putString("s_user", v.username); putString("s_uuid", v.uuid)
                putString("s_csrf", v.csrf); putString("s_ip", v.userIp)
            }
        }

    /** Login automático en segundo plano (consume tiempo: desactivado por defecto). */
    var autoLogin: Boolean
        get() = prefs.getBoolean("auto", false)
        set(v) = put { putBoolean("auto", v) }

    /** El usuario pulsó Desconectar: no se reconecta hasta que pulse Conectar ahora (persiste al reiniciar). */
    var manualOff: Boolean
        get() = prefs.getBoolean("manual_off", false)
        set(v) = put { putBoolean("manual_off", v) }

    /** La app queda activada al introducir la clave correcta. */
    var activated: Boolean
        get() = prefs.getBoolean("activated", false)
        set(v) = put { putBoolean("activated", v) }

    /** Avisos de voz y notificación al cambiar la conexión. */
    var voice: Boolean
        get() = prefs.getBoolean("voice", true)
        set(v) = put { putBoolean("voice", v) }

    /** Huella SHA-256 del certificado del portal, en hexadecimal. */
    var certPin: String?
        get() = prefs.getString("pin", null)
        set(v) = put { putString("pin", v) }
}
