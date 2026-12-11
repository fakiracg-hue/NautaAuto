package cu.nauta.auto

/** Formato de los usuarios de Nauta: usuario@nauta.com.cu, usuario@nauta.co.cu y usuario@nautaplus. */
object UsernameFormat {
    private val valid = Regex("""^[^@\s]+@(nauta\.(com|co)\.cu|nautaplus(\.(com|co)\.cu|\.cu)?)$""")

    fun isValid(user: String): Boolean = valid.matches(user)

    /** Las cuentas Nauta Plus (usuario@nautaplus) no tienen contador de tiempo. */
    fun isPlus(user: String): Boolean = user.substringAfter('@', "").lowercase().startsWith("nautaplus")
}

/** Elige la siguiente cuenta a probar cuando la actual se queda sin tiempo o saldo. */
object AccountRotation {
    /** Índice de la siguiente cuenta que aún no ha fallado, o null si ya fallaron todas. */
    fun nextIndex(names: List<String>, active: Int, failed: Set<String>): Int? {
        for (step in 1 until names.size) {
            val i = (active + step) % names.size
            if (names[i] !in failed) return i
        }
        return null
    }
}

/** Decide cuándo avisar de que queda poco tiempo: una sola vez por sesión. */
class LowTimeLogic {
    private var warned = false

    /** true si hay que avisar ahora. [thresholdMinutes] = 0 desactiva el aviso. */
    @Synchronized
    fun check(leftSeconds: Long?, thresholdMinutes: Int): Boolean {
        if (leftSeconds == null || thresholdMinutes <= 0) return false
        if (leftSeconds > thresholdMinutes * 60L) {
            warned = false // vuelve a armarse si el tiempo sube (recarga o cuenta nueva)
            return false
        }
        if (warned) return false
        warned = true
        return true
    }

    @Synchronized
    fun reset() { warned = false }
}

/** Reconoce el aviso del portal de que la cuenta no tiene tiempo o saldo. */
object Exhausted {
    private val regex = Regex("saldo|tiempo|agot|insuficiente|sin fondos", RegexOption.IGNORE_CASE)

    fun isExhausted(portalMessage: String): Boolean = regex.containsMatchIn(portalMessage)

    /** Frase para decir en voz alta cuando la cuenta en uso se quedó sin tiempo. */
    fun phrase(user: String, next: String?): String =
        "La cuenta $user se quedó sin tiempo. " +
            if (next != null) "Cambiando a la cuenta $next" else "No hay más cuentas disponibles"
}
