package cu.nauta.auto

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.net.ssl.SSLException

/** Cookies solo en memoria: caducan con la sesión del portal. */
class MemoryCookieJar : CookieJar {
    private val cookies = mutableListOf<Cookie>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { new ->
            this.cookies.removeAll { it.name == new.name && it.domain == new.domain && it.path == new.path }
            this.cookies.add(new)
        }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        cookies.removeAll { it.expiresAt < System.currentTimeMillis() }
        return cookies.filter { it.matches(url) }
    }

    @Synchronized
    fun clear() = cookies.clear()
}

data class Credentials(val username: String, val password: String) {
    // Evita que la contraseña aparezca en logs o trazas
    override fun toString() = "Credentials(username=$username, password=***)"
}

/** Datos necesarios para consultar el tiempo y cerrar sesión. */
data class Session(val username: String, val uuid: String, val csrf: String, val userIp: String)

interface SessionStore {
    var session: Session?
}

sealed interface ConnectionStatus {
    data object Online : ConnectionStatus
    data object NeedsLogin : ConnectionStatus
    data object NoNetwork : ConnectionStatus
    data class PortalUnreachable(val reason: String) : ConnectionStatus
}

sealed interface LoginResult {
    data class Success(val timeLeft: String?) : LoginResult
    /** [retryable] = false cuando repetir no sirve (clave errónea, sin saldo, HTML cambiado). */
    data class Failure(
        val message: String,
        val retryable: Boolean,
        val certProblem: Boolean = false,
        /** Error genérico de autorización del portal (p. ej. 28521199): transitorio, conviene espaciar los intentos. */
        val generic: Boolean = false,
    ) : LoginResult
}

/** Único destino autorizado para enviar credenciales. */
data class PortalPolicy(
    val scheme: String = "https",
    val host: String = "secure.etecsa.net",
    val port: Int = 8443,
) {
    fun allows(url: HttpUrl) = url.scheme == scheme && url.host == host && url.port == port
}

private class SessionExpired : IOException("El portal redirigió a logout.html")
private class PortalError(message: String) : IOException(message)

private data class Page(val url: HttpUrl, val body: String, val code: Int)

