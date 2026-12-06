package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.ItemNuevo
import pe.edu.unmsm.nexosalud.data.repository.ResumenRepository
import org.junit.Assert.assertFalse

class ResumenRepositoryTest {

    private lateinit var auth: AuthRepository
    private lateinit var resumenes: FakeResumenClinicoDao
    private lateinit var repository: ResumenRepository
    private var idPaciente = 0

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
            usuarios.insertar(
                UsuarioEntity(1, 1, "admin.cmi", HashClave.crear("Clave123!"))
            )
            usuarios.insertar(
                UsuarioEntity(2, 2, "admin.hospital", HashClave.crear("Clave123!"))
            )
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
            resumenes = FakeResumenClinicoDao()
            repository = ResumenRepository(resumenes, catalogo, pacientes, auth)
        }
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    private suspend fun guardados() = resumenes.listarConItems(idPaciente).first()

    @Test
    fun registraElResumenConDiagnosticoYOtrosDatos() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        repository.registrar(
            idPaciente,
            "I10",
            listOf(
                ItemNuevo(TipoItem.MEDICAMENTO, "Enalapril 10 mg"),
                ItemNuevo(TipoItem.ALERGIA, "Penicilina")
            )
        )

        val lista = guardados()
        assertEquals(1, lista.size)
        assertEquals(1, lista[0].resumen.idEstablecimientoOrigen)
        assertEquals(3, lista[0].items.size)
        val principal = lista[0].items.first { it.tipo == TipoItem.DIAGNOSTICO }
        assertEquals("I10", principal.codigoCie10)
    }

    @Test
    fun normalizaElCodigoCie10AMayusculas() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        repository.registrar(idPaciente, "  j00 ", emptyList())

        val principal = guardados()[0].items.first { it.tipo == TipoItem.DIAGNOSTICO }
        assertEquals("J00", principal.codigoCie10)
    }

    @Test
    fun rechazaUnResumenSinDiagnostico() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val sinCodigo = errorDe { repository.registrar(idPaciente, null, emptyList()) }
        val enBlanco = errorDe { repository.registrar(idPaciente, "   ", emptyList()) }

        assertEquals("El diagnóstico CIE-10 es obligatorio", sinCodigo)
        assertEquals("El diagnóstico CIE-10 es obligatorio", enBlanco)
        assertTrue(guardados().isEmpty())
    }

    @Test
    fun rechazaUnCodigoQueNoEstaEnElCatalogo() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, "Z99", emptyList()) }

        assertEquals("El código CIE-10 no está en el catálogo", error)
        assertTrue(guardados().isEmpty())
    }

    @Test
    fun elPersonalDelHospitalNoPuedeRegistrar() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        val error = errorDe { repository.registrar(idPaciente, "I10", emptyList()) }

        assertEquals("Solo el personal del CMI registra resúmenes clínicos", error)
        assertTrue(guardados().isEmpty())
    }

    @Test
    fun sinSesionNoSePuedeRegistrar() = runBlocking {
        val error = errorDe { repository.registrar(idPaciente, "I10", emptyList()) }

        assertEquals("Inicie sesión para continuar", error)
        assertTrue(guardados().isEmpty())
    }

    @Test
    fun rechazaUnPacienteInexistente() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe { repository.registrar(9999, "I10", emptyList()) }

        assertEquals("El paciente no existe", error)
    }

    @Test
    fun rechazaUnDatoClinicoMuyCortoYNoGuardaNada() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe {
            repository.registrar(
                idPaciente,
                "I10",
                listOf(ItemNuevo(TipoItem.MEDICAMENTO, "a"))
            )
        }

        assertNotNull(error)
        assertTrue(error!!.contains("2 a 200"))
        assertTrue(guardados().isEmpty())
    }
    @Test
    fun marcaLaAlertaSiElDiagnosticoEsNoPertinente() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        repository.registrar(idPaciente, "J00", emptyList())

        val lista = repository.listarPorPaciente(idPaciente).first()

        assertEquals(1, lista.size)
        assertTrue(lista[0].tieneAlerta)
        assertEquals("J00", lista[0].diagnosticoNoPertinente?.codigo)
    }

    @Test
    fun noMarcaAlertaSiElDiagnosticoEsPertinente() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        repository.registrar(idPaciente, "I10", emptyList())

        val lista = repository.listarPorPaciente(idPaciente).first()

        assertFalse(lista[0].tieneAlerta)
    }

    @Test
    fun laAlertaNoImpideGuardarElResumen() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        repository.registrar(idPaciente, "J00", emptyList())

        assertEquals(1, guardados().size)
    }
    @Test
    fun rechazaUnTipoDeDatoInvalido() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe {
            repository.registrar(
                idPaciente,
                "I10",
                listOf(ItemNuevo(TipoItem.DIAGNOSTICO, "otro diagnóstico"))
            )
        }



        assertEquals("Tipo de dato clínico no válido", error)
        assertTrue(guardados().isEmpty())
    }
}