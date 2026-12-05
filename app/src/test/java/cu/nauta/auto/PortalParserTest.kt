package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortalParserTest {
    private val base = "https://secure.etecsa.net:8443/"

    @Test fun `extrae action absoluta y ocultos`() {
        val f = PortalParser.parseLoginForm(
            """<form id="formulario" action="/LoginServlet">
               <input type="hidden" name="CSRFHW" value="x"><input type="hidden" name="wlanuserip" value=""></form>""",
            base,
        )!!
        assertEquals("${base}LoginServlet", f.action)
        assertEquals(mapOf("CSRFHW" to "x", "wlanuserip" to ""), f.hidden)
    }

    @Test fun `sin CSRFHW devuelve null`() {
        assertNull(PortalParser.parseLoginForm("""<form id="formulario" action="/a"></form>""", base))
    }

    @Test fun `extrae uuid tiempo y alerta`() {
        assertEquals("AB12", PortalParser.attributeUuid("x?ATTRIBUTE_UUID=AB12&CSRFHW=1"))
        assertEquals("123:04:05", PortalParser.time("Quedan 123:04:05"))
        assertEquals("Sin saldo", PortalParser.alertMessage("""alert("Sin saldo");"""))
    }
}
