package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeFormatTest {
    @Test fun `convierte en ambos sentidos`() {
        assertEquals(5400L, TimeFormat.parse("01:30:00"))
        assertEquals("01:30:00", TimeFormat.format(5400))
        assertEquals("100:00:05", TimeFormat.format(360005))
    }

    @Test fun `datos invalidos y negativos`() {
        assertNull(TimeFormat.parse("abc"))
        assertEquals("00:00:00", TimeFormat.format(-5))
    }
}
