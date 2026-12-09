package cu.jcell.apn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApnTests {
    @Test fun matcherIgnoresCase() {
        assertTrue(ApnMatcher.isNauta("NAUTA", ""))
        assertTrue(ApnMatcher.isNauta("nauta", null))
        assertTrue(ApnMatcher.isNauta("Otro", "Nauta"))
        assertFalse(ApnMatcher.isNauta("internet", "etecsa"))
        assertFalse(ApnMatcher.isNauta(null, null))
    }

    @Test fun paramsAreComplete() {
        assertEquals(20, ApnConfig.params.size)
        assertEquals("368", ApnConfig.params.first { it.label == "MCC" }.value)
        assertEquals("01", ApnConfig.params.first { it.label == "MNC" }.value)
        assertEquals("default", ApnConfig.params.first { it.label == "Tipo de APN" }.value)
    }

    @Test fun insertCommandHasKeyFields() {
        val c = ApnConfig.insertCommand()
        assertTrue(c.startsWith("content insert --uri content://telephony/carriers"))
        assertTrue(c.contains("--bind name:s:NAUTA"))
        assertTrue(c.contains("--bind apn:s:nauta"))
        assertTrue(c.contains("--bind numeric:s:36801"))
        assertTrue(c.contains("--bind authtype:i:0"))
    }

    @Test fun simDetection() {
        assertTrue(SimInfo("36801", "CUBACEL").isEtecsa)
        assertFalse(SimInfo("310260", "T-Mobile").isEtecsa)
        assertFalse(SimInfo("", "").present)
    }

    @Test fun activationCode() {
        val secret = "TEST-SECRET-KEY"
        // Vectores generados con una implementación de referencia independiente (Python)
        assertEquals("6WTF-M6WG", Activation.deviceId("a1b2c3d4e5f60718"))
        assertEquals("SNC6L-32UKV", Activation.codeFor("6WTF-M6WG", secret))
        assertEquals("CYR2Y-5XPQ4", Activation.codeFor("JUP3-XMM8", secret))
        assertEquals("SHZLR-LYB4J", Activation.codeFor("6WTF-M6WG", secret, "NAUTAAUTO"))
        assertTrue(Activation.isValid(" snc6l-32ukv ", "6WTF-M6WG", secret))
        assertFalse(Activation.isValid("SNC6L-32UKV", "JUP3-XMM8", secret))
        assertFalse(Activation.isValid("SNC6L-32UKV", "6WTF-M6WG", "OTRA"))
        assertFalse(Activation.isValid("", "6WTF-M6WG", secret))
    }
}
