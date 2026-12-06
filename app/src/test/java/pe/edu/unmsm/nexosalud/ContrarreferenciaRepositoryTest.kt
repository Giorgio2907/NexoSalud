package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.ReferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaPendienteDto
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.ContrarreferenciaRepository
import java.time.LocalDateTime

class ContrarreferenciaRepositoryTest {

    private val referencias = FakeReferenciaDao()
    private val contrarreferencias = FakeContrarreferenciaDao()
    private val establecimientos = FakeEstablecimientoDao()
    private val api = FakeServidorApi()
    private val auditoriaDao = FakeRegistroAuditoriaDao()
    private lateinit var auth: AuthRepository
    private lateinit var repository: ContrarreferenciaRepository
    private val ahora = LocalDateTime.of(2026, 12, 5, 21, 0, 0)
    private val idCmi = 1
    private val idHospital = 2
    private val idOtroHospital = 3

    @Before
    fun preparar() {
        runBlocking {
            establecimientos.insertar(EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI))
            establecimientos.insertar(
                EstablecimientoEntity(
                    nombre = "Hospital Bernales", tipo = TipoEstablecimiento.HOSPITAL,
                    urlApi = "http://bernales:8080"
                )
            )
            establecimientos.insertar(
                EstablecimientoEntity(
                    nombre = "Otro Hospital", tipo = TipoEstablecimiento.HOSPITAL,
                    urlApi = "http://otro:8080"
                )
            )
            val usuarios = FakeUsuarioDao()
            usuarios.insertar(UsuarioEntity(1, idCmi, "admin.cmi", HashClave.crear("Clave123!")))
            usuarios.insertar(UsuarioEntity(2, idHospital, "admin.hospital", HashClave.crear("Clave123!")))
            auth = AuthRepository(usuarios, establecimientos, AuditoriaRepository(FakeRegistroAuditoriaDao()))
            repository = ContrarreferenciaRepository(
                referencias, contrarreferencias, establecimientos, auth, api,
                AuditoriaRepository(auditoriaDao)
            )
        }
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    private suspend fun enviada(destino: Int = idHospital, especialidad: String = "Cardiología"): Int =
        referencias.insertar(
            ReferenciaEntity(
                idPaciente = 1, idEstablecimientoOrigen = idCmi, idEstablecimientoDestino = destino,
                especialidadSolicitada = especialidad, fecha = "2026-12-05T10:00:00",
                estado = EstadoReferencia.ENVIADA
            )
        ).toInt()

    private fun pendiente(idOrigen: Int) = ContrarreferenciaPendienteDto(
        idReferenciaOrigen = idOrigen, codigoPaciente = "PAC-0001", especialidad = "Cardiología",
        indicaciones = "Control en 30 días", fechaEnvio = "2026-12-05T12:00:00"
    )

    @Test
    fun sincronizarGuardaLaContrarreferenciaYLaReferenciaPasaAContrarreferida() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val id = enviada()
        api.pendientesPorDireccion = { if (it == "http://bernales:8080") Resultado.Exito(listOf(pendiente(id))) else Resultado.Exito(emptyList()) }

        val resumen = repository.sincronizar()

