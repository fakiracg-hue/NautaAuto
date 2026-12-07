package cu.jcell.apn

import android.content.Context
import java.security.MessageDigest

/** Código de activación. Solo se guarda su huella SHA-256 en el código. */
object Activation {
    private const val HASH = "6c840af1a4f8f489b66246321c8eee260c9b34579f2d563c048ee3490da28f18"
    private const val PREFS = "jcell_apn"
    private const val KEY = "activated"

    fun isValid(input: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.trim().uppercase().toByteArray())
        return digest.joinToString("") { "%02x".format(it) } == HASH
    }

    fun isActivated(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun markActivated(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
}
