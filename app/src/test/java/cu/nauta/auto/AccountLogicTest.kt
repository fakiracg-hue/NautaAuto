package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountLogicTest {
    private val names = listOf("a@nauta.com.cu", "b@nauta.com.cu", "c@nauta.com.cu")

    @Test fun nextSkipsFailedAccounts() {
        assertEquals(1, AccountRotation.nextIndex(names, 0, setOf("a@nauta.com.cu")))
        assertEquals(2, AccountRotation.nextIndex(names, 0, setOf("a@nauta.com.cu", "b@nauta.com.cu")))
    }

    @Test fun nextWrapsAround() {
        assertEquals(0, AccountRotation.nextIndex(names, 2, setOf("c@nauta.com.cu")))
    }

    @Test fun nullWhenAllFailedOrSingle() {
        assertNull(AccountRotation.nextIndex(names, 1, names.toSet()))
        assertNull(AccountRotation.nextIndex(listOf("a@nauta.com.cu"), 0, setOf("a@nauta.com.cu")))
        assertNull(AccountRotation.nextIndex(emptyList(), 0, emptySet()))
    }

    @Test fun warnsOnceUnderThreshold() {
        val logic = LowTimeLogic()
        assertFalse(logic.check(1200, 10))
        assertTrue(logic.check(599, 10))
        assertFalse(logic.check(300, 10)) // ya avisó
    }

    @Test fun rearmsWhenTimeGoesUp() {
        val logic = LowTimeLogic()
        assertTrue(logic.check(100, 10))
        assertFalse(logic.check(7200, 10)) // recarga
        assertTrue(logic.check(500, 10))
    }

    @Test fun disabledOrUnknown() {
        val logic = LowTimeLogic()
        assertFalse(logic.check(10, 0))
        assertFalse(logic.check(null, 10))
    }

    @Test fun usernameFormats() {
        assertTrue(UsernameFormat.isValid("prueba@nauta.com.cu"))
        assertTrue(UsernameFormat.isValid("prueba@nauta.co.cu"))
        assertTrue(UsernameFormat.isValid("prueba@nautaplus"))
        assertFalse(UsernameFormat.isValid("prueba@nauta"))
        assertFalse(UsernameFormat.isValid("prueba@gmail.com"))
        assertFalse(UsernameFormat.isValid("@nautaplus"))
        assertFalse(UsernameFormat.isValid("pru eba@nautaplus"))
    }
}
