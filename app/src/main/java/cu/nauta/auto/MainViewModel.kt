package cu.nauta.auto

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class Indicator(val label: String) {
    DISCONNECTED("Desconectado"), CONNECTING("Conectando"), CONNECTED("Conectado"), ERROR("Error")
}

data class UiState(
    val indicator: Indicator = Indicator.DISCONNECTED,
    val detail: String = "",
    val timeLeft: String = "—",
    val savedUser: String = "",
    val accounts: List<String> = emptyList(),
    val warnMinutes: Int = 10,
    val hasCredentials: Boolean = false,
    val voice: Boolean = true,
    val activated: Boolean = false,
    val activationError: Boolean = false,
    val deviceId: String = "",
    val pin: String? = null,
    val log: List<String> = emptyList(),
) {
    /** Nauta Plus: sin contador de tiempo. */
    val isPlus: Boolean get() = UsernameFormat.isPlus(savedUser)
}

/** La reconexión automática es permanente: el servicio en primer plano hace todo el trabajo. */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NautaApp
    private val prefs = app.prefs
    private val repository = app.repository
    private val connectivity = ContextCompat.getSystemService(app, ConnectivityManager::class.java)!!

    // Contador local del tiempo restante: se resincroniza con el portal, pero avanza cada segundo
    private var baseSeconds: Long? = null
    private var baseAt = 0L

    private val _state = MutableStateFlow(
        UiState(
            savedUser = prefs.credentials?.username.orEmpty(),
            accounts = prefs.accounts.map { it.username },
            warnMinutes = prefs.warnMinutes,
            hasCredentials = prefs.credentials != null,
            voice = prefs.voice,
            activated = prefs.activated,
            deviceId = Activation.deviceId(application),
            pin = prefs.certPin,
        ),
    )
    val state = _state.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        // Al cambiar la red se despierta al servicio para reintentar de inmediato
        override fun onAvailable(network: Network) = wakeService()
        override fun onLost(network: Network) = wakeService()
    }

    init {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        connectivity.registerNetworkCallback(request, callback)
        ensureService()
        // Refleja en pantalla lo que hace el servicio
        viewModelScope.launch {
            ConnectService.events.collect { event ->
                if (event == null) return@collect
                set(event.indicator, event.detail)
                event.timeLeft?.let { syncTime(it, force = event.detail.startsWith("Sesión iniciada")) }
            }
        }
        // Reloj: la cuenta atrás avanza sola, no se queda fija entre consultas
        viewModelScope.launch {
            while (true) {
                delay(1000)
                renderTime()
            }
        }
    }

    override fun onCleared() = connectivity.unregisterNetworkCallback(callback)

    private fun ensureService() {
        if (prefs.activated && prefs.credentials != null) {
            NautaService.schedule(app)
            ConnectService.start(app)
        }
    }

    private fun wakeService() {
        if (prefs.activated && prefs.credentials != null) {
            ConnectService.start(app)
            ConnectService.kick()
        }
    }

    /** Al abrir la app se despierta al servicio para comprobar enseguida. */
    fun refresh() = wakeService()

    private fun log(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _state.update { it.copy(log = (listOf("$time  $message") + it.log).take(100)) }
    }

    private fun set(indicator: Indicator, detail: String) {
        val current = _state.value
        _state.update {
            it.copy(
                indicator = indicator, detail = detail, pin = prefs.certPin,
                // el servicio puede haber cambiado de cuenta por su cuenta
                savedUser = prefs.credentials?.username.orEmpty(),
                accounts = prefs.accounts.map { a -> a.username },
            )
        }
        trackSession(indicator)
        renderTime()
        if (current.indicator == indicator && current.detail == detail) return // sin repetir en el registro
        app.announcer.update(indicator)
        log("${indicator.label}: $detail")
    }

    // ---- duración de la sesión ----

    private var connectedAt: Long? = null

    /** Anota en el registro cuánto duró cada conexión. */
    private fun trackSession(indicator: Indicator) {
        val start = connectedAt
        if (indicator == Indicator.CONNECTED) {
            if (start == null) connectedAt = SystemClock.elapsedRealtime()
        } else if (start != null) {
            connectedAt = null
            log("Conexión activa durante ${TimeFormat.format((SystemClock.elapsedRealtime() - start) / 1000)}")
        }
    }

    // ---- tiempo restante ----

    private fun currentSeconds(): Long? =
        baseSeconds?.let { (it - (SystemClock.elapsedRealtime() - baseAt) / 1000).coerceAtLeast(0) }

    private fun syncTime(text: String, force: Boolean) {
        val fromPortal = TimeFormat.parse(text) ?: return
        val local = currentSeconds()
        // Solo se corrige si hay una diferencia apreciable, para que no salte de un lado a otro
        if (force || local == null || abs(local - fromPortal) > 90) {
            baseSeconds = fromPortal
            baseAt = SystemClock.elapsedRealtime()
        }
        renderTime()
    }

    private fun renderTime() {
        val connected = _state.value.indicator == Indicator.CONNECTED
        val text = if (connected) currentSeconds()?.let { if (_state.value.isPlus) TimeFormat.formatDhms(it) else TimeFormat.format(it) } ?: "—" else "—"
        _state.update { if (it.timeLeft == text) it else it.copy(timeLeft = text) }
    }

    // ---- acciones ----

    fun save(username: String, password: String) {
        val user = username.trim().lowercase()
        // Contraseña en blanco = conservar la guardada del mismo usuario
        val secret = password.ifEmpty { prefs.accounts.firstOrNull { it.username == user }?.password.orEmpty() }
        if (!UsernameFormat.isValid(user) || secret.isEmpty()) {
            log("Revise el usuario (usuario@nauta.com.cu, @nauta.co.cu o @nautaplus) y la contraseña")
            return
        }
        prefs.credentials = Credentials(user, secret)
        _state.update {
            it.copy(savedUser = user, hasCredentials = true, accounts = prefs.accounts.map { a -> a.username })
        }
        log("Credenciales guardadas cifradas")
        ensureService()
        ConnectService.kick() // reintenta ya, también si estaba detenido por datos erróneos
    }

    fun forget() {
        prefs.credentials = null
        NautaService.cancel(app)
        ConnectService.stop(app)
        baseSeconds = null
        _state.update { it.copy(savedUser = "", hasCredentials = false, accounts = emptyList()) }
        log("Todas las cuentas borradas")
    }

    /** Cambia a otra cuenta guardada: cierra la sesión actual y conecta con la elegida. */
    fun selectAccount(user: String) {
        val index = prefs.accounts.indexOfFirst { it.username == user }
        if (index < 0 || index == prefs.activeIndex) return
        prefs.activeIndex = index
        baseSeconds = null
        _state.update { it.copy(savedUser = user) }
        log("Cuenta en uso: $user")
        viewModelScope.launch {
            repository.logout()
            prefs.manualOff = false
            ensureService()
            ConnectService.kick()
        }
    }

    fun removeAccount(user: String) {
        val activeName = prefs.credentials?.username
        val rest = prefs.accounts.filter { it.username != user }
        prefs.accounts = rest
        if (rest.isEmpty()) {
            NautaService.cancel(app)
            ConnectService.stop(app)
            baseSeconds = null
        } else {
            prefs.activeIndex = rest.indexOfFirst { it.username == activeName }.coerceAtLeast(0)
            if (activeName == user) { baseSeconds = null; ConnectService.kick() }
        }
        _state.update {
            it.copy(
                savedUser = prefs.credentials?.username.orEmpty(),
                hasCredentials = rest.isNotEmpty(),
                accounts = rest.map { a -> a.username },
            )
        }
        log("Cuenta quitada: $user")
    }

    fun setWarnMinutes(minutes: Int) {
        prefs.warnMinutes = minutes
        _state.update { it.copy(warnMinutes = minutes) }
    }

    fun activate(key: String) {
        if (Activation.isValid(key, _state.value.deviceId)) {
            prefs.activationCode = key
            _state.update { it.copy(activated = true, activationError = false) }
            log("Aplicación activada")
            ensureService()
        } else {
            _state.update { it.copy(activationError = true) }
        }
    }

    fun setVoice(enabled: Boolean) {
        prefs.voice = enabled
        _state.update { it.copy(voice = enabled) }
    }

    /** Reintento inmediato. */
    fun connect() {
        if (!prefs.activated) return
        prefs.manualOff = false // vuelve a funcionar la reconexión automática
        ensureService()
        ConnectService.kick()
        log("Reintento inmediato")
    }

    /** Cierra la sesión y deja la reconexión automática apagada hasta pulsar "Conectar ahora". */
    fun disconnect() {
        prefs.manualOff = true
        ConnectService.kick() // despierta al vigilante para que deje de reconectar
        viewModelScope.launch {
            if (repository.logout()) {
                baseSeconds = null
                set(Indicator.DISCONNECTED, "Sesión cerrada. Pulse «Conectar ahora» para volver a conectar")
            } else {
                set(Indicator.ERROR, "No se pudo cerrar la sesión; use el portal en el navegador")
            }
        }
    }

}