class NautaRepository(
    /** Se invoca en cada petición para poder atar el cliente a la red actual. Null = sin red. */
    private val clientProvider: () -> OkHttpClient?,
    private val store: SessionStore,
    private val cookies: MemoryCookieJar = MemoryCookieJar(),
    private val portalUrl: HttpUrl = "https://secure.etecsa.net:8443/".toHttpUrl(),
    private val probeUrl: HttpUrl = "http://connectivitycheck.gstatic.com/generate_204".toHttpUrl(),
    private val policy: PortalPolicy = PortalPolicy(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** Se llama si falla el TLS; devuelve true si se renovó la huella y conviene reintentar. */
    private val onCertProblem: () -> Boolean = { false },
) {
    private val PERMANENT = Regex("incorrect|saldo|no existe|bloquead", RegexOption.IGNORE_CASE)
    private val GENERIC = Regex("28521199|no se pudo autorizar", RegexOption.IGNORE_CASE)
    private val mutex = Mutex() // evita dos logins simultáneos (UI + WorkManager)

    private fun client(): OkHttpClient = (clientProvider() ?: throw PortalError("Sin red Wi-Fi o Ethernet"))
        .newBuilder()
        .cookieJar(cookies)
        .followRedirects(false) // cada salto se valida a mano
        .followSslRedirects(false)
        .build()

    suspend fun checkStatus(retryCert: Boolean = true): ConnectionStatus = withContext(io) {
        val client = clientProvider() ?: return@withContext ConnectionStatus.NoNetwork
        val code = try {
            client.newBuilder().followRedirects(false).build()
                .newCall(Request.Builder().url(probeUrl).header("Cache-Control", "no-cache").build())
                .execute().use { it.code }
        } catch (e: IOException) {
            null // DNS o conexión bloqueados: se comprueba el portal
        }
        if (code == 204) return@withContext ConnectionStatus.Online
        try {
            val page = fetch(Request.Builder().url(portalUrl).build())
            if (page.code in 200..299) ConnectionStatus.NeedsLogin
            else ConnectionStatus.PortalUnreachable("El portal respondió HTTP ${page.code}")
        } catch (e: SessionExpired) {
            clearSession()
            ConnectionStatus.NeedsLogin
        } catch (e: IOException) {
            if (e is SSLException && retryCert && onCertProblem()) checkStatus(retryCert = false)
            else ConnectionStatus.PortalUnreachable(describe(e))
        }
    }

    suspend fun login(credentials: Credentials): LoginResult = mutex.withLock {
        withContext(io) {
            var result = loginOnce(credentials)
            if (result is LoginResult.Failure && result.certProblem && onCertProblem()) result = loginOnce(credentials)
            if (result is LoginResult.Failure && result.generic) {
                // Error 28521199: datos de sesión en conflicto o portal saturado. Un único reintento
                // con todo nuevo (cookies, sesión guardada y conexiones abiertas) tras una breve pausa
                clearSession()
                clientProvider()?.connectionPool?.evictAll()
                delay(2_500)
                result = loginOnce(credentials)
            }
            result
        }
    }

    private fun loginOnce(credentials: Credentials): LoginResult {
            return try {
                try {
                    doLogin(credentials)
                } catch (e: SessionExpired) {
                    clearSession()
                    doLogin(credentials) // un único reintento con formulario nuevo
                }
            } catch (e: PortalError) {
                LoginResult.Failure(e.message!!, retryable = false)
            } catch (e: SSLException) {
                // El certificado se renueva solo: no es un error definitivo
                LoginResult.Failure(describe(e), retryable = true, certProblem = true)
            } catch (e: IOException) {
                LoginResult.Failure(describe(e), retryable = true)
            }
    }

    private fun doLogin(credentials: Credentials): LoginResult {
        cookies.clear()
        val first = fetch(Request.Builder().url(portalUrl).build())
        if (first.code !in 200..299) throw IOException("El portal respondió HTTP ${first.code}")
        val form = PortalParser.parseLoginForm(first.body, first.url.toString())
            ?: return LoginResult.Failure("No se reconoce el formulario del portal (¿cambió su HTML?)", retryable = true)

        val body = FormBody.Builder().apply {
            form.hidden.forEach { (k, v) -> add(k, v) }
            add("username", credentials.username)
            add("password", credentials.password)
        }.build()
        val action = validate(form.action.toHttpUrl())
        val result = fetch(Request.Builder().url(action).post(body).build())
        if (result.code !in 200..299) throw IOException("El portal respondió HTTP ${result.code}")

        val uuid = PortalParser.attributeUuid(result.body + " " + result.url)
        if (uuid == null) {
            PortalParser.alertMessage(result.body)?.let {
                // Solo es definitivo lo que no se arregla solo (clave, saldo, bloqueo)
                val generic = GENERIC.containsMatchIn(it)
                return LoginResult.Failure(
                    "Portal: $it" + if (generic) " (error temporal del portal; se reintenta con sesión nueva)" else "",
                    retryable = !PERMANENT.containsMatchIn(it),
                    generic = generic,
                )
            }
            if (!result.body.contains("Logged in", ignoreCase = true)) {
                throw IOException("Respuesta de login no reconocida")
            }
            return LoginResult.Success(PortalParser.time(result.body))
        }
        val session = Session(credentials.username, uuid, form.hidden.getValue("CSRFHW"), form.hidden.getValue("wlanuserip"))
        store.session = session
        // Si falla la consulta del tiempo, el login sigue siendo válido
        val time = try { queryTime(session) } catch (e: IOException) { null }
        return LoginResult.Success(time)
    }

    /** Tiempo restante (HH:MM:SS) de la sesión abierta, o null si no se puede obtener. */
    suspend fun remainingTime(): String? = mutex.withLock {
        withContext(io) {
            val session = store.session ?: return@withContext null
            try {
                queryTime(session)
            } catch (e: SessionExpired) {
                clearSession()
                null
            } catch (e: IOException) {
                null
            }
        }
    }

    private fun queryTime(s: Session): String? {
        val body = sessionForm(s).add("op", "getLeftTime").build()
        val url = portalUrl.resolve("/EtecsaQueryServlet")!!
        val page = fetch(Request.Builder().url(url).post(body).build())
        if (page.body.contains("errorop", ignoreCase = true)) throw SessionExpired()
        return PortalParser.time(page.body)
    }

    /** Cierra la sesión para dejar de consumir tiempo. */
    suspend fun logout(): Boolean = mutex.withLock {
        withContext(io) {
            val s = store.session ?: return@withContext false
            val url = portalUrl.resolve("/LogoutServlet")!!.newBuilder()
                .addQueryParameter("username", s.username)
                .addQueryParameter("ATTRIBUTE_UUID", s.uuid)
                .addQueryParameter("CSRFHW", s.csrf)
                .addQueryParameter("wlanuserip", s.userIp)
                .build()
            val ok = try {
                fetch(Request.Builder().url(url).build()).body.contains("SUCCESS", ignoreCase = true)
            } catch (e: IOException) {
                false
            }
            if (ok) clearSession()
            ok
        }
    }

    private fun sessionForm(s: Session) = FormBody.Builder()
        .add("username", s.username)
        .add("ATTRIBUTE_UUID", s.uuid)
        .add("CSRFHW", s.csrf)
        .add("wlanuserip", s.userIp)

    private fun clearSession() {
        cookies.clear()
        store.session = null
    }

    /** Validación de dominio: nada sale hacia un host distinto del portal. */
    private fun validate(url: HttpUrl): HttpUrl {
        if (!policy.allows(url)) throw PortalError("Destino no autorizado: ${url.scheme}://${url.host}:${url.port}")
        return url
    }

    /** Ejecuta la petición siguiendo hasta 5 redirecciones validadas. */
    private fun fetch(initial: Request): Page {
        var request = initial
        repeat(6) {
            validate(request.url)
            if (request.url.encodedPath.endsWith("logout.html")) throw SessionExpired()
            client().newCall(request).execute().use { response ->
                val location = response.header("Location")
                if (response.code !in 300..399 || location == null) {
                    return Page(response.request.url, response.body?.string().orEmpty(), response.code)
                }
                val next = request.url.resolve(location) ?: throw PortalError("Redirección inválida")
                // 307/308 conservarían el cuerpo con la contraseña: no se admiten
                if (response.code == 307 || response.code == 308) throw PortalError("Redirección no admitida")
                request = Request.Builder().url(next).build()
            }
        }
        throw IOException("Demasiadas redirecciones")
    }

    private fun describe(e: IOException): String =
        if (e is PortalError) e.message!!
        else if (e is SSLException) "Certificado del portal distinto; renovando automáticamente"
        else "El portal no responde: ${e.javaClass.simpleName}"
}
