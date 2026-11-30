package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave

class HashClaveTest {

    @Test
    fun verificaLaClaveCorrecta() {
        val almacenado = HashClave.crear("Nexo2026!")

        assertTrue(HashClave.verificar("Nexo2026!", almacenado))
    }

    @Test
    fun rechazaUnaClaveIncorrecta() {
        val almacenado = HashClave.crear("Nexo2026!")

        assertFalse(HashClave.verificar("nexo2026!", almacenado))
    }

    @Test
    fun laMismaClaveGeneraHashesDistintosPorLaSal() {
        val uno = HashClave.crear("Nexo2026!")
        val dos = HashClave.crear("Nexo2026!")

        assertNotEquals(uno, dos)
        assertTrue(HashClave.verificar("Nexo2026!", uno))
        assertTrue(HashClave.verificar("Nexo2026!", dos))
    }

    @Test
    fun noGuardaLaClaveEnTextoPlano() {
        val almacenado = HashClave.crear("Nexo2026!")

        assertFalse(almacenado.contains("Nexo2026!"))
    }

    @Test
    fun unFormatoInvalidoNoRompeYDevuelveFalso() {
        assertFalse(HashClave.verificar("x", "basura"))
        assertFalse(HashClave.verificar("x", "pbkdf2:abc:!!:!!"))
        assertFalse(HashClave.verificar("x", ""))
    }
}