package cu.nauta.auto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationTest {
    @Test fun `acepta la clave sin importar mayusculas ni espacios`() {
        assertTrue(Activation.isValid("A900919D"))
        assertTrue(Activation.isValid("  a900919d "))
    }

    @Test fun `rechaza claves incorrectas`() {
        assertFalse(Activation.isValid(""))
        assertFalse(Activation.isValid("A900919E"))
    }
}
