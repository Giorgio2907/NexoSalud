package pe.edu.unmsm.nexosalud.servidor

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import pe.edu.unmsm.nexosalud.servidor.servicio.ReferenciaServicio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReferenciaServicioTest {

    private val servicio = ReferenciaServicio(ReferenciaRepositorio())

    private fun valida() = ReferenciaRequest(
        idReferenciaOrigen = 1,
        origen = "CMI El Progreso",
        codigoPaciente = "PAC-0001",
        especialidad = "Cardiología",
        fecha = "2026-11-27T10:00:00",
        paquete = JsonObject(
            mapOf("resourceType" to JsonPrimitive("Bundle"), "type" to JsonPrimitive("document"))
        )
    )

    @Test
    fun normalizaElCodigoYLosTextos() {
        val resultado = servicio.validar(
            valida().copy(codigoPaciente = "  pac-0001 ", especialidad = " Cardiología ")
        )
        assertEquals("PAC-0001", resultado.codigoPaciente)
        assertEquals("Cardiología", resultado.especialidad)
    }

    @Test
    fun rechazaUnIdentificadorNoPositivo() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida().copy(idReferenciaOrigen = 0))
        }
    }

    @Test
    fun rechazaUnaFechaQueNoEsIso() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida().copy(fecha = "27/11/2026"))
        }
    }

    @Test
    fun rechazaUnaEspecialidadVacia() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida().copy(especialidad = "  "))
        }
    }
}
