package cu.nauta.auto

import org.jsoup.Jsoup

/** Formulario de login: URL de envío (absoluta) y todos sus campos ocultos. */
data class LoginForm(val action: String, val hidden: Map<String, String>)

/** Análisis del HTML del portal. No depende de Android ni de la red. */
object PortalParser {
    private val UUID_RE = Regex("""ATTRIBUTE_UUID=([A-Za-z0-9]+)""")
    private val TIME_RE = Regex("""\b\d{1,4}:[0-5]\d:[0-5]\d\b""")
    private val ALERT_RE = Regex("""alert\(\s*["'](.+?)["']\s*\)""")

    /** Devuelve null si la página no tiene la estructura esperada. */
    fun parseLoginForm(html: String, baseUrl: String): LoginForm? {
        val doc = Jsoup.parse(html, baseUrl)
        val form = doc.selectFirst("form#formulario")
            ?: doc.select("form").firstOrNull { it.selectFirst("input[name=CSRFHW]") != null }
            ?: return null
        val action = form.absUrl("action")
        val hidden = form.select("input[type=hidden][name]")
            .associate { it.attr("name") to it.attr("value") }
        // wlanuserip puede venir vacío, pero ambos campos deben existir
        if (action.isEmpty() || hidden["CSRFHW"].isNullOrEmpty() || "wlanuserip" !in hidden) return null
        return LoginForm(action, hidden)
    }

    fun attributeUuid(text: String): String? = UUID_RE.find(text)?.groupValues?.get(1)

    fun time(text: String): String? = TIME_RE.find(text)?.value

    /** Mensaje de error que el portal muestra con alert(). */
    fun alertMessage(html: String): String? = ALERT_RE.find(html)?.groupValues?.get(1)
}
