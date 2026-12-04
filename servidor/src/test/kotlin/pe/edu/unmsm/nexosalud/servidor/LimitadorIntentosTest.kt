package pe.edu.unmsm.nexosalud.servidor

import pe.edu.unmsm.nexosalud.servidor.seguridad.LimitadorIntentos
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LimitadorIntentosTest {

    private var ahora = Instant.parse("2026-11-27T10:00:00Z")
    private val limitador = LimitadorIntentos(reloj = { ahora })

    private fun fallar(clave: String, veces: Int) = repeat(veces) { limitador.registrarFallo(clave) }

    @Test
    fun bloqueaTrasCincoFallosSeguidos() {
        fallar("admin", 4)
        assertEquals(0, limitador.segundosBloqueado("admin"))

        limitador.registrarFallo("admin")

        assertTrue(limitador.segundosBloqueado("admin") in 1..300)
    }

    @Test
    fun seLiberaCuandoPasaElTiempoDeBloqueo() {
        fallar("admin", 5)

        ahora = ahora.plusSeconds(301)

        assertEquals(0, limitador.segundosBloqueado("admin"))
    }

    @Test
    fun unExitoReiniciaElContador() {
        fallar("admin", 4)
        limitador.registrarExito("admin")

        fallar("admin", 4)

        assertEquals(0, limitador.segundosBloqueado("admin"))
    }

    @Test
    fun cadaUsuarioTieneSuPropioContador() {
        fallar("admin", 5)

        assertEquals(0, limitador.segundosBloqueado("otro"))
    }

    @Test
    fun losFallosFueraDeLaVentanaNoSuman() {
        fallar("admin", 4)
        ahora = ahora.plusSeconds(301)

        limitador.registrarFallo("admin")

        assertEquals(0, limitador.segundosBloqueado("admin"))
    }
}
