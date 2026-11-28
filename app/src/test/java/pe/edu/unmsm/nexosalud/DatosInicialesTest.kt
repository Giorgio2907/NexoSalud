package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.seed.DatosIniciales

class DatosInicialesTest {

    @Test
    fun hayDosEstablecimientosCmiYHospital() {
        val tipos = DatosIniciales.establecimientos.map { it.tipo }.sorted()

        assertEquals(listOf("CMI", "HOSPITAL"), tipos)
    }

    @Test
    fun loscodigosCie10NoSeRepiten() {
        val codigos = DatosIniciales.diagnosticos.map { it.codigo }

        assertEquals(codigos.size, codigos.toSet().size)
    }

    @Test
    fun hayTreintaDiagnosticosYCincoNoPertinentes() {
        assertEquals(30, DatosIniciales.diagnosticos.size)
        assertEquals(5, DatosIniciales.diagnosticos.count { it.noPertinente })
    }

    @Test
    fun losCodigosDePacienteCumplenLaRegla() {
        val regla = Regex("^[A-Z0-9-]{4,20}$")

        assertTrue(DatosIniciales.pacientes.all { regla.matches(it.codigoAnonimo) })
        assertEquals(5, DatosIniciales.pacientes.size)
    }
}