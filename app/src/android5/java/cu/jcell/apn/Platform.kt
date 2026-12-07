package cu.jcell.apn

import android.content.Context
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/** Variante Android 5.0 o superior: solo APIs disponibles desde la API 21. */
object Platform {
    const val NAME = "Android 5.0 o superior"

    fun simInfo(context: Context): SimInfo {
        val tm = ContextCompat.getSystemService(context, TelephonyManager::class.java)
        return SimInfo(tm?.simOperator.orEmpty(), tm?.simOperatorName.orEmpty())
    }
}
