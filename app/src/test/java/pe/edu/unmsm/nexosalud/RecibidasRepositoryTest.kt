package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.fhir.PaqueteFhir
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenConItems
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaDetalleResponse
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaResponse
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.RecibidasRepository

class RecibidasRepositoryTest {

    private lateinit var auth: AuthRepository
    private lateinit var establecimientos: FakeEstablecimientoDao
    private lateinit var api: FakeServidorApi
    private lateinit var repository: RecibidasRepository
    private val idHospital = 2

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
            val usuarios = FakeUsuarioDao()
            usuarios.insertar(UsuarioEntity(1, 1, "admin.cmi", HashClave.crear("Clave123!")))
            usuarios.insertar(UsuarioEntity(2, idHospital, "admin.hospital", HashClave.crear("Clave123!")))
            auth = AuthRepository(usuarios, establecimientos, AuditoriaRepository(FakeRegistroAuditoriaDao()))
            api = FakeServidorApi()
            repository = RecibidasRepository(api, establecimientos, auth)
        }
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    private fun referencia(id: Int = 3) = ReferenciaResponse(
        id = id, idReferenciaOrigen = 5, origen = "CMI El Progreso", codigoPaciente = "PAC-0001",
        especialidad = "Cardiología", fecha = "2026-11-27T10:00:00", estado = "RECIBIDA",
        fechaRecepcion = "2026-11-27T10:01:00"
    )

    private fun paqueteReal(): JsonObject = PaqueteFhir.construir(
        PacienteEntity(id = 1, codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00"),
        EstablecimientoEntity(id = 1, nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI),
        ResumenConItems(
            ResumenClinicoEntity(
                id = 1, idPaciente = 1, idEstablecimientoOrigen = 1,
                fechaGeneracion = "2026-11-27T09:00:00"
            ),
            listOf(
                ItemClinicoEntity(
                    id = 1, idResumen = 1, codigoCie10 = "I10", tipo = TipoItem.DIAGNOSTICO,
                    descripcion = "Hipertensión esencial", fechaRegistro = "2026-11-27T09:00:00"
                )
            )
        )
    )

    @Test
    fun elHospitalListaLasReferenciasConSuPropiaDireccion() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        api.respuestaListar = Resultado.Exito(listOf(referencia()))
        val resultado = repository.listar()
        assertTrue(resultado is Resultado.Exito)
        assertEquals(1, (resultado as Resultado.Exito).datos.size)
        assertEquals(listOf("http://10.0.2.2:8080"), api.listadas)
    }

    @Test
    fun elCmiNoPuedeConsultarLasReferenciasRecibidas() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val error = errorDe { repository.listar() }
        assertEquals("Solo el personal del hospital consulta las referencias recibidas", error)
        assertTrue(api.listadas.isEmpty())
    }

    @Test
    fun sinSesionNoSePuedeConsultar() = runBlocking {
        val error = errorDe { repository.listar() }
        assertEquals("Inicie sesión para continuar", error)
    }

    @Test
    fun sinDireccionConfiguradaPideConfigurarla() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        establecimientos.actualizarUrlApi(idHospital, "")
        val error = errorDe { repository.listar() }
        assertEquals("Configure la dirección del servidor del hospital", error)
    }

    @Test
    fun abrirDevuelveElResumenLeidoDelPaquete() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        api.respuestaObtener =
            Resultado.Exito(ReferenciaDetalleResponse(referencia(), paqueteReal()))
        val resultado = repository.abrir(3)
        assertTrue(resultado is Resultado.Exito)
        val detalle = (resultado as Resultado.Exito).datos
        assertEquals("PAC-0001", detalle.resumen.codigoPaciente)
        assertEquals("I10", detalle.resumen.diagnosticos.single().codigo)
        assertEquals(listOf("http://10.0.2.2:8080" to 3), api.obtenidas)
    }

    @Test
    fun unPaqueteIlegibleDevuelveError() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        api.respuestaObtener =
            Resultado.Exito(ReferenciaDetalleResponse(referencia(), JsonObject(emptyMap())))
        val resultado = repository.abrir(3)
        assertEquals(Resultado.Error("El paquete recibido no se pudo leer"), resultado)
    }

    @Test
    fun elErrorDelServidorSePropaga() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        api.respuestaObtener = Resultado.Error("Referencia no encontrada")
        val resultado = repository.abrir(99)
        assertEquals(Resultado.Error("Referencia no encontrada"), resultado)
    }

    @Test
    fun elHospitalEnviaLaContrarreferenciaSinEspaciosALaDireccionDeSuServidor() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val resultado = repository.enviarContrarreferencia(3, "  Control en 30 días por cardiología  ")

        assertTrue(resultado is Resultado.Exito)
        val (direccion, id, request) = api.contrarreferencias.single()
        assertEquals("http://10.0.2.2:8080", direccion)
        assertEquals(3, id)
        assertEquals("Control en 30 días por cardiología", request.indicaciones)
    }

    @Test
    fun indicacionesMuyCortasNoSeEnvian() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val error = errorDe { repository.enviarContrarreferencia(3, "  corto  ") }

        assertEquals("Las indicaciones deben tener entre 10 y 1000 caracteres", error)
        assertTrue(api.contrarreferencias.isEmpty())
    }

    @Test
    fun elCmiNoEnviaContrarreferencias() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { repository.enviarContrarreferencia(3, "Control en 30 días") }

        assertEquals("Solo el personal del hospital consulta las referencias recibidas", error)
        assertTrue(api.contrarreferencias.isEmpty())
    }

    @Test
    fun siLaReferenciaYaTieneContrarreferenciaSeMuestraElMensajeDelServidor() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        api.respuestaContrarreferencia = Resultado.Error("La referencia ya tiene contrarreferencia")

        val resultado = repository.enviarContrarreferencia(3, "Control en 30 días")

        assertEquals("La referencia ya tiene contrarreferencia", (resultado as Resultado.Error).mensaje)
    }
}
