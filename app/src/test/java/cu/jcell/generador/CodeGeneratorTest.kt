package cu.jcell.generador

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeGeneratorTest {
    private val secret = "TEST-SECRET-KEY"

    // Vectores generados con una implementación de referencia independiente (Python),
    // los mismos que usan las pruebas de NautaAuto y JCell APN.
    @Test fun codigosCoincidenConLaReferencia() {
        assertEquals("SHZLR-LYB4J", CodeGenerator.generate(secret, TargetApp.NAUTAAUTO, "6WTF-M6WG"))
        assertEquals("JWA8K-4PUVH", CodeGenerator.generate(secret, TargetApp.NAUTAAUTO, "JUP3-XMM8"))
        assertEquals("SNC6L-32UKV", CodeGenerator.generate(secret, TargetApp.JCELLAPN, "6WTF-M6WG"))
        assertEquals("CYR2Y-5XPQ4", CodeGenerator.generate(secret, TargetApp.JCELLAPN, "JUP3-XMM8"))
    }

    @Test fun elIdAdmiteMinusculasYSinGuion() {
        assertEquals("SHZLR-LYB4J", CodeGenerator.generate(secret, TargetApp.NAUTAAUTO, "6wtf m6wg"))
        assertTrue(CodeGenerator.isValidId("6wtf-m6wg"))
        assertEquals("6WTF-M6WG", CodeGenerator.formatId("6wtfm6wg"))
    }

    @Test fun rechazaIdsInvalidos() {
        assertFalse(CodeGenerator.isValidId(""))
        assertFalse(CodeGenerator.isValidId("6WTF-M6W"))
        assertFalse(CodeGenerator.isValidId("6WTF-M6W0")) // 0 no existe en el alfabeto
    }
}
