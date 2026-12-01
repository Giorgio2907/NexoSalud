package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.ReferenciaRepository
import pe.edu.unmsm.nexosalud.data.repository.ResumenRepository

class ReferenciaRepositoryTest {

    private lateinit var auth: AuthRepository
    private lateinit var resumenes: ResumenRepository
    private lateinit var repository: ReferenciaRepository
    private var idPaciente = 0
    private val idCmi = 1
    private val idHospital = 2

    @Before
    fun preparar() {
        runBlocking {
            val establecimientos = FakeEstablecimientoDao()
            establecimientos.insertar(
                EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)
            )
            establecimientos.insertar(
                EstablecimientoEntity(nombre = "Hospital Bernales", tipo = TipoEstablecimiento.HOSPITAL)
            )

            val usuarios = FakeUsuarioDao()
            usuarios.insertar(UsuarioEntity(1, idCmi, "admin.cmi", HashClave.crear("Clave123!")))
            usuarios.insertar(UsuarioEntity(2, idHospital, "admin.hospital", HashClave.crear("Clave123!")))
            auth = AuthRepository(usuarios, establecimientos)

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
            repository = ReferenciaRepository(
                FakeReferenciaDao(), resumenDao, catalogo, pacientes, establecimientos, auth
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
}
