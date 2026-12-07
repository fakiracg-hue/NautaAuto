package cu.jcell.apn

import android.content.Context
import android.net.Uri
import android.provider.Telephony

sealed interface ReadResult {
    data class Ok(val entries: List<ApnEntry>, val preferredId: Long?) : ReadResult
    /** El sistema no deja leer la tabla de APN (restricción de Android o del fabricante). */
    data class Unreadable(val reason: String) : ReadResult
}

/** Lectura de los APN con el proveedor de contenido de telefonía. */
object ApnReader {
    private val PREFERRED: Uri = Uri.parse("content://telephony/carriers/preferapn")

    fun read(context: Context): ReadResult {
        return try {
        val found = mutableListOf<ApnEntry>()
        context.contentResolver.query(
            Telephony.Carriers.CONTENT_URI,
            arrayOf("_id", "name", "apn", "numeric"),
            "name LIKE ? OR apn LIKE ?",
            arrayOf(ApnConfig.APN, ApnConfig.APN),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val entry = ApnEntry(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getString(3).orEmpty())
                if (ApnMatcher.isNauta(entry.name, entry.apn)) found += entry
            }
        } ?: return ReadResult.Unreadable("El sistema no devolvió la lista de APN")
        ReadResult.Ok(found, preferredId(context))
        } catch (e: SecurityException) {
            ReadResult.Unreadable("Android bloquea la lectura de APN en este teléfono")
        } catch (e: Exception) {
            ReadResult.Unreadable("No se pudo leer la lista de APN (${e.javaClass.simpleName})")
        }
    }

    private fun preferredId(context: Context): Long? = try {
        context.contentResolver.query(PREFERRED, arrayOf("_id"), null, null, null)?.use {
            if (it.moveToFirst()) it.getLong(0) else null
        }
    } catch (e: Exception) {
        null
    }
}
