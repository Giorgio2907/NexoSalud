package pe.edu.unmsm.nexosalud.servidor

import pe.edu.unmsm.nexosalud.servidor.seguridad.HashClave
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HashClaveTest {

    @Test
    fun verificaLaClaveCorrectaYRechazaUnaIncorrecta() {
        val almacenado = HashClave.crear("Nexo2026!", 1_000)

        assertTrue(HashClave.verificar("Nexo2026!", almacenado))
        assertFalse(HashClave.verificar("nexo2026!", almacenado))
    }

    @Test
    fun laMismaClaveGeneraHashesDistintosPorLaSal() {
        assertNotEquals(HashClave.crear("Nexo2026!", 1_000), HashClave.crear("Nexo2026!", 1_000))
    }

    @Test
    fun noGuardaLaClaveEnTextoPlano() {
        assertFalse(HashClave.crear("Nexo2026!", 1_000).contains("Nexo2026!"))
    }

    @Test
    fun unFormatoInvalidoDevuelveFalsoSinLanzarErrores() {
        assertFalse(HashClave.verificar("x", "basura"))
        assertFalse(HashClave.verificar("x", "pbkdf2:abc:!!:!!"))
        assertFalse(HashClave.verificar("x", "pbkdf2:0:AA==:AA=="))
    }
}
