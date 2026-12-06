package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.local.EscenarioMedicion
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

    @Test
    fun laLineaBaseNoInventaDatos() {
        val base = DatosIniciales.lineaBase(1)

        assertEquals(EscenarioMedicion.LINEA_BASE, base.escenario)
        // Los tres valores publicados en el informe
        assertEquals(16.9, base.pctReferenciasIncompletas!!, 0.0)
        assertEquals(8.4, base.pctNoPertinentes!!, 0.0)
        assertEquals(0.06, base.contrarreferenciasPor100!!, 0.0)
        // Los cuatro "sin dato" son nulos, no cero
        assertNull(base.pctAccesosAutorizados)
        assertNull(base.pctExamenesRepetidos)
        assertNull(base.pasosRegistro)
        assertNull(base.tiempoRegistroMin)
        assertTrue(base.fuente.contains("referencial"))
    }
}