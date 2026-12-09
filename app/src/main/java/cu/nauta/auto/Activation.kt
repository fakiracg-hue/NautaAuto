package cu.nauta.auto

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Activación por dispositivo. Cada teléfono muestra un ID y necesita el código generado para ese ID.
 *
 * Algoritmo común a todas las apps y a los generadores de JCell:
 *  - ID = 8 símbolos tomados de SHA-256("JCELL-ID|" + idBruto), formato XXXX-XXXX
 *  - Código = 10 símbolos tomados de HMAC-SHA256(clave, "JCELL|" + app + "|" + ID), formato XXXXX-XXXXX
 *  - Símbolo = ALPHABET[byte % 32]
 */
object Activation {
    const val APP_ID = "NAUTAAUTO"
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun symbols(bytes: ByteArray, count: Int) =
        (0 until count).joinToString("") { ALPHABET[(bytes[it].toInt() and 0xFF) % 32].toString() }

    private fun clean(s: String) = s.uppercase().filter { it.isLetterOrDigit() }

    /** ID corto que se muestra al usuario, a partir del identificador del dispositivo. */
    fun deviceId(raw: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest("JCELL-ID|$raw".toByteArray())
        return symbols(d, 8).chunked(4).joinToString("-")
    }

    fun deviceId(context: Context): String =
        deviceId(Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty())

    fun codeFor(deviceId: String, secret: String = BuildConfig.ACTIVATION_SECRET, app: String = APP_ID): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(secret.toByteArray(), "HmacSHA256")) }
        val d = mac.doFinal("JCELL|$app|${clean(deviceId)}".toByteArray())
        return symbols(d, 10).chunked(5).joinToString("-")
    }

    fun isValid(input: String, deviceId: String, secret: String = BuildConfig.ACTIVATION_SECRET): Boolean {
        val given = clean(input)
        return given.isNotEmpty() && given == clean(codeFor(deviceId, secret))
    }
}
