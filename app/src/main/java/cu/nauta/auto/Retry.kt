package cu.nauta.auto

/** Espera entre intentos: 5, 10, 20, 40 y luego 60 s siempre. Conectado: se revisa cada 30 s. */
fun retryDelayMillis(failures: Int): Long =
    if (failures <= 0) 30_000L else minOf(5_000L shl minOf(failures - 1, 4), 60_000L)
