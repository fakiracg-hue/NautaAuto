package cu.jcell.generador

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

data class Entry(val client: String, val app: String, val deviceId: String, val code: String, val time: Long)

/** Clave maestra e historial, cifrados en el teléfono. La clave nunca viaja dentro de la app. */
class Store(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context, "generador_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var secret: String
        get() = prefs.getString("secret", "").orEmpty()
        set(v) = prefs.edit().putString("secret", v.trim()).apply()

    var history: List<Entry>
        get() = runCatching {
            val a = JSONArray(prefs.getString("history", "[]"))
            (0 until a.length()).map {
                a.getJSONObject(it).let { o ->
                    Entry(o.getString("c"), o.getString("a"), o.getString("i"), o.getString("k"), o.getLong("t"))
                }
            }
        }.getOrDefault(emptyList())
        set(v) {
            val a = JSONArray()
            v.forEach {
                a.put(JSONObject().put("c", it.client).put("a", it.app).put("i", it.deviceId).put("k", it.code).put("t", it.time))
            }
            prefs.edit().putString("history", a.toString()).apply()
        }
}
