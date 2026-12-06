package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnnounceLogicTest {
    private val a = AnnounceLogic()

    @Test fun `caida reconexion y conexion se anuncian una vez cada una`() {
        assertNull(a.next(Indicator.DISCONNECTED)) // estado inicial: silencio
        assertEquals("Conectando", a.next(Indicator.CONNECTING))
        assertEquals("Conectado a Internet", a.next(Indicator.CONNECTED))
        assertNull(a.next(Indicator.CONNECTED)) // sin repetir
        assertEquals("Conexión perdida", a.next(Indicator.ERROR))
        assertEquals("Reconectando", a.next(Indicator.CONNECTING))
        assertNull(a.next(Indicator.ERROR)) // intento fallido: sin aviso
        assertNull(a.next(Indicator.CONNECTING)) // no repite "reconectando"
        assertEquals("Conectado a Internet", a.next(Indicator.CONNECTED))
    }

    @Test fun `perdida directa a conectando`() {
        a.next(Indicator.CONNECTED)
        assertEquals("Se perdió la conexión. Reconectando", a.next(Indicator.CONNECTING))
    }
}
