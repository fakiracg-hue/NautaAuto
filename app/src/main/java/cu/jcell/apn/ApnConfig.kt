package cu.jcell.apn

/** Parámetro mostrado al usuario. [copiable] = false para los campos que se dejan vacíos. */
data class ApnParam(val label: String, val value: String, val copiable: Boolean)

/** Parámetros exactos del APN NAUTA (Cuba, ETECSA). */
object ApnConfig {
    const val NAME = "NAUTA"
    const val APN = "nauta"
    const val MCC = "368"
    const val MNC = "01"
    const val NUMERIC = "36801"
    const val TYPE = "default"

    private const val UNSET = "No definido"

    /** Lista completa, en el orden de la pantalla de APN de Android. */
    val params: List<ApnParam> = listOf(
        ApnParam("Nombre", NAME, true),
        ApnParam("APN", APN, true),
        ApnParam("Proxy", UNSET, false),
        ApnParam("Puerto", UNSET, false),
        ApnParam("Nombre de usuario", UNSET, false),
        ApnParam("Contraseña", UNSET, false),
        ApnParam("Servidor", UNSET, false),
        ApnParam("MMSC", UNSET, false),
        ApnParam("Proxy MMS", UNSET, false),
        ApnParam("Puerto MMS", UNSET, false),
        ApnParam("MCC", MCC, true),
        ApnParam("MNC", MNC, true),
        ApnParam("Tipo de autenticación", "Ninguno", false),
        ApnParam("Tipo de APN", TYPE, true),
        ApnParam("Protocolo APN", "IPv4", false),
        ApnParam("Protocolo de roaming APN", "IPv4", false),
        ApnParam("APN activado", "Sí", false),
        ApnParam("Portadora", "Sin especificar", false),
        ApnParam("Tipo de operador de red virtual móvil", "Ninguno", false),
        ApnParam("Valor del operador de red virtual móvil", UNSET, false),
    )

    /**
     * Comando para insertar el APN con root (tabla telephony/carriers).
     * Los campos "No definido" simplemente no se envían.
     */
    fun insertCommand(): String = listOf(
        "name:s:$NAME",
        "apn:s:$APN",
        "mcc:s:$MCC",
        "mnc:s:$MNC",
        "numeric:s:$NUMERIC",
        "type:s:$TYPE",
        "authtype:i:0", // Ninguno
        "protocol:s:IP", // IPv4
        "roaming_protocol:s:IP", // IPv4
        "carrier_enabled:i:1", // activado
        "bearer:i:0", // sin especificar
    ).joinToString(" ", prefix = "content insert --uri content://telephony/carriers ") { "--bind $it" }

    /** Lista los APN llamados nauta (sin distinguir mayúsculas) usando la identidad de shell. */
    const val QUERY_COMMAND =
        "content query --uri content://telephony/carriers --projection _id:name:apn:numeric " +
            "--where \"name LIKE 'nauta' OR apn LIKE 'nauta'\""

    const val QUERY_ID_COMMAND =
        "content query --uri content://telephony/carriers --projection _id --where \"name='NAUTA'\""

    fun setPreferredCommand(id: Long) =
        "content insert --uri content://telephony/carriers/preferapn --bind apn_id:i:$id"
}

data class ApnEntry(val id: Long, val name: String, val apn: String, val numeric: String)

object ApnMatcher {
    /** Un APN cuenta como NAUTA si su nombre o su dirección APN es "nauta" (sin distinguir mayúsculas). */
    fun isNauta(name: String?, apn: String?): Boolean =
        name.equals("nauta", ignoreCase = true) || apn.equals("nauta", ignoreCase = true)
}

/** Datos de la SIM. */
data class SimInfo(val operator: String, val name: String, val extra: String = "") {
    val present get() = operator.isNotEmpty()
    /** MCC 368 + MNC 01 = ETECSA (Cuba). */
    val isEtecsa get() = operator == ApnConfig.NUMERIC
}

/** Interpreta la salida de `content query`. */
object ApnParser {
    private val row = Regex("""_id=(\d+),\s*name=([^,]*),\s*apn=([^,]*)(?:,\s*numeric=(.*))?""")

    fun parse(out: String): List<ApnEntry> = out.lineSequence()
        .filter { it.startsWith("Row:") }
        .mapNotNull { line ->
            row.find(line)?.let { m ->
                ApnEntry(m.groupValues[1].toLong(), m.groupValues[2].trim(), m.groupValues[3].trim(), m.groupValues[4].trim())
            }
        }
        .filter { ApnMatcher.isNauta(it.name, it.apn) }
        .toList()

    /** La consulta funcionó (con o sin resultados), no fue rechazada por permisos. */
    fun isQueryOk(out: String): Boolean = out.contains("Row:") || out.contains("No result found")
}
