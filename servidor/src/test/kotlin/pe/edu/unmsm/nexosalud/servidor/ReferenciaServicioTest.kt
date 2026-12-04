package pe.edu.unmsm.nexosalud.servidor

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import pe.edu.unmsm.nexosalud.servidor.modelo.AutorizacionRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.Recepcion
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionRequest
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import pe.edu.unmsm.nexosalud.servidor.servicio.ReferenciaServicio
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReferenciaServicioTest {

    private val servicio = ReferenciaServicio(ReferenciaRepositorio())
    private val ahora = LocalDateTime.of(2026, 11, 27, 10, 0, 0)

    private fun autorizacion(
        id: Int = 1,
        inicio: String = "2026-11-20T10:00:00",
        fin: String = "2026-12-20T10:00:00",
        estado: String = "VIGENTE"
    ) = AutorizacionRequest(id, inicio, fin, estado)

    private fun valida(autorizacion: AutorizacionRequest = autorizacion()) = ReferenciaRequest(
        idReferenciaOrigen = 1,
        origen = "CMI El Progreso",
        codigoPaciente = "PAC-0001",
        especialidad = "Cardiología",
        fecha = "2026-11-27T10:00:00",
        autorizacion = autorizacion,
        paquete = Json.parseToJsonElement(paqueteValido()).jsonObject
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

    @Test
    fun rechazaUnIdentificadorDeAutorizacionNoPositivo() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida(autorizacion(id = 0)))
        }
    }

    @Test
    fun rechazaFechasDeAutorizacionIlegibles() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida(autorizacion(fin = "mañana")))
        }
    }

    @Test
    fun rechazaUnaAutorizacionCuyoFinEsAnteriorAlInicio() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida(autorizacion(inicio = "2026-12-20T10:00:00", fin = "2026-11-20T10:00:00")))
        }
    }

    @Test
    fun rechazaUnEstadoDeAutorizacionDesconocido() {
        assertFailsWith<IllegalArgumentException> {
            servicio.validar(valida(autorizacion(estado = "INVENTADO")))
        }
    }

    @Test
    fun deniegaUnaAutorizacionVencida() = runBlocking {
        val resultado = servicio.recibir(valida(autorizacion(fin = "2026-11-26T10:00:00")), ahora)

        assertEquals(Recepcion.SinAutorizacion, resultado)
    }

    @Test
    fun deniegaUnaAutorizacionRevocada() = runBlocking {
        val resultado = servicio.recibir(valida(autorizacion(estado = "REVOCADA")), ahora)

        assertEquals(Recepcion.SinAutorizacion, resultado)
    }

    @Test
    fun rechazaRevocarSinOrigen() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            servicio.revocar(RevocacionRequest(origen = " ", idAutorizacionOrigen = 1))
        }
        Unit
    }

    @Test
    fun rechazaRevocarConUnIdentificadorNoPositivo() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            servicio.revocar(RevocacionRequest(origen = "CMI El Progreso", idAutorizacionOrigen = 0))
        }
        Unit
    }
}
