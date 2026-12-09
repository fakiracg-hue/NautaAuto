package cu.jcell.generador

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Apps para las que se generan códigos. El identificador entra en el cálculo: un código no sirve en otra app. */
enum class TargetApp(val label: String, val id: String) {
    NAUTAAUTO("NautaAuto", "NAUTAAUTO"),
    JCELLAPN("JCell APN", "JCELLAPN"),
}

/**
 * Mismo algoritmo que las apps de JCell:
 *  Código = 10 símbolos de HMAC-SHA256(clave, "JCELL|" + app + "|" + ID), formato XXXXX-XXXXX.
 *  Símbolo = ALPHABET[byte % 32].
 */
object CodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    /** Limpia el ID escrito por el cliente (mayúsculas, sin guiones ni espacios). */
    fun cleanId(input: String) = input.uppercase().filter { it.isLetterOrDigit() }

    /** Un ID válido tiene 8 símbolos del alfabeto. */
    fun isValidId(input: String): Boolean = cleanId(input).let { it.length == 8 && it.all { c -> c in ALPHABET } }

    fun formatId(input: String) = cleanId(input).chunked(4).joinToString("-")

    fun generate(secret: String, app: TargetApp, deviceId: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(secret.toByteArray(), "HmacSHA256")) }
        val d = mac.doFinal("JCELL|${app.id}|${cleanId(deviceId)}".toByteArray())
        return (0 until 10).map { ALPHABET[(d[it].toInt() and 0xFF) % 32] }.joinToString("").chunked(5).joinToString("-")
    }

    @Suppress("unused")
    internal fun sha256(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
}
