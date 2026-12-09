package cu.jcell.apn

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

/** Conexión con Shizuku: detección, permiso y ejecución de comandos sin root. */
object ShizukuManager {
    const val PACKAGE = "moe.shizuku.privileged.api"
    const val MARKET_URL = "market://details?id=$PACKAGE"
    const val PLAY_URL = "https://play.google.com/store/apps/details?id=$PACKAGE"
    const val APK_URL = "https://github.com/RikkaApps/Shizuku/releases/latest"
    private const val REQUEST_CODE = 1001

    enum class State {
        /** Android 5.x: Shizuku necesita Android 6.0 o superior. */
        UNSUPPORTED,
        NOT_INSTALLED,
        /** Instalado pero el servicio no está iniciado. */
        NOT_RUNNING,
        /** Activo, pero falta autorizar a JCell APN. */
        NO_PERMISSION,
        READY,
    }

    @Volatile
    private var service: IUserService? = null

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun state(context: Context): State {
        if (!Platform.shizukuSupported()) return State.UNSUPPORTED
        if (!isInstalled(context)) return State.NOT_INSTALLED
        return try {
            when {
                !Shizuku.pingBinder() || Shizuku.isPreV11() -> State.NOT_RUNNING
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> State.READY
                else -> State.NO_PERMISSION
            }
        } catch (e: Throwable) {
            State.NOT_RUNNING
        }
    }

    /** Muestra la petición de Shizuku. Devuelve false si hay que autorizar a mano desde la app Shizuku. */
    fun requestPermission(): Boolean = try {
        if (Shizuku.shouldShowRequestPermissionRationale()) {
            false
        } else {
            Shizuku.requestPermission(REQUEST_CODE)
            true
        }
    } catch (e: Throwable) {
        false
    }

    /** Avisa cuando Shizuku arranca, se detiene o responde a la petición de permiso. */
    fun register(onChange: () -> Unit): AutoCloseable? = try {
        val received = Shizuku.OnBinderReceivedListener { onChange() }
        val dead = Shizuku.OnBinderDeadListener { service = null; onChange() }
        val result = Shizuku.OnRequestPermissionResultListener { _, _ -> onChange() }
        Shizuku.addBinderReceivedListenerSticky(received)
        Shizuku.addBinderDeadListener(dead)
        Shizuku.addRequestPermissionResultListener(result)
        AutoCloseable {
            Shizuku.removeBinderReceivedListener(received)
            Shizuku.removeBinderDeadListener(dead)
            Shizuku.removeRequestPermissionResultListener(result)
        }
    } catch (e: Throwable) {
        null
    }

    private suspend fun bind(context: Context): IUserService? {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        return withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<IUserService?> { cont ->
                val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, UserService::class.java.name))
                    .daemon(false)
                    .processNameSuffix("shell")
                    .debuggable(false)
                    .version(1)
                val connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        val s = if (binder != null && binder.pingBinder()) IUserService.Stub.asInterface(binder) else null
                        service = s
                        if (cont.isActive) cont.resume(s)
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        service = null
                    }
                }
                try {
                    Shizuku.bindUserService(args, connection)
                } catch (e: Throwable) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    /** Ejecuta un comando de shell con los permisos de Shizuku. null si no se pudo conectar. */
    suspend fun exec(context: Context, command: String): RootShell.Result? = withContext(Dispatchers.IO) {
        try {
            val s = bind(context.applicationContext) ?: return@withContext null
            val raw = s.exec(command)
            val nl = raw.indexOf('\n')
            if (nl < 0) return@withContext RootShell.Result(-1, raw, "")
            RootShell.Result(raw.substring(0, nl).trim().toIntOrNull() ?: -1, raw.substring(nl + 1), "")
        } catch (e: Throwable) {
            null
        }
    }
}
