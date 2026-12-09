package cu.nauta.auto

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Credenciales, sesión y ajustes cifrados.
 * Nota: Google marcó security-crypto como obsoleta en 1.1.0; aquí se usa porque es requisito.
 */
class SecurePrefs(private val context: Context) : SessionStore {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "nauta_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private fun put(block: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(block).apply()

    /** Todas las cuentas guardadas (cifradas). Lee también el formato antiguo de una sola cuenta. */
    var accounts: List<Credentials>
        get() {
            val raw = prefs.getString("accounts", null)
            if (raw != null) {
                return runCatching {
                    val array = JSONArray(raw)
                    (0 until array.length()).map { i ->
                        array.getJSONObject(i).let { Credentials(it.getString("u"), it.getString("p")) }
                    }
                }.getOrDefault(emptyList())
            }
            val u = prefs.getString("user", null) ?: return emptyList()
            val p = prefs.getString("pass", null) ?: return emptyList()
            return listOf(Credentials(u, p))
        }
        set(list) = put {
            remove("user"); remove("pass")
            if (list.isEmpty()) { remove("accounts"); remove("active") }
            else {
                val array = JSONArray()
                list.forEach { array.put(JSONObject().put("u", it.username).put("p", it.password)) }
                putString("accounts", array.toString())
            }
        }

    /** Posición de la cuenta en uso dentro de [accounts]. */
    var activeIndex: Int
        get() = prefs.getInt("active", 0)
        set(v) = put { putInt("active", v) }

    /** Cuenta en uso. Al asignar, se agrega (o actualiza) y queda como la activa; null borra todas. */
    var credentials: Credentials?
        get() = accounts.let { it.getOrNull(activeIndex) ?: it.firstOrNull() }
        set(value) {
            if (value == null) { accounts = emptyList(); return }
            val list = accounts.toMutableList()
            val i = list.indexOfFirst { it.username == value.username }
            if (i >= 0) list[i] = value else list.add(value)
            accounts = list
            activeIndex = list.indexOfFirst { it.username == value.username }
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

    /** Código de activación guardado. Se vuelve a verificar contra este dispositivo en cada uso. */
    var activationCode: String
        get() = prefs.getString("activation_code", "").orEmpty()
        set(v) = put { putString("activation_code", v) }

    /** Activada solo si el código guardado corresponde a ESTE dispositivo. */
    val activated: Boolean
        get() = Activation.isValid(activationCode, Activation.deviceId(context))

    /** Minutos restantes a partir de los cuales se avisa (0 = sin aviso). */
    var warnMinutes: Int
        get() = prefs.getInt("warn_min", 10)
        set(v) = put { putInt("warn_min", v) }

    /** Avisos de voz y notificación al cambiar la conexión. */
    var voice: Boolean
        get() = prefs.getBoolean("voice", true)
        set(v) = put { putBoolean("voice", v) }

    /** Huella SHA-256 del certificado del portal, en hexadecimal. */
    var certPin: String?
        get() = prefs.getString("pin", null)
        set(v) = put { putString("pin", v) }
}
