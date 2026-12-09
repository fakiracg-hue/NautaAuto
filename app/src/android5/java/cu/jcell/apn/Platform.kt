package cu.jcell.apn

import android.content.Context
import android.os.Build
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/** Variante Android 5.0 o superior: solo APIs disponibles desde la API 21. */
object Platform {
    const val NAME = "Android 5.0 o superior"

    /** Shizuku necesita Android 6.0 (API 23) o superior. */
    fun shizukuSupported(): Boolean = Build.VERSION.SDK_INT >= 23

    fun simInfo(context: Context): SimInfo {
        val tm = ContextCompat.getSystemService(context, TelephonyManager::class.java)
        return SimInfo(tm?.simOperator.orEmpty(), tm?.simOperatorName.orEmpty())
    }
}
