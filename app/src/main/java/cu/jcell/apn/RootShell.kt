package cu.jcell.apn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/** Ejecución de comandos como root (su). Falla sin error si el teléfono no tiene root. */
object RootShell {
    data class Result(val code: Int, val out: String, val err: String)

    suspend fun run(command: String, timeoutMillis: Long = 10_000): Result? = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            withTimeoutOrNull(timeoutMillis) {
                runInterruptible {
                    val p = Runtime.getRuntime().exec("su")
                    process = p
                    p.outputStream.bufferedWriter().use { it.write(command + "\nexit\n") }
                    val out = p.inputStream.bufferedReader().readText()
                    val err = p.errorStream.bufferedReader().readText()
                    Result(p.waitFor(), out, err)
                }
            }
        } catch (e: IOException) {
            null // no existe el binario su
        } finally {
            process?.destroy()
        }
    }

    suspend fun isAvailable(): Boolean = run("id")?.out?.contains("uid=0") == true
}

/** Alta del APN NAUTA con root. */
object RootInstaller {
    sealed interface Outcome {
        data class Done(val id: Long?) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    suspend fun install(): Outcome {
        val insert = RootShell.run(ApnConfig.insertCommand())
            ?: return Outcome.Failed("No se pudo ejecutar su")
        val text = insert.out + insert.err
        if (insert.code != 0 || text.contains("Exception", true) || text.contains("Error", true)) {
            return Outcome.Failed("El sistema rechazó el comando: ${text.trim().take(160)}")
        }
        val id = Regex("_id=(\\d+)").findAll(RootShell.run(ApnConfig.QUERY_ID_COMMAND)?.out.orEmpty())
            .lastOrNull()?.groupValues?.get(1)?.toLongOrNull()
        // Dejarlo como APN preferido (mejor esfuerzo; en teléfonos con dos SIM puede no aplicarse)
        if (id != null) RootShell.run(ApnConfig.setPreferredCommand(id))
        return Outcome.Done(id)
    }
}
