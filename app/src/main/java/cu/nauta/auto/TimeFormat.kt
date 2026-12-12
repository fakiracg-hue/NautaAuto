package cu.nauta.auto

/** Conversión entre "HH:MM:SS" y segundos, para el contador local del tiempo restante. */
object TimeFormat {
    fun parse(text: String): Long? {
        val p = text.trim().split(":")
        if (p.size != 3) return null
        val h = p[0].toLongOrNull() ?: return null
        val m = p[1].toLongOrNull() ?: return null
        val s = p[2].toLongOrNull() ?: return null
        return h * 3600 + m * 60 + s
    }

    /** Días, horas, minutos y segundos (Nauta Plus): "12d 05h 03m 09s". */
    fun formatDhms(seconds: Long): String {
        val t = seconds.coerceAtLeast(0)
        return "%dd %02dh %02dm %02ds".format(t / 86400, t % 86400 / 3600, t % 3600 / 60, t % 60)
    }

    fun format(seconds: Long): String {
        val t = seconds.coerceAtLeast(0)
        return "%02d:%02d:%02d".format(t / 3600, t % 3600 / 60, t % 60)
    }
}
