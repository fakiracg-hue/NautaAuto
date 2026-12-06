package cu.nauta.auto

import androidx.core.content.ContextCompat
import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Indicator(val label: String) {
    DISCONNECTED("Desconectado"), CONNECTING("Conectando"), CONNECTED("Conectado"), ERROR("Error")
}

data class UiState(
    val indicator: Indicator = Indicator.DISCONNECTED,
    val detail: String = "",
    val timeLeft: String = "—",
    val savedUser: String = "",
    val hasCredentials: Boolean = false,
    val autoLogin: Boolean = false,
    val voice: Boolean = true,
    val activated: Boolean = false,
    val activationError: Boolean = false,
    val pin: String? = null,
    val candidatePin: String? = null,
    val log: List<String> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NautaApp
    private val prefs = app.prefs
    private val repository = app.repository
    private val connectivity = ContextCompat.getSystemService(app, ConnectivityManager::class.java)!!

    // Credenciales no guardadas: viven solo mientras la app esté abierta
    private var sessionCredentials: Credentials? = prefs.credentials
    private var job: Job? = null

    private val _state = MutableStateFlow(
        UiState(
            savedUser = prefs.credentials?.username.orEmpty(),
            hasCredentials = prefs.credentials != null,
            autoLogin = prefs.autoLogin,
            voice = prefs.voice,
            activated = prefs.activated,
            pin = prefs.certPin,
        ),
    )
    val state = _state.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { viewModelScope.launch { refresh() } }
        override fun onLost(network: Network) { viewModelScope.launch { refresh() } }
    }

    init {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        // La variante con Handler requiere API 26; refresh() solo lanza una corrutina
        connectivity.registerNetworkCallback(request, callback)
        if (prefs.autoLogin && prefs.activated) {
            NautaService.schedule(app)
            ConnectService.start(app)
        }
        // Refleja en pantalla lo que hace el servicio
        viewModelScope.launch {
            ConnectService.events.collect { event ->
                if (event == null) return@collect
                set(event.indicator, event.detail)
                event.timeLeft?.let { updateTime(it) }
                _state.update { it.copy(autoLogin = prefs.autoLogin) }
            }
        }
        refresh()
    }

    override fun onCleared() = connectivity.unregisterNetworkCallback(callback)

    private fun log(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _state.update { it.copy(log = (listOf("$time  $message") + it.log).take(100)) }
    }

    private fun set(indicator: Indicator, detail: String) {
        _state.update { it.copy(indicator = indicator, detail = detail, pin = prefs.certPin) }
        app.announcer.update(indicator)
        log("${indicator.label}: $detail")
    }

    fun save(username: String, password: String, remember: Boolean) {
        val user = username.trim().lowercase()
        // Contraseña en blanco = conservar la guardada del mismo usuario
        val secret = password.ifEmpty { sessionCredentials?.takeIf { it.username == user }?.password.orEmpty() }
        if (!Regex("""[^@\s]+@nauta\.(com|co)\.cu""").matches(user) || secret.isEmpty()) {
            log("Revise el usuario (usuario@nauta.com.cu o @nauta.co.cu) y la contraseña")
            return
        }
        val credentials = Credentials(user, secret)
        sessionCredentials = credentials
        prefs.credentials = if (remember) credentials else null
        if (!remember) setAutoLogin(false)
        _state.update { it.copy(savedUser = user, hasCredentials = true) }
        log(if (remember) "Credenciales guardadas cifradas" else "Credenciales solo en memoria")
    }

    fun forget() {
        sessionCredentials = null
        prefs.credentials = null
        setAutoLogin(false)
        _state.update { it.copy(savedUser = "", hasCredentials = false) }
        log("Credenciales borradas")
    }

    fun activate(key: String) {
        if (Activation.isValid(key)) {
            prefs.activated = true
            _state.update { it.copy(activated = true, activationError = false) }
            log("Aplicación activada")
            if (prefs.autoLogin) {
                NautaService.schedule(app)
                ConnectService.start(app)
            }
            refresh()
        } else {
            _state.update { it.copy(activationError = true) }
        }
    }

    fun setVoice(enabled: Boolean) {
        prefs.voice = enabled
        _state.update { it.copy(voice = enabled) }
    }

    fun setAutoLogin(enabled: Boolean) {
        if (enabled && prefs.credentials == null) {
            log("Para el login automático hay que guardar las credenciales")
            return
        }
        prefs.autoLogin = enabled
        if (enabled) {
            NautaService.schedule(app)
            ConnectService.start(app)
        } else {
            NautaService.cancel(app)
            ConnectService.stop(app)
        }
        _state.update { it.copy(autoLogin = enabled) }
    }

    /** Comprueba el estado y, si procede, inicia sesión. */
    fun refresh() = run(manual = false)

    fun connect() = run(manual = true)

    private fun run(manual: Boolean) {
        if (!prefs.activated) return // sin activar no se conecta
        // En modo automático el servicio es el único que revisa e inicia sesión
        if (!manual && prefs.autoLogin) {
            ConnectService.start(app)
            return
        }
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            // Pequeña espera para que la red recién conectada tenga IP y DNS
            if (!manual) delay(1500)
            when (val status = repository.checkStatus()) {
                ConnectionStatus.Online -> {
                    set(Indicator.CONNECTED, "Hay Internet")
                    updateTime(repository.remainingTime())
                }
                ConnectionStatus.NoNetwork -> set(Indicator.DISCONNECTED, "Sin red")
                is ConnectionStatus.PortalUnreachable -> set(Indicator.ERROR, status.reason)
                ConnectionStatus.NeedsLogin -> {
                    val credentials = sessionCredentials
                    if (credentials == null || !(manual || prefs.autoLogin)) {
                        set(Indicator.DISCONNECTED, "El portal requiere iniciar sesión")
                    } else {
                        login(credentials)
                    }
                }
            }
        }
    }

    private suspend fun login(credentials: Credentials) {
        set(Indicator.CONNECTING, "Iniciando sesión…")
        when (val result = repository.login(credentials)) {
            is LoginResult.Success -> {
                set(Indicator.CONNECTED, "Sesión iniciada")
                updateTime(result.timeLeft)
            }
            is LoginResult.Failure -> {
                if (!result.retryable && prefs.autoLogin) setAutoLogin(false)
                set(Indicator.ERROR, result.message)
            }
        }
    }

    private fun updateTime(time: String?) = _state.update { it.copy(timeLeft = time ?: "—") }

    fun disconnect() {
        job?.cancel()
        job = viewModelScope.launch {
            setAutoLogin(false) // si no, volvería a conectarse y a gastar tiempo
            if (repository.logout()) {
                updateTime(null)
                set(Indicator.DISCONNECTED, "Sesión cerrada")
            } else {
                set(Indicator.ERROR, "No se pudo cerrar la sesión; use el portal en el navegador")
            }
        }
    }

    fun fetchPin() = viewModelScope.launch {
        val pin = withContext(Dispatchers.IO) { readPortalFingerprint(app) }
        if (pin == null) log("No se pudo leer el certificado del portal")
        _state.update { it.copy(candidatePin = pin) }
    }

    fun answerPin(accept: Boolean) {
        if (accept) {
            prefs.certPin = _state.value.candidatePin
            log("Certificado del portal fijado")
        }
        _state.update { it.copy(candidatePin = null, pin = prefs.certPin) }
    }
}
