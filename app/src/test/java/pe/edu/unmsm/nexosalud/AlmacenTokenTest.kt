package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.remote.AlmacenToken
import pe.edu.unmsm.nexosalud.data.remote.TokenServidor

class AlmacenTokenTest {

    private val ejemplo = TokenServidor("t", expiraEnEpoch = 1_000, usuario = "u", rol = "CMI")

    @Test
    fun devuelveElTokenMientrasNoVence() {
        val almacen = AlmacenToken().apply { guardar(ejemplo) }

        assertEquals("t", almacen.vigente(500))
    }

    @Test
    fun noDevuelveUnTokenQueVenceEnSegundos() {
        val almacen = AlmacenToken().apply { guardar(ejemplo) }

        // El margen de 5 segundos evita enviar un token al límite
        assertEquals("t", almacen.vigente(994))
        assertNull(almacen.vigente(995))
        assertNull(almacen.vigente(1_000))
    }

    @Test
    fun limpiarOlvidaElToken() {
        val almacen = AlmacenToken().apply { guardar(ejemplo) }

        almacen.limpiar()

        assertNull(almacen.actual())
        assertNull(almacen.vigente(0))
    }
}
