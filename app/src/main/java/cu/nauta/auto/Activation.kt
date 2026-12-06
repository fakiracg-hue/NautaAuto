package cu.nauta.auto

import java.security.MessageDigest

/** Clave de activación. Solo se guarda su huella SHA-256, no la clave en claro. */
object Activation {
    private const val HASH = "a8d9f59dcdda70c7b1c8eab52020f6ead40fc9b9be6c9a992a4b2e7e42500841"

    fun isValid(input: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.trim().uppercase().toByteArray())
        return digest.joinToString("") { "%02x".format(it) } == HASH
    }
}
