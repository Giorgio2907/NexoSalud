package pe.edu.unmsm.nexosalud

import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.AutorizacionRepository
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.ResultadoRevocacion
import java.time.LocalDateTime

class AutorizacionRepositoryTest {

    private lateinit var auth: AuthRepository
    private lateinit var repository: AutorizacionRepository
    private lateinit var establecimientos: FakeEstablecimientoDao
    private lateinit var api: FakeServidorApi
    private var idPaciente = 0
    private val idCmi = 1
    private val idHospital = 2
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
                    urlApi = "http://10.0.2.2:8080"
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

            api = FakeServidorApi()
            repository = AutorizacionRepository(
                FakeAutorizacionDao(), pacientes, establecimientos, auth, api,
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

    private suspend fun guardadas(consultaEn: LocalDateTime = ahora) =
        repository.listarPorPaciente(idPaciente) { consultaEn }.first()

    private suspend fun entrarComoCmi() = auth.iniciarSesion("admin.cmi", "Clave123!")

    @Test
    fun registraLaAutorizacionVigenteConLaDuracionElegida() = runBlocking {
        entrarComoCmi()

        repository.registrar(idPaciente, idHospital, 30, true, ahora)

        val a = guardadas().single()
        assertEquals(EstadoAutorizacion.VIGENTE, a.estado)
        assertEquals("Hospital Bernales", a.nombreHospital)
        assertEquals("2026-11-27T10:00:00", a.autorizacion.fechaInicio)
        assertEquals("2026-12-27T10:00:00", a.autorizacion.fechaFin)
        assertEquals(1, a.autorizacion.idUsuarioRegistro)
        assertEquals(idHospital, a.autorizacion.idEstablecimientoAutorizado)
    }

    @Test
    fun rechazaSinElConsentimientoDelPaciente() = runBlocking {
        entrarComoCmi()

        val error = errorDe { repository.registrar(idPaciente, idHospital, 30, false, ahora) }

        assertEquals("Confirme que el paciente otorgó su autorización", error)
        assertTrue(guardadas().isEmpty())
    }

    @Test
    fun rechazaSinHospital() = runBlocking {
        entrarComoCmi()

        val error = errorDe { repository.registrar(idPaciente, null, 30, true, ahora) }

        assertEquals("Seleccione el hospital autorizado", error)
    }

    @Test
    fun rechazaUnEstablecimientoQueNoEsHospital() = runBlocking {
        entrarComoCmi()

        val error = errorDe { repository.registrar(idPaciente, idCmi, 30, true, ahora) }

        assertEquals("El establecimiento autorizado no es un hospital", error)
    }

    @Test
    fun rechazaUnaDuracionQueNoEstaEnLaLista() = runBlocking {
        entrarComoCmi()

        val error = errorDe { repository.registrar(idPaciente, idHospital, 31, true, ahora) }
        val sinDuracion = errorDe { repository.registrar(idPaciente, idHospital, null, true, ahora) }

        assertEquals("Seleccione una duración válida", error)
        assertEquals("Seleccione una duración válida", sinDuracion)
        assertTrue(guardadas().isEmpty())
    }

    @Test
    fun rechazaUnPacienteInexistente() = runBlocking {
        entrarComoCmi()

        val error = errorDe { repository.registrar(9999, idHospital, 30, true, ahora) }

        assertEquals("El paciente no existe", error)
    }

    @Test
    fun elPersonalDelHospitalNoPuedeRegistrar() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, idHospital, 30, true, ahora) }

        assertEquals("Solo el personal del CMI registra autorizaciones", error)
        assertTrue(guardadas().isEmpty())
    }

    @Test
    fun sinSesionNoSePuedeRegistrar() = runBlocking {
        val error = errorDe { repository.registrar(idPaciente, idHospital, 30, true, ahora) }

        assertEquals("Inicie sesión para continuar", error)
    }

    @Test
    fun noPermiteDosVigentesParaElMismoHospital() = runBlocking {
        entrarComoCmi()
        repository.registrar(idPaciente, idHospital, 30, true, ahora)

        val error = errorDe {
            repository.registrar(idPaciente, idHospital, 90, true, ahora.plusDays(1))
        }

        assertEquals(
            "Ya existe una autorización vigente para este hospital; revóquela antes de registrar otra",
            error
        )
        assertEquals(1, guardadas().size)
    }

    @Test
    fun permiteOtraSiLaAnteriorYaVencioPorFechaAunqueSigaGuardadaComoVigente() = runBlocking {
        entrarComoCmi()
        repository.registrar(idPaciente, idHospital, 30, true, ahora)
        val despues = ahora.plusDays(31)

        repository.registrar(idPaciente, idHospital, 30, true, despues)

        val estados = guardadas(despues).map { it.estado }
        assertEquals(listOf(EstadoAutorizacion.VIGENTE, EstadoAutorizacion.VENCIDA), estados)
    }

    @Test
    fun permiteUnaVigenteParaCadaHospital() = runBlocking {
        entrarComoCmi()

        repository.registrar(idPaciente, idHospital, 30, true, ahora)
        repository.registrar(idPaciente, idOtroHospital, 30, true, ahora)

        assertEquals(2, guardadas().size)
    }

    @Test
    fun laListaMuestraElEstadoRealDeHoyYNoSoloElGuardado() = runBlocking {
        entrarComoCmi()
        repository.registrar(idPaciente, idHospital, 30, true, ahora)

        val vista = guardadas(ahora.plusDays(40)).single()

        assertEquals(EstadoAutorizacion.VENCIDA, vista.estado)
        assertEquals(EstadoAutorizacion.VIGENTE, vista.autorizacion.estado)
    }

    @Test
    fun revocaUnaAutorizacionVigente() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()

        repository.revocar(id, ahora.plusDays(1))

        val vista = guardadas(ahora.plusDays(1)).single()
        assertEquals(EstadoAutorizacion.REVOCADA, vista.estado)
        assertEquals(null, vista.diasRestantes)
    }

    @Test
    fun unaRevocadaNoSePuedeRevocarDeNuevo() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()
        repository.revocar(id, ahora.plusDays(1))

        val error = errorDe { repository.revocar(id, ahora.plusDays(2)) }

        assertEquals("La autorización ya fue revocada", error)
    }

    @Test
    fun unaVencidaNoSePuedeRevocarAunqueSigaGuardadaComoVigente() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 7, true, ahora).toInt()

        val error = errorDe { repository.revocar(id, ahora.plusDays(8)) }

        assertEquals("La autorización ya venció", error)
    }

    @Test
    fun rechazaRevocarUnaAutorizacionInexistente() = runBlocking {
        entrarComoCmi()

        val error = errorDe { repository.revocar(9999, ahora) }

        assertEquals("La autorización no existe", error)
    }

    @Test
    fun elPersonalDelHospitalNoPuedeRevocar() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val error = errorDe { repository.revocar(id, ahora.plusDays(1)) }

        assertEquals("Solo el personal del CMI revoca autorizaciones", error)
        assertEquals(EstadoAutorizacion.VIGENTE, guardadas(ahora.plusDays(1)).single().estado)
    }

    @Test
    fun sinSesionNoSePuedeRevocar() = runBlocking {
        val error = errorDe { repository.revocar(1, ahora) }

        assertEquals("Inicie sesión para continuar", error)
    }

    @Test
    fun elBarridoMarcaComoVencidasSoloLasQueYaPasaronSuFechaFin() = runBlocking {
        entrarComoCmi()
        repository.registrar(idPaciente, idHospital, 7, true, ahora)
        repository.registrar(idPaciente, idOtroHospital, 90, true, ahora)

        val cambiadas = repository.vencerCaducadas(ahora.plusDays(10))

        assertEquals(1, cambiadas)
        val guardado = guardadas(ahora.plusDays(10))
            .associate { it.nombreHospital to it.autorizacion.estado }
        assertEquals(EstadoAutorizacion.VENCIDA, guardado["Hospital Bernales"])
        assertEquals(EstadoAutorizacion.VIGENTE, guardado["Otro Hospital"])
    }

    @Test
    fun despuesDeRevocarSePuedeRegistrarUnaNueva() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()
        repository.revocar(id, ahora.plusDays(1))

        repository.registrar(idPaciente, idHospital, 30, true, ahora.plusDays(2))

        val estados = guardadas(ahora.plusDays(2)).map { it.estado }
        assertEquals(listOf(EstadoAutorizacion.VIGENTE, EstadoAutorizacion.REVOCADA), estados)
    }

    @Test
    fun laVistaIncluyeLosDiasRestantes() = runBlocking {
        entrarComoCmi()
        repository.registrar(idPaciente, idHospital, 30, true, ahora)

        val vista = guardadas(ahora.plusDays(10)).single()

        assertEquals(20L, vista.diasRestantes)
    }

    @Test
    fun revocarAvisaAlHospitalConElOrigenYElIdDeLaAutorizacion() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()

        val resultado = repository.revocar(id, ahora.plusDays(1))

        assertEquals(ResultadoRevocacion.Completa, resultado)
        val (direccion, request) = api.revocadas.single()
        assertEquals("http://10.0.2.2:8080", direccion)
        assertEquals("CMI El Progreso", request.origen)
        assertEquals(id, request.idAutorizacionOrigen)
    }

    @Test
    fun siNoSePuedeAvisarAlHospitalLaRevocacionLocalSeMantieneYSeInforma() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()
        api.respuestaRevocar = Resultado.Error("No se pudo conectar con el servidor")

        val resultado = repository.revocar(id, ahora.plusDays(1))

        assertEquals(
            ResultadoRevocacion.SoloLocal("No se pudo conectar con el servidor"),
            resultado
        )
        assertEquals(EstadoAutorizacion.REVOCADA, guardadas(ahora.plusDays(1)).single().estado)
    }

    @Test
    fun sinDireccionDelHospitalLaRevocacionQuedaPendiente() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()
        establecimientos.actualizarUrlApi(idHospital, "")

        val resultado = repository.revocar(id, ahora.plusDays(1))

        assertEquals(
            ResultadoRevocacion.SoloLocal("El hospital no tiene dirección configurada"),
            resultado
        )
        assertTrue(api.revocadas.isEmpty())
    }

    @Test
    fun reintentaAvisarSoloLasRevocadasQueTodaviaRigen() = runBlocking {
        entrarComoCmi()
        val corta = repository.registrar(idPaciente, idHospital, 7, true, ahora).toInt()
        val larga = repository.registrar(idPaciente, idOtroHospital, 90, true, ahora).toInt()
        repository.revocar(corta, ahora.plusDays(1))
        repository.revocar(larga, ahora.plusDays(1))
        api.revocadas.clear()

        // A los 10 días la corta ya venció por fecha: no hace falta avisarla
        val avisadas = repository.avisarRevocacionesPendientes(ahora.plusDays(10))

        assertEquals(1, avisadas)
        assertEquals(larga, api.revocadas.single().second.idAutorizacionOrigen)
    }

    @Test
    fun elReintentoSeDetieneEnElPrimerFallo() = runBlocking {
        entrarComoCmi()
        val uno = repository.registrar(idPaciente, idHospital, 90, true, ahora).toInt()
        val dos = repository.registrar(idPaciente, idOtroHospital, 90, true, ahora).toInt()
        repository.revocar(uno, ahora.plusDays(1))
        repository.revocar(dos, ahora.plusDays(1))
        api.revocadas.clear()
        api.respuestaRevocar = Resultado.Error("No se pudo conectar con el servidor")

        val avisadas = repository.avisarRevocacionesPendientes(ahora.plusDays(2))

        assertEquals(0, avisadas)
        assertEquals(1, api.revocadas.size)
    }

    @Test
    fun elPersonalDelHospitalNoReintentaAvisos() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 90, true, ahora).toInt()
        repository.revocar(id, ahora.plusDays(1))
        api.revocadas.clear()
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val avisadas = repository.avisarRevocacionesPendientes(ahora.plusDays(2))

        assertEquals(0, avisadas)
        assertTrue(api.revocadas.isEmpty())
    }

    @Test
    fun registrarYRevocarQuedanEnLaAuditoriaConSuFecha() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()

        repository.revocar(id, ahora.plusDays(1))

        val registro = auditoriaDao.registros.single {
            it.accion == AccionAuditoria.REGISTRO_AUTORIZACION
        }
        assertEquals(idPaciente, registro.idPaciente)
        val revocacion = auditoriaDao.registros.single {
            it.accion == AccionAuditoria.REVOCACION_AUTORIZACION
        }
        assertEquals(ResultadoAuditoria.PERMITIDO, revocacion.resultado)
        // La fecha de la revocación, que el ERD no guarda en la autorización
        assertEquals("2026-11-28T10:00:00", revocacion.fechaHora)
        assertEquals("Autorización $id", revocacion.detalle)
    }

    @Test
    fun unaRevocacionRechazadaNoQuedaComoPermitida() = runBlocking {
        entrarComoCmi()
        val id = repository.registrar(idPaciente, idHospital, 30, true, ahora).toInt()
        repository.revocar(id, ahora.plusDays(1))

        errorDe { repository.revocar(id, ahora.plusDays(2)) }

        assertEquals(
            1,
            auditoriaDao.registros.count { it.accion == AccionAuditoria.REVOCACION_AUTORIZACION }
        )
    }
}
