package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Test

class RetryTest {
    @Test fun `la espera crece y se limita a un minuto`() {
        assertEquals(listOf(30_000L, 5_000L, 10_000L, 20_000L, 40_000L, 60_000L), (0..5).map(::retryDelayMillis))
        assertEquals(60_000L, retryDelayMillis(Int.MAX_VALUE))
    }
}
