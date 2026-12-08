package cu.nauta.auto

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Decide QUÉ frase anunciar en cada cambio de estado. Lógica pura y testeable:
 * una sola frase por cambio y "reconectando" una sola vez por caída.
 */
class AnnounceLogic {
    private var last: Indicator? = null
    private var wasConnected = false
    private var reconnecting = false

    @Synchronized
    fun next(now: Indicator): String? {
        val prev = last
        last = now
        if (now == prev) return null
        return when (now) {
            Indicator.CONNECTED -> {
                wasConnected = true
                reconnecting = false
                if (prev == null) null else "Conectado a Internet"
            }
            Indicator.CONNECTING -> when {
                reconnecting -> null
                else -> {
                    reconnecting = true
                    when {
                        prev == Indicator.CONNECTED -> "Se perdió la conexión. Reconectando"
                        wasConnected -> "Reconectando"
                        else -> "Conectando"
                    }
                }
            }
            Indicator.DISCONNECTED, Indicator.ERROR -> {
                if (prev == Indicator.CONNECTED) {
                    reconnecting = false
                    "Conexión perdida"
                } else null
            }
        }
    }
}

/** Notificación y voz para los cambios de conexión. Sin motor de voz, solo notifica. */
class StatusAnnouncer(private val context: Context, private val enabled: () -> Boolean) {
    private val logic = AnnounceLogic()
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayDeque<String>()

    @Synchronized
    fun update(indicator: Indicator) {
        val message = logic.next(indicator) ?: return
        if (!enabled()) return
        notify(message)
        speak(message)
    }

    /** Aviso con notificación y voz (por ejemplo, queda poco tiempo). */
    @Synchronized
    fun alert(message: String) {
        if (!enabled()) return
        notify(message)
        speak(message)
    }

    /** Aviso informativo sin voz. */
    fun info(message: String) {
        if (enabled()) notify(message)
    }

    private fun speak(message: String) {
        val engine = tts ?: TextToSpeech(context.applicationContext) { status ->
            synchronized(this) {
                if (status == TextToSpeech.SUCCESS) {
                    configure()
                    ready = true
                    while (pending.isNotEmpty()) say(pending.removeFirst())
                } else {
                    pending.clear()
                }
            }
        }.also { tts = it }
        if (ready) say(message) else pending.addLast(message)
        if (engine === tts && !ready && pending.size > 5) pending.removeFirst()
    }

    private fun say(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_ADD, null, "nauta")
    }

    /** Android no indica el género de una voz: se prefiere por nombre y se sube el tono. */
    private fun configure() {
        val engine = tts ?: return
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        val locale = listOf(Locale("es", "US"), Locale("es", "MX"), Locale("es", "ES"), Locale("es"))
            .firstOrNull { engine.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE } ?: Locale("es")
        engine.language = locale
        val spanish = runCatching { engine.voices }.getOrNull().orEmpty()
            .filter { it.locale.language == "es" }
        val female = spanish.filter(::looksFemale)
            .sortedBy { it.isNetworkConnectionRequired }
            .firstOrNull()
        if (female != null) runCatching { engine.voice = female }
        engine.setPitch(if (female != null) 1.0f else 1.15f)
    }

    private fun looksFemale(voice: Voice): Boolean =
        voice.features.orEmpty().any { it.contains("female", true) && !it.contains("male", true).and(!it.contains("female", true)) } ||
            Regex("female|fem\\b|mujer|-sfb|-eed", RegexOption.IGNORE_CASE).containsMatchIn(voice.name)

    private fun notify(message: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val manager = ContextCompat.getSystemService(context, NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel("nauta_eventos", "Cambios de conexión", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        manager.notify(
            3,
            NotificationCompat.Builder(context, "nauta_eventos")
                .setSmallIcon(R.drawable.ic_nauta)
                .setContentTitle("NautaAuto")
                .setContentText(message)
                .setAutoCancel(true)
                .build(),
        )
    }
}
