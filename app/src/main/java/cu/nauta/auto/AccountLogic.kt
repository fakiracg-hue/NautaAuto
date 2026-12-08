package cu.nauta.auto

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
