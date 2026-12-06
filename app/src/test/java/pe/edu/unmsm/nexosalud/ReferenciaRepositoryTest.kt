package pe.edu.unmsm.nexosalud

import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.remote.ConfirmacionResponse
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.ReferenciaRepository
import pe.edu.unmsm.nexosalud.data.repository.ReglasAutorizacion
import pe.edu.unmsm.nexosalud.data.repository.ResumenRepository
import java.time.LocalDateTime

class ReferenciaRepositoryTest {

    private lateinit var auth: AuthRepository
    private lateinit var resumenes: ResumenRepository
    private lateinit var repository: ReferenciaRepository
    private lateinit var establecimientos: FakeEstablecimientoDao
    private lateinit var api: FakeServidorApi
    private var idPaciente = 0
    private val idCmi = 1
    private val idHospital = 2
    private lateinit var autorizaciones: FakeAutorizacionDao
    private val idOtroHospital = 3
    private val ahora = LocalDateTime.of(2026, 11, 27, 10, 0, 0)
    private val auditoriaDao = FakeRegistroAuditoriaDao()

    @Before
    fun preparar() {
        runBlocking {
            establecimientos = FakeEstablecimientoDao()
            establecimientos.insertar(
                EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)
            )
            establecimientos.insertar(
                EstablecimientoEntity(
                    nombre = "Hospital Bernales",
                    tipo = TipoEstablecimiento.HOSPITAL,
                    urlApi = "http://10.0.2.2:8080"
                )
            )
            establecimientos.insertar(
                EstablecimientoEntity(
                    nombre = "Otro Hospital",
                    tipo = TipoEstablecimiento.HOSPITAL,
                    urlApi = "http://10.0.2.2:8081"
                )
            )

            val usuarios = FakeUsuarioDao()
            usuarios.insertar(UsuarioEntity(1, idCmi, "admin.cmi", HashClave.crear("Clave123!")))
            usuarios.insertar(UsuarioEntity(2, idHospital, "admin.hospital", HashClave.crear("Clave123!")))
            auth = AuthRepository(usuarios, establecimientos, AuditoriaRepository(FakeRegistroAuditoriaDao()))

            val pacientes = FakePacienteDao()
            idPaciente = pacientes.insertar(
                PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
            ).toInt()

            val catalogo = FakeDiagnosticoCie10Dao(
                listOf(
                    DiagnosticoCie10Entity("J00", "Rinofaringitis aguda", noPertinente = true),
                    DiagnosticoCie10Entity("I10", "Hipertensión esencial")
                )
            )
            val resumenDao = FakeResumenClinicoDao()
            resumenes = ResumenRepository(resumenDao, catalogo, pacientes, auth)
            api = FakeServidorApi()
            autorizaciones = FakeAutorizacionDao()
            repository = ReferenciaRepository(
                FakeReferenciaDao(), resumenDao, catalogo, pacientes, establecimientos,
                auth, api, autorizaciones, AuditoriaRepository(auditoriaDao)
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

    private suspend fun conResumen(codigoCie10: String) {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        resumenes.registrar(idPaciente, codigoCie10, emptyList())
    }

    private suspend fun guardadas() = repository.listarPorPaciente(idPaciente).first()

    @Test
    fun registraLaReferenciaConOrigenDeLaSesionYEstadoRegistrada() = runBlocking {
        conResumen("I10")

        repository.registrar(idPaciente, idHospital, "Cardiología", false)

        val r = guardadas()[0].referencia
        assertEquals(EstadoReferencia.REGISTRADA, r.estado)
        assertEquals(idCmi, r.idEstablecimientoOrigen)
        assertEquals(idHospital, r.idEstablecimientoDestino)
        assertEquals("Cardiología", r.especialidadSolicitada)
    }

    @Test
    fun rechazaSiElPacienteNoTieneResumenClinico() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, idHospital, "Cardiología", false) }

