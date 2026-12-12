package cu.nauta.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeaturesTest {
    @Test fun `las cuentas nautaplus se reconocen`() {
        assertTrue(UsernameFormat.isPlus("usuario@nautaplus"))
        assertTrue(UsernameFormat.isPlus("Usuario@NautaPlus.cu"))
        assertFalse(UsernameFormat.isPlus("usuario@nauta.com.cu"))
        assertFalse(UsernameFormat.isPlus("usuario@nauta.co.cu"))
        assertFalse(UsernameFormat.isPlus(""))
    }

    @Test fun `el estado marca Plus segun la cuenta guardada`() {
        assertTrue(UiState(savedUser = "a@nautaplus").isPlus)
        assertFalse(UiState(savedUser = "a@nauta.com.cu").isPlus)
    }

    @Test fun `reconoce el aviso de tiempo o saldo agotado`() {
        assertTrue(Exhausted.isExhausted("Portal: Su tarjeta no tiene saldo disponible"))
        assertTrue(Exhausted.isExhausted("Se agotó el tiempo"))
        assertFalse(Exhausted.isExhausted("Portal: Usuario o contraseña incorrecta"))
    }

    @Test fun `la frase de voz indica la cuenta y el cambio`() {
        assertEquals(
            "La cuenta a@nauta.com.cu se quedó sin tiempo. Cambiando a la cuenta b@nauta.com.cu",
            Exhausted.phrase("a@nauta.com.cu", "b@nauta.com.cu"),
        )
        assertTrue(Exhausted.phrase("a@nautaplus", null).endsWith("No hay más cuentas disponibles"))
    }

    @Test fun `el historial va de la version mas reciente a la mas antigua y la actual esta incluida`() {
        val versions = Changelog.releases.map { it.version }
        assertEquals(versions.distinct(), versions)
        assertEquals("1.5.1", versions.first())
        assertTrue(Changelog.releases.all { it.changes.isNotEmpty() })
    }

    @Test
    fun `tiempo Plus en dias horas minutos y segundos`() {
        assertEquals("0d 00h 00m 09s", TimeFormat.formatDhms(9))
        assertEquals("1d 01h 01m 01s", TimeFormat.formatDhms(86400 + 3600 + 60 + 1))
        assertEquals("30d 00h 00m 00s", TimeFormat.formatDhms(30L * 86400))
        assertEquals("0d 00h 00m 00s", TimeFormat.formatDhms(-5))
    }
}
