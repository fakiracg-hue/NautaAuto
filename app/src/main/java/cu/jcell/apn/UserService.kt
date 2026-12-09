package cu.jcell.apn

import android.content.Context
import kotlin.system.exitProcess

/** Corre dentro del proceso de Shizuku (uid shell): aquí sí se permite `content insert` sobre los APN. */
class UserService() : IUserService.Stub() {
    @Suppress("unused", "UNUSED_PARAMETER")
    constructor(context: Context) : this()

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(command: String): String = try {
        val process = ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
        val out = process.inputStream.bufferedReader().readText()
        "${process.waitFor()}\n$out"
    } catch (e: Exception) {
        "-1\n${e.message}"
    }
}