        assertEquals(1, resumen.nuevas)
        assertEquals("Control en 30 días", contrarreferencias.buscarPorReferencia(id)!!.indicaciones)
        assertEquals(EstadoReferencia.CONTRARREFERIDA, referencias.buscarPorId(id)!!.estado)
    }

    @Test
    fun sincronizarDosVecesNoDuplica() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val id = enviada()
        api.pendientesPorDireccion = { if (it == "http://bernales:8080") Resultado.Exito(listOf(pendiente(id))) else Resultado.Exito(emptyList()) }

        repository.sincronizar()
        val segunda = repository.sincronizar()

        assertEquals(0, segunda.nuevas)
        assertEquals(1, contrarreferencias.datos.value.size)
    }

    @Test
    fun ignoraRetornosDeReferenciasInexistentesODeOtroHospital() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val aOtro = enviada(destino = idOtroHospital)
        // Bernales dice tener la contrarreferencia de una referencia que se envió al otro hospital
        api.pendientesPorDireccion = {
            if (it == "http://bernales:8080") Resultado.Exito(listOf(pendiente(aOtro), pendiente(99)))
            else Resultado.Exito(emptyList())
        }

        val resumen = repository.sincronizar()

        assertEquals(0, resumen.nuevas)
        assertTrue(contrarreferencias.datos.value.isEmpty())
    }

    @Test
    fun siUnHospitalFallaLosDemasIgualSeDescargan() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val aOtro = enviada(destino = idOtroHospital)
        api.pendientesPorDireccion = {
            if (it == "http://bernales:8080") Resultado.Error("No se pudo conectar con el servidor")
            else Resultado.Exito(listOf(pendiente(aOtro)))
        }

        val resumen = repository.sincronizar()

        // supervisorScope: el fallo de Bernales no cancela la descarga del otro hospital
        assertEquals(1, resumen.nuevas)
        assertEquals(listOf("Hospital Bernales"), resumen.hospitalesConError)
    }

    @Test
    fun elHospitalNoSincronizaContrarreferencias() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val resumen = repository.sincronizar()

        assertEquals(0, resumen.nuevas)
    }

    private suspend fun conContrarreferencia(): Int {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val id = enviada()
        api.pendientesPorDireccion = { if (it == "http://bernales:8080") Resultado.Exito(listOf(pendiente(id))) else Resultado.Exito(emptyList()) }
        repository.sincronizar()
        return id
    }

    @Test
    fun confirmarAvisaAlServidorGuardaLaFechaYCierraLaReferencia() = runBlocking {
        val id = conContrarreferencia()

        val resultado = repository.confirmar(id, ahora)

        assertTrue(resultado is Resultado.Exito)
        val (direccion, request) = api.confirmaciones.single()
        assertEquals("http://bernales:8080", direccion)
        assertEquals(id, request.idReferenciaOrigen)
        assertEquals("2026-12-05T21:00:00", contrarreferencias.buscarPorReferencia(id)!!.fechaConfirmacion)
        assertEquals(EstadoReferencia.CERRADA, referencias.buscarPorId(id)!!.estado)
        assertEquals(
            AccionAuditoria.CONFIRMACION_CONTRARREFERENCIA,
            auditoriaDao.registros.single().accion
        )
    }

    @Test
    fun siElServidorNoConfirmaNoSeCambiaNadaEnElCmi() = runBlocking {
        val id = conContrarreferencia()
        api.respuestaConfirmar = Resultado.Error("No se pudo conectar con el servidor")

        val resultado = repository.confirmar(id, ahora)

        assertTrue(resultado is Resultado.Error)
        assertNull(contrarreferencias.buscarPorReferencia(id)!!.fechaConfirmacion)
        assertEquals(EstadoReferencia.CONTRARREFERIDA, referencias.buscarPorId(id)!!.estado)
        assertTrue(auditoriaDao.registros.isEmpty())
    }

    @Test
    fun noSeConfirmaDosVeces() = runBlocking {
        val id = conContrarreferencia()
        repository.confirmar(id, ahora)

        val error = errorDe { repository.confirmar(id, ahora) }

        assertEquals("La recepción ya fue confirmada", error)
        assertEquals(1, api.confirmaciones.size)
    }

    @Test
    fun sinContrarreferenciaNoHayNadaQueConfirmar() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val id = enviada()

        val error = errorDe { repository.confirmar(id, ahora) }

        assertEquals("La referencia todavía no tiene contrarreferencia", error)
    }

    @Test
    fun elHospitalNoConfirma() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val error = errorDe { repository.confirmar(1, ahora) }

        assertEquals("Solo el personal del CMI confirma contrarreferencias", error)
    }
}
