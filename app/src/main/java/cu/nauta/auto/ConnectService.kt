package cu.nauta.auto

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ServiceEvent(val indicator: Indicator, val detail: String, val timeLeft: String? = null)

/** Servicio en primer plano: vigila la conexión y reintenta sin límite hasta reconectar. */
class ConnectService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, ID, notification("Vigilando la conexión"), type)
        if (loop?.isActive != true) loop = scope.launch { watch() }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun watch() {
        val app = application as NautaApp
        var failures = 0
        while (scope.isActive && app.prefs.activated) {
            val credentials = app.prefs.credentials ?: break // se reinicia al guardar credenciales
            if (app.prefs.manualOff) {
                // Desconexión permanente: solo se vuelve a conectar al pulsar "Conectar ahora"
                publish(ServiceEvent(Indicator.DISCONNECTED, "Desconectado. Pulse «Conectar ahora» para volver a conectar"))
                sleep(60_000L)
                continue
            }
            val paused = pausedUntil - SystemClock.elapsedRealtime()
            if (paused > 0) {
                val stopped = pausedUntil == Long.MAX_VALUE
                publish(
                    ServiceEvent(
                        Indicator.DISCONNECTED,
                        if (stopped) "Detenido: revise usuario y contraseña y pulse Conectar ahora" else "Reconexión en pausa",
                    ),
                )
                sleep(minOf(paused, 30_000L))
                continue
            }
            var connected = false
            try {
                when (val status = app.repository.checkStatus()) {
                    ConnectionStatus.Online -> {
                        connected = true
                        publish(ServiceEvent(Indicator.CONNECTED, "Hay Internet", app.repository.remainingTime()))
                    }
                    ConnectionStatus.NoNetwork -> publish(ServiceEvent(Indicator.DISCONNECTED, "Sin red; esperando"))
                    is ConnectionStatus.PortalUnreachable -> publish(ServiceEvent(Indicator.ERROR, status.reason))
                    ConnectionStatus.NeedsLogin -> {
                        publish(ServiceEvent(Indicator.CONNECTING, "Intento ${failures + 1}"))
                        when (val result = app.repository.login(credentials)) {
                            is LoginResult.Success -> {
                                connected = true
                                publish(ServiceEvent(Indicator.CONNECTED, "Sesión iniciada", result.timeLeft))
                            }
                            is LoginResult.Failure -> {
                                publish(ServiceEvent(Indicator.ERROR, result.message))
                                // Insistir con datos erróneos (clave, saldo, bloqueo) puede bloquear la cuenta
                                if (!result.retryable) pausedUntil = Long.MAX_VALUE
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                publish(ServiceEvent(Indicator.ERROR, "Fallo inesperado: ${e.javaClass.simpleName}"))
            }
            failures = if (connected) 0 else failures + 1
            sleep(retryDelayMillis(failures))
        }
        stopSelf()
    }

    /** Espera, pero se despierta antes si cambia la red o el usuario pide reintentar. */
    private suspend fun sleep(millis: Long) {
        withTimeoutOrNull(millis) { wake.receive() }
    }

    private fun publish(event: ServiceEvent) {
        _events.value = event
        (application as NautaApp).announcer.update(event.indicator)
        ContextCompat.getSystemService(this, NotificationManager::class.java)!!
            .notify(ID, notification("${event.indicator.label}: ${event.detail}"))
    }

    private fun notification(text: String): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            ContextCompat.getSystemService(this, NotificationManager::class.java)!!.createNotificationChannel(
                NotificationChannel(CHANNEL, "Conexión automática", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_nauta)
            .setContentTitle("NautaAuto")
            .setContentText(text)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .build()
    }

    companion object {
        private const val ID = 2
        private const val CHANNEL = "nauta_auto"
        private val _events = MutableStateFlow<ServiceEvent?>(null)
        val events = _events.asStateFlow()

        @Volatile
        var running = false
            private set

        /** Marca de tiempo (elapsedRealtime) hasta la que no se reconecta. */
        @Volatile
        var pausedUntil = 0L

        private val wake = Channel<Unit>(Channel.CONFLATED)

        /** Reintento inmediato; también anula cualquier pausa. */
        fun kick() {
            pausedUntil = 0L
            wake.trySend(Unit)
        }

        fun pause(millis: Long) {
            pausedUntil = SystemClock.elapsedRealtime() + millis
        }

        fun start(context: Context) {
            // Android puede negar el arranque desde segundo plano; se reintenta al abrir la app
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, ConnectService::class.java))
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ConnectService::class.java))
            _events.value = null
        }
    }
}
