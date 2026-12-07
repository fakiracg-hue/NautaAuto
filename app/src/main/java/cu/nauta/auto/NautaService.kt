package cu.nauta.auto

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Verificación periódica. WorkManager no permite intervalos menores de 15 minutos. */
class NautaService(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as NautaApp
        if (!app.prefs.activated) return Result.success()
        val credentials = app.prefs.credentials ?: return Result.success()
        if (app.prefs.manualOff) return Result.success() // desconectado a propósito
        if (ConnectService.running) return Result.success() // ya hay un vigilante activo

        return when (app.repository.checkStatus()) {
            ConnectionStatus.Online, ConnectionStatus.NoNetwork -> Result.success()
            is ConnectionStatus.PortalUnreachable -> retry()
            ConnectionStatus.NeedsLogin -> when (val r = app.repository.login(credentials)) {
                is LoginResult.Success -> {
                    notify("Conectado a Nauta" + (r.timeLeft?.let { " · quedan $it" } ?: ""))
                    Result.success()
                }
                is LoginResult.Failure ->
                    if (r.retryable) retry()
                    else {
                        // Insistir con datos erróneos puede bloquear la cuenta
                        notify("Reintentos detenidos: ${r.message}")
                        Result.success()
                    }
            }
        }
    }

    private fun retry() = Result.retry() // sin límite; WorkManager aumenta la espera

    private fun notify(text: String) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val manager = ContextCompat.getSystemService(context, NotificationManager::class.java)!!
        // Los canales de notificación existen desde Android 8
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel("nauta", "Estado de Nauta", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        manager.notify(
            1,
            NotificationCompat.Builder(context, "nauta")
                .setSmallIcon(R.drawable.ic_nauta)
                .setContentTitle("Nauta Auto")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .build(),
        )
    }

    companion object {
        private const val NAME = "nauta-check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<NautaService>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
