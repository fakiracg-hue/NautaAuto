package cu.nauta.auto

/** Una versión de la aplicación y lo que cambió en ella. */
data class Release(val version: String, val changes: List<String>)

/** Historial de cambios, de la versión más reciente a la más antigua. */
object Changelog {
    val releases = listOf(
        Release(
            "1.5.2",
            listOf(
                "Las cuentas Nauta Plus muestran el tiempo restante con el formato original del portal (HH:MM:SS)",
                "Error 28521199 «No se pudo autorizar al usuario»: se reintenta con sesión y conexión nuevas y se espera más entre intentos para no bloquear la cuenta",
            ),
        ),
        Release(
            "1.5.1",
            listOf(
                "Las cuentas Nauta Plus muestran el tiempo restante en días, horas, minutos y segundos",
                "El símbolo de infinito ahora es más pequeño",
            ),
        ),
        Release(
            "1.5.0",
            listOf(
                "Las cuentas Nauta Plus muestran un símbolo de infinito animado en lugar del contador",
                "Se muestra el número de versión y de compilación",
                "El registro de eventos aparece contraído",
                "Nueva sección con el historial de cambios",
                "Aviso por voz cuando la cuenta en uso se queda sin tiempo",
                "Activación por dispositivo: cada teléfono necesita su propio código",
            ),
        ),
        Release(
            "1.4.0",
            listOf(
                "Soporte para usuarios usuario@nautaplus",
                "La selección del aviso de poco tiempo es una lista desplegable",
            ),
        ),
        Release(
            "1.3.0",
            listOf(
                "Varias cuentas con cambio automático cuando una se queda sin tiempo o saldo",
                "Aviso de poco tiempo con notificación y voz",
                "Acceso rápido: widget, mosaico de ajustes y accesos directos",
            ),
        ),
        Release("1.2.0", listOf("La desconexión es permanente: no se reconecta sola hasta pulsar «Conectar ahora»")),
        Release("1.1.0", listOf("Nueva interfaz con el estilo de JCell")),
        Release("1.0.0", listOf("Primera versión: conexión y reconexión automática al portal Nauta")),
    )
}
