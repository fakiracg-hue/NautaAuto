package cu.jcell.apn

import android.content.Context
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/** Variante Android 9.0 o superior: añade el identificador de operador de la SIM (API 28). */
object Platform {
    const val NAME = "Android 9.0 o superior"

    fun simInfo(context: Context): SimInfo {
        val tm = ContextCompat.getSystemService(context, TelephonyManager::class.java)
        val carrierId = tm?.simCarrierId?.takeIf { it > 0 }?.let { "id $it" }.orEmpty()
        return SimInfo(tm?.simOperator.orEmpty(), tm?.simOperatorName.orEmpty(), carrierId)
    }
}
