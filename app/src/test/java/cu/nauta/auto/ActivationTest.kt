package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationTest {
    private val secret = "TEST-SECRET-KEY"

    // Vectores generados con una implementación de referencia independiente (Python)
    @Test fun `el ID de dispositivo coincide con la referencia`() {
        assertEquals("6WTF-M6WG", Activation.deviceId("a1b2c3d4e5f60718"))
        assertEquals("JUP3-XMM8", Activation.deviceId("MACHINE-GUID-0001"))
    }

    @Test fun `el codigo coincide con la referencia`() {
        assertEquals("SHZLR-LYB4J", Activation.codeFor("6WTF-M6WG", secret))
        assertEquals("JWA8K-4PUVH", Activation.codeFor("JUP3-XMM8", secret))
        assertEquals("SNC6L-32UKV", Activation.codeFor("6WTF-M6WG", secret, "JCELLAPN"))
    }

    @Test fun `acepta el codigo sin importar mayusculas, guiones ni espacios`() {
        assertTrue(Activation.isValid("shzlr-lyb4j", "6WTF-M6WG", secret))
        assertTrue(Activation.isValid("  SHZLRLYB4J ", "6WTF-M6WG", secret))
    }

    @Test fun `un codigo no sirve en otro dispositivo ni con otra clave`() {
        assertFalse(Activation.isValid("SHZLR-LYB4J", "JUP3-XMM8", secret))
        assertFalse(Activation.isValid("SHZLR-LYB4J", "6WTF-M6WG", "OTRA-CLAVE"))
        assertFalse(Activation.isValid("", "6WTF-M6WG", secret))
    }
}
