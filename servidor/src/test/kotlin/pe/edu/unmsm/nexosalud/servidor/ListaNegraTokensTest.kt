package pe.edu.unmsm.nexosalud.servidor

import pe.edu.unmsm.nexosalud.servidor.seguridad.ListaNegraTokens
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListaNegraTokensTest {

    private val futuro get() = Instant.now().epochSecond + 1_800

    @Test
    fun unTokenRevocadoSeReconoce() {
        val lista = ListaNegraTokens()

        lista.revocar("abc", futuro)

        assertTrue(lista.estaRevocado("abc"))
        assertFalse(lista.estaRevocado("otro"))
    }

    @Test
    fun losTokensQueYaVencieronSeOlvidan() {
        val lista = ListaNegraTokens()
        lista.revocar("viejo", Instant.now().epochSecond - 10)

        lista.revocar("nuevo", futuro)

        assertFalse(lista.estaRevocado("viejo"))
        assertTrue(lista.estaRevocado("nuevo"))
    }
}
