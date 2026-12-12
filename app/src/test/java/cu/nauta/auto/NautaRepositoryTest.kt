package cu.nauta.auto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NautaRepositoryTest {
    private val server = MockWebServer()
    private val store = object : SessionStore { override var session: Session? = null }
    private val creds = Credentials("prueba@nauta.com.cu", "secreta")
    private lateinit var repo: NautaRepository

    @Before fun setUp() {
        server.start()
        repo = repository()
    }

    @After fun tearDown() = server.shutdown()

    private fun repository(client: OkHttpClient? = OkHttpClient()) = NautaRepository(
        clientProvider = { client },
        store = store,
        portalUrl = server.url("/"),
        probeUrl = server.url("/generate_204"),
        policy = PortalPolicy("http", server.hostName, server.port),
        io = Dispatchers.Unconfined,
    )

    private fun reply(body: String = "", code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    private fun redirect(to: String) =
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", to))

    private fun form(action: String = "/LoginServlet") = """
        <form id="formulario" action="$action" method="post">
          <input type="hidden" name="CSRFHW" value="abc123">
          <input type="hidden" name="wlanuserip" value="10.0.0.2">
          <input type="hidden" name="ssid" value="nauta">
          <input type="text" name="username"><input type="password" name="password">
        </form>"""

    private val loggedIn = """<script>var u = "ATTRIBUTE_UUID=UUID99&CSRFHW=abc123";</script>"""

    @Test fun `204 significa conectado`() = runTest {
        reply(code = 204)
        assertEquals(ConnectionStatus.Online, repo.checkStatus())
    }

    @Test fun `redireccion de la sonda requiere login`() = runTest {
        redirect("/")
        reply(form())
        assertEquals(ConnectionStatus.NeedsLogin, repo.checkStatus())
    }

    @Test fun `portal con error HTTP es inalcanzable`() = runTest {
        reply("<html></html>")
        reply(code = 503)
        assertTrue(repo.checkStatus() is ConnectionStatus.PortalUnreachable)
    }

    @Test fun `sin cliente no hay red`() = runTest {
        assertEquals(ConnectionStatus.NoNetwork, repository(null).checkStatus())
    }

    @Test fun `login envia campos ocultos y cookie y lee el tiempo`() = runTest {
        server.enqueue(MockResponse().setBody(form()).addHeader("Set-Cookie", "JSESSIONID=s1; Path=/"))
        reply(loggedIn)
        reply("01:30:00")

        assertEquals(LoginResult.Success("01:30:00"), repo.login(creds))
        server.takeRequest()
        val post = server.takeRequest()
        val sent = post.body.readUtf8()
        assertEquals("/LoginServlet", post.path)
        assertTrue("CSRFHW=abc123" in sent && "ssid=nauta" in sent && "password=secreta" in sent)
        assertEquals("JSESSIONID=s1", post.getHeader("Cookie"))
        assertEquals("UUID99", store.session?.uuid)
    }

    @Test fun `clave erronea no se reintenta`() = runTest {
        reply(form())
        reply("""<script>alert("El nombre de usuario o contraseña son incorrectos");</script>""")
        val result = repo.login(creds) as LoginResult.Failure
        assertFalse(result.retryable)
        assertTrue("incorrectos" in result.message)
        assertNull(store.session)
    }

    @Test fun `usuario ya conectado se reintenta`() = runTest {
        reply(form())
        reply("""<script>alert("El usuario ya está conectado.");</script>""")
        assertTrue((repo.login(creds) as LoginResult.Failure).retryable)
    }

    @Test fun `error 28521199 se reintenta una vez con sesion nueva`() = runTest {
        reply(form())
        reply("""<script>alert("No se pudo autorizar al usuario. Error 28521199");</script>""")
        reply(form())
        reply(loggedIn)
        reply("02:00:00")
        assertEquals(LoginResult.Success("02:00:00"), repo.login(creds))
        assertEquals(5, server.requestCount)
    }

    @Test fun `error 28521199 persistente es transitorio y generico`() = runTest {
        repeat(2) {
            reply(form())
            reply("""<script>alert("No se pudo autorizar al usuario. Error 28521199");</script>""")
        }
        val result = repo.login(creds) as LoginResult.Failure
        assertTrue(result.retryable && result.generic)
        assertEquals(4, server.requestCount)
    }

    @Test fun `HTML cambiado da un error claro sin enviar credenciales`() = runTest {
        reply("<html><body>Nuevo portal</body></html>")
        val result = repo.login(creds) as LoginResult.Failure
        assertTrue("formulario" in result.message)
        assertEquals(1, server.requestCount)
    }

    @Test fun `action hacia otro host se bloquea`() = runTest {
        reply(form("http://malo.example/robar"))
        val result = repo.login(creds) as LoginResult.Failure
        assertTrue("no autorizado" in result.message)
        assertEquals(1, server.requestCount)
    }

    @Test fun `redireccion 307 no reenvia la clave`() = runTest {
        reply(form())
        server.enqueue(MockResponse().setResponseCode(307).addHeader("Location", "/otro"))
        assertTrue(repo.login(creds) is LoginResult.Failure)
        assertEquals(2, server.requestCount)
    }

    @Test fun `logout html provoca un unico reintento`() = runTest {
        redirect("/web/logout.html")
        reply(form())
        reply(loggedIn)
        reply("00:10:00")
        assertEquals(LoginResult.Success("00:10:00"), repo.login(creds))
    }

    @Test fun `errorop descarta la sesion`() = runTest {
        store.session = Session(creds.username, "u", "c", "ip")
        reply("errorop")
        assertNull(repo.remainingTime())
        assertNull(store.session)
    }

    @Test fun `logout correcto borra la sesion`() = runTest {
        store.session = Session(creds.username, "u", "c", "ip")
        reply("logoutcallback('SUCCESS');")
        assertTrue(repo.logout())
        assertNull(store.session)
    }

    @Test fun `toString no revela la clave`() {
        assertFalse("secreta" in creds.toString())
    }
}