        assertEquals("Registre primero un resumen clínico para este paciente", error)
        assertTrue(guardadas().isEmpty())
    }

    @Test
    fun rechazaSinDestino() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, null, "Cardiología", false) }

        assertEquals("Seleccione el hospital de destino", error)
    }

    @Test
    fun rechazaUnDestinoQueNoEsHospital() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, idCmi, "Cardiología", false) }

        assertEquals("El destino no es un hospital válido", error)
    }

    @Test
    fun rechazaUnaEspecialidadVaciaOQueNoEstaEnLaLista() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val sinEspecialidad = errorDe { repository.registrar(idPaciente, idHospital, null, false) }
        val inventada = errorDe { repository.registrar(idPaciente, idHospital, "Astrología", false) }

        assertEquals("Seleccione la especialidad solicitada", sinEspecialidad)
        assertEquals("Seleccione la especialidad solicitada", inventada)
    }

    @Test
    fun elPersonalDelHospitalNoPuedeRegistrar() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, idHospital, "Cardiología", false) }

        assertEquals("Solo el personal del CMI registra referencias", error)
    }

    @Test
    fun sinSesionNoSePuedeRegistrar() = runBlocking {
        val error = errorDe { repository.registrar(idPaciente, idHospital, "Cardiología", false) }

        assertEquals("Inicie sesión para continuar", error)
    }

    @Test
    fun conAlertaDePertinenciaExigeConfirmar() = runBlocking {
        conResumen("J00")

        val sinConfirmar = errorDe {
            repository.registrar(idPaciente, idHospital, "Medicina interna", false)
        }
        assertEquals(
            "El resumen tiene alerta de pertinencia: confirme que mantiene la referencia",
            sinConfirmar
        )
        assertTrue(guardadas().isEmpty())

        repository.registrar(idPaciente, idHospital, "Medicina interna", true)
        assertEquals(1, guardadas().size)
    }

    @Test
    fun sinAlertaNoHaceFaltaConfirmar() = runBlocking {
        conResumen("I10")

        repository.registrar(idPaciente, idHospital, "Cardiología", false)

        assertEquals(1, guardadas().size)
    }

    @Test
    fun rechazaUnaReferenciaActivaDuplicada() = runBlocking {
        conResumen("I10")
        repository.registrar(idPaciente, idHospital, "Cardiología", false)

        val error = errorDe { repository.registrar(idPaciente, idHospital, "Cardiología", false) }

        assertEquals("Ya hay una referencia activa de este paciente a esa especialidad", error)
        assertEquals(1, guardadas().size)
    }

    @Test
    fun laListaIncluyeElNombreDelHospitalDestino() = runBlocking {
        conResumen("I10")
        repository.registrar(idPaciente, idHospital, "Cardiología", false)

        assertEquals("Hospital Bernales", guardadas()[0].nombreDestino)
    }

    @Test
    fun armaElPaqueteFhirDeLaReferencia() = runBlocking {
        conResumen("I10")
        val id = repository.registrar(idPaciente, idHospital, "Cardiología", false).toInt()
        val paquete = repository.paquetePara(id)
        assertEquals("Bundle", paquete["resourceType"]!!.jsonPrimitive.content)
        assertEquals("document", paquete["type"]!!.jsonPrimitive.content)
    }

    @Test
    fun noArmaElPaqueteDeUnaReferenciaInexistente() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val error = errorDe { repository.paquetePara(999) }
        assertEquals("La referencia no existe", error)
    }

    @Test
    fun elPersonalDelHospitalNoPuedeArmarElPaquete() = runBlocking {
        conResumen("I10")
        val id = repository.registrar(idPaciente, idHospital, "Cardiología", false).toInt()
        auth.iniciarSesion("admin.hospital", "Clave123!")
        val error = errorDe { repository.paquetePara(id) }
        assertEquals("Solo el personal del CMI arma paquetes clínicos", error)
    }

    private suspend fun autorizar(
        hospital: Int = idHospital,
        estado: String = EstadoAutorizacion.VIGENTE,
        dias: Int = 30
    ): Int = autorizaciones.insertar(
        AutorizacionEntity(
            idPaciente = idPaciente,
            idEstablecimientoAutorizado = hospital,
            idUsuarioRegistro = 1,
            fechaInicio = ReglasAutorizacion.aIso(ahora),
            fechaFin = ReglasAutorizacion.aIso(ReglasAutorizacion.fechaFin(ahora, dias)),
            estado = estado
        )
    ).toInt()

    private suspend fun referenciaSinAutorizacion(): Int {
        conResumen("I10")
        return repository.registrar(idPaciente, idHospital, "Cardiología", false).toInt()
    }

    private suspend fun referenciaRegistrada(): Int {
        val id = referenciaSinAutorizacion()
        autorizar()
        return id
    }

    @Test
    fun enviaLaReferenciaYLaMarcaComoEnviada() = runBlocking {
        val id = referenciaRegistrada()
        val resultado = repository.enviar(id, ahora)
        assertTrue(resultado is Resultado.Exito)
        assertEquals(EstadoReferencia.ENVIADA, guardadas()[0].referencia.estado)
        val (direccion, request) = api.recibidas.single()
        assertEquals("http://10.0.2.2:8080", direccion)
        assertEquals("CMI El Progreso", request.origen)
        assertEquals(id, request.idReferenciaOrigen)
        assertEquals("PAC-0001", request.codigoPaciente)
        assertEquals("Cardiología", request.especialidad)
    }

    @Test
    fun siElServidorRechazaLaReferenciaSigueRegistrada() = runBlocking {
        val id = referenciaRegistrada()
        api.respuesta = Resultado.Error("No se pudo conectar con el servidor")
        val resultado = repository.enviar(id, ahora)
        assertEquals(Resultado.Error("No se pudo conectar con el servidor"), resultado)
        assertEquals(EstadoReferencia.REGISTRADA, guardadas()[0].referencia.estado)
    }

    @Test
    fun noReenviaUnaReferenciaYaEnviada() = runBlocking {
        val id = referenciaRegistrada()
        repository.enviar(id, ahora)
        val error = errorDe { repository.enviar(id, ahora) }
        assertEquals("La referencia ya fue enviada", error)
        assertEquals(1, api.recibidas.size)
    }

    @Test
    fun elPersonalDelHospitalNoPuedeEnviar() = runBlocking {
        val id = referenciaRegistrada()
        auth.iniciarSesion("admin.hospital", "Clave123!")
        val error = errorDe { repository.enviar(id, ahora) }
        assertEquals("Solo el personal del CMI envía referencias", error)
        assertTrue(api.recibidas.isEmpty())
    }

    @Test
    fun noEnviaSiElHospitalNoTieneDireccion() = runBlocking {
        val id = referenciaRegistrada()
        establecimientos.actualizarUrlApi(idHospital, "")
        val error = errorDe { repository.enviar(id, ahora) }
        assertEquals("Configure la dirección del hospital antes de enviar", error)
        assertTrue(api.recibidas.isEmpty())
    }

    @Test
    fun guardaLaDireccionSinEspaciosNiBarraFinal() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        repository.guardarDireccion(idHospital, "  http://192.168.1.10:8080/  ")
        assertEquals("http://192.168.1.10:8080", establecimientos.buscarPorId(idHospital)?.urlApi)
    }

    @Test
    fun rechazaUnaDireccionSinHttp() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val error = errorDe { repository.guardarDireccion(idHospital, "192.168.1.10:8080") }
        assertEquals("La dirección debe comenzar con http:// o https://", error)
    }

    @Test
    fun rechazaHttpEnReleaseYLoAceptaEnDebug() {
        // M5: en release solo HTTPS
        val error = try {
            ReferenciaRepository.normalizarDireccion("http://10.0.2.2:8080", permitirHttp = false)
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }
        assertEquals(ReferenciaRepository.SOLO_HTTPS, error)
        assertEquals(
            "https://nexo-salud.onrender.com",
            ReferenciaRepository.normalizarDireccion(" https://nexo-salud.onrender.com/ ", permitirHttp = false)
        )
        // En debug se mantiene HTTP para el servidor local
        assertEquals(
            "http://10.0.2.2:8080",
            ReferenciaRepository.normalizarDireccion("http://10.0.2.2:8080/", permitirHttp = true)
        )
    }

    @Test
    fun probarLaConexionUsaLaDireccionNormalizada() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        repository.probarConexion("http://192.168.1.10:8080/")
        assertEquals(listOf("http://192.168.1.10:8080"), api.probadas)
    }

    @Test
    fun unReintentoLlevaLaMismaClaveYLosMismosDatos() = runBlocking {
        val id = referenciaRegistrada()
        api.respuesta = Resultado.Error("No se pudo conectar con el servidor")
        repository.enviar(id, ahora)
        api.respuesta = Resultado.Exito(ConfirmacionResponse(1, id, "Referencia recibida"))
        repository.enviar(id, ahora)
        val (primero, segundo) = api.recibidas.map { it.second }
        assertEquals(primero.idReferenciaOrigen, segundo.idReferenciaOrigen)
        assertEquals(primero.origen, segundo.origen)
        assertEquals(primero.fecha, segundo.fecha)
        assertEquals(EstadoReferencia.ENVIADA, guardadas()[0].referencia.estado)
    }

    @Test
    fun noEnviaSinUnaAutorizacionVigenteYNoLlamaAlServidor() = runBlocking {
        val id = referenciaSinAutorizacion()

        val error = errorDe { repository.enviar(id, ahora) }

        assertEquals("El paciente no tiene una autorización vigente para este hospital", error)
        assertTrue(api.recibidas.isEmpty())
        assertEquals(EstadoReferencia.REGISTRADA, guardadas()[0].referencia.estado)
    }

    @Test
    fun noEnviaConUnaAutorizacionRevocada() = runBlocking {
        val id = referenciaSinAutorizacion()
        autorizar(estado = EstadoAutorizacion.REVOCADA)

        val error = errorDe { repository.enviar(id, ahora) }

        assertEquals(ReferenciaRepository.SIN_AUTORIZACION, error)
        assertTrue(api.recibidas.isEmpty())
    }

    @Test
    fun noEnviaSiLaAutorizacionVencioPorFechaAunqueSigaGuardadaComoVigente() = runBlocking {
        val id = referenciaRegistrada()

        val error = errorDe { repository.enviar(id, ahora.plusDays(31)) }

        assertEquals(ReferenciaRepository.SIN_AUTORIZACION, error)
        assertTrue(api.recibidas.isEmpty())
    }

    @Test
    fun enviaSiLaAutorizacionTodaviaRigeEnSuFechaFinExacta() = runBlocking {
        val id = referenciaRegistrada()

        val resultado = repository.enviar(id, ahora.plusDays(30))

        assertTrue(resultado is Resultado.Exito)
    }

    @Test
    fun laAutorizacionDeOtroHospitalNoSirve() = runBlocking {
        val id = referenciaSinAutorizacion()
        autorizar(hospital = idOtroHospital)

        val error = errorDe { repository.enviar(id, ahora) }

        assertEquals(ReferenciaRepository.SIN_AUTORIZACION, error)
        assertTrue(api.recibidas.isEmpty())
    }

    @Test
    fun laAutorizacionViajaConLaReferencia() = runBlocking {
        val id = referenciaSinAutorizacion()
        val idAutorizacion = autorizar(dias = 90)

        repository.enviar(id, ahora)

        val autorizacion = api.recibidas.single().second.autorizacion
        assertEquals(idAutorizacion, autorizacion.idAutorizacionOrigen)
        assertEquals("2026-11-27T10:00:00", autorizacion.fechaInicio)
        assertEquals("2027-02-25T10:00:00", autorizacion.fechaFin)
        assertEquals(EstadoAutorizacion.VIGENTE, autorizacion.estado)
    }

    private fun auditados(accion: String) = auditoriaDao.registros.filter { it.accion == accion }

    @Test
    fun unEnvioSinAutorizacionQuedaRegistradoComoDenegado() = runBlocking {
        val id = referenciaSinAutorizacion()

        errorDe { repository.enviar(id, ahora) }

        val registro = auditados(AccionAuditoria.ENVIO_REFERENCIA).single()
        assertEquals(ResultadoAuditoria.DENEGADO, registro.resultado)
        assertEquals(idPaciente, registro.idPaciente)
        assertEquals(1, registro.idUsuario)
        assertEquals("2026-11-27T10:00:00", registro.fechaHora)
    }

    @Test
    fun unEnvioConfirmadoQuedaRegistradoComoPermitido() = runBlocking {
        val id = referenciaRegistrada()

        repository.enviar(id, ahora)

        val registro = auditados(AccionAuditoria.ENVIO_REFERENCIA).single()
        assertEquals(ResultadoAuditoria.PERMITIDO, registro.resultado)
    }

    @Test
    fun unRechazoDelServidorQuedaRegistradoPeroUnFalloDeConexionNo() = runBlocking {
        val id = referenciaRegistrada()
        api.respuesta = Resultado.Error("No se pudo conectar con el servidor")
        repository.enviar(id, ahora)
        assertTrue(auditados(AccionAuditoria.ENVIO_REFERENCIA).isEmpty())

        api.respuesta = Resultado.Error("La autorización del paciente no está vigente", denegado = true)
        repository.enviar(id, ahora)

        val registro = auditados(AccionAuditoria.ENVIO_REFERENCIA).single()
        assertEquals(ResultadoAuditoria.DENEGADO, registro.resultado)
        assertEquals("La autorización del paciente no está vigente", registro.detalle)
    }

    @Test
    fun mantenerLaReferenciaPeseALaAlertaQuedaRegistrado() = runBlocking {
        conResumen("J00")

        repository.registrar(idPaciente, idHospital, "Medicina interna", true)

        val registro = auditados(AccionAuditoria.DECISION_PERTINENCIA).single()
        assertEquals(idPaciente, registro.idPaciente)
        assertTrue(registro.detalle!!.contains("J00"))
    }

    @Test
    fun sinAlertaNoSeRegistraDecisionDePertinencia() = runBlocking {
        conResumen("I10")

        repository.registrar(idPaciente, idHospital, "Cardiología", false)

        assertTrue(auditados(AccionAuditoria.DECISION_PERTINENCIA).isEmpty())
    }
}
