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
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDetalle
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.remote.AuditoriaDto
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaConsultaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.FiltroAuditoria

class AuditoriaTest {

    private val dao = FakeRegistroAuditoriaDao()
    private val api = FakeServidorApi()
    private lateinit var auth: AuthRepository
    private lateinit var consulta: AuditoriaConsultaRepository

    @Before
    fun preparar() {
        runBlocking {
            val establecimientos = FakeEstablecimientoDao()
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
            usuarios.insertar(UsuarioEntity(2, 2, "admin.hospital", HashClave.crear("Clave123!")))
            auth = AuthRepository(usuarios, establecimientos, AuditoriaRepository(dao))
            consulta = AuditoriaConsultaRepository(dao, api, establecimientos, auth)
        }
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    @Test
    fun unInicioDeSesionExitosoQuedaPermitidoConSuUsuario() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val registro = dao.registros.single()
        assertEquals(AccionAuditoria.INICIO_SESION, registro.accion)
        assertEquals(ResultadoAuditoria.PERMITIDO, registro.resultado)
        assertEquals(1, registro.idUsuario)
        assertNull(registro.idPaciente)
    }

    @Test
    fun unaClaveIncorrectaQuedaDenegadaConElUsuario() = runBlocking {
        errorDe { auth.iniciarSesion("admin.cmi", "otra") }

        val registro = dao.registros.single()
        assertEquals(ResultadoAuditoria.DENEGADO, registro.resultado)
        assertEquals(1, registro.idUsuario)
    }

    @Test
    fun unUsuarioInexistenteQuedaDenegadoSinIdPeroConElNombreEscrito() = runBlocking {
        errorDe { auth.iniciarSesion("nadie", "otra") }

        val registro = dao.registros.single()
        assertEquals(ResultadoAuditoria.DENEGADO, registro.resultado)
        assertNull(registro.idUsuario)
        assertEquals("Usuario: nadie", registro.detalle)
    }

    @Test
    fun elCmiConsultaSuRegistroLocalConLosFiltrosNormalizados() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        dao.detalles = listOf(
            RegistroAuditoriaDetalle(
                7, "2026-12-05T09:00:00", AccionAuditoria.ENVIO_REFERENCIA,
                ResultadoAuditoria.DENEGADO, "Sin autorización", "admin.cmi", "PAC-0001"
            )
        )

        val resultado = consulta.consultar(
            FiltroAuditoria(" 2026-12-05 ", " Admin.CMI ", " pac-0001 ", ResultadoAuditoria.DENEGADO)
        )

        val lista = (resultado as Resultado.Exito).datos
        assertEquals("local-7", lista.single().clave)
        assertEquals("PAC-0001", lista.single().paciente)
        assertEquals(
            listOf<Any?>(
                "2026-12-05T00:00:00", "2026-12-05T23:59:59", "admin.cmi", "PAC-0001",
                ResultadoAuditoria.DENEGADO
            ),
            dao.filtrosPedidos.single()
        )
        assertTrue(api.consultasAuditoria.isEmpty())
    }

    @Test
    fun losFiltrosVaciosNoSeAplican() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        consulta.consultar(FiltroAuditoria())

        assertEquals(listOf<Any?>(null, null, null, null, null), dao.filtrosPedidos.single())
    }

    @Test
    fun elHospitalConsultaLaAuditoriaDelServidor() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")
        api.respuestaAuditoria = Resultado.Exito(
            listOf(
                AuditoriaDto(
                    id = 3, usuario = "admin.hospital", codigoPaciente = "PAC-0002",
                    fechaHora = "2026-12-05T10:00:00", accion = AccionAuditoria.CONSULTA_RESUMEN,
                    resultado = ResultadoAuditoria.PERMITIDO
                )
            )
        )

        val resultado = consulta.consultar(FiltroAuditoria(paciente = "pac-0002"))

        assertEquals("servidor-3", (resultado as Resultado.Exito).datos.single().clave)
        assertEquals(
            listOf("http://10.0.2.2:8080", null, null, null, "PAC-0002", null),
            api.consultasAuditoria.single()
        )
        assertTrue(dao.filtrosPedidos.isEmpty())
    }

    @Test
    fun unaFechaConOtroFormatoSeRechaza() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { consulta.consultar(FiltroAuditoria(dia = "05/12/2026")) }

        assertEquals("La fecha debe tener el formato AAAA-MM-DD", error)
    }

    @Test
    fun sinSesionNoSeConsulta() = runBlocking {
        val error = errorDe { consulta.consultar(FiltroAuditoria()) }

        assertEquals("Inicie sesión para continuar", error)
    }
}
