package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.ImportacionRepository
import pe.edu.unmsm.nexosalud.data.repository.PacienteRepository
import pe.edu.unmsm.nexosalud.data.repository.ResumenRepository

class ImportacionRepositoryTest {

    private val pacientes = FakePacienteDao()
    private val resumenes = FakeResumenClinicoDao()
    private val diagnosticos = FakeDiagnosticoCie10Dao(
        listOf(
            DiagnosticoCie10Entity("I10", "Hipertensión esencial (primaria)"),
            DiagnosticoCie10Entity("K29.7", "Gastritis, no especificada")
        )
    )
    private val auditoriaDao = FakeRegistroAuditoriaDao()
    private lateinit var auth: AuthRepository
    private lateinit var repository: ImportacionRepository

    private val encabezado = "codigo_anonimizado;cie10;medicamentos;alergias;resultados"

    @Before
    fun preparar() {
        runBlocking {
            val establecimientos = FakeEstablecimientoDao()
            establecimientos.insertar(EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI))
            establecimientos.insertar(EstablecimientoEntity(nombre = "Hospital Bernales", tipo = TipoEstablecimiento.HOSPITAL))
            val usuarios = FakeUsuarioDao()
            usuarios.insertar(UsuarioEntity(1, 1, "admin.cmi", HashClave.crear("Clave123!")))
            usuarios.insertar(UsuarioEntity(2, 2, "admin.hospital", HashClave.crear("Clave123!")))
            auth = AuthRepository(usuarios, establecimientos, AuditoriaRepository(FakeRegistroAuditoriaDao()))
            repository = ImportacionRepository(
                lector = { error("Las pruebas usan importarTexto") },
                pacienteDao = pacientes,
                pacienteRepository = PacienteRepository(pacientes),
                resumenRepository = ResumenRepository(resumenes, diagnosticos, pacientes, auth),
                diagnosticoDao = diagnosticos,
                auth = auth,
                auditoria = AuditoriaRepository(auditoriaDao)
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

    @Test
    fun cargaPacientesNuevosYSusResumenes() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val r = repository.importarTexto(
            "$encabezado\n" +
                "PAC-1001;I10;Enalapril 10 mg|Aspirina 100 mg;Ninguna conocida;Presión 160/100\n" +
                "PAC-1002;K29.7;Omeprazol 20 mg;Penicilina;Dolor epigástrico"
        )

        assertEquals(2, r.leidas)
        assertEquals(2, r.cargadas)
        assertEquals(2, pacientes.listar().first().size)
        val id = pacientes.buscarPorCodigo("PAC-1001")!!.id
        val tipos = resumenes.ultimoConItems(id)!!.items.map { it.tipo }
        assertEquals(1, tipos.count { it == TipoItem.DIAGNOSTICO })
        assertEquals(2, tipos.count { it == TipoItem.MEDICAMENTO })
        assertEquals(1, tipos.count { it == TipoItem.ALERGIA })
        // La carga queda en la auditoría, sin datos del paciente
        val registro = auditoriaDao.registros.single()
        assertEquals(AccionAuditoria.CARGA_VALIDACION, registro.accion)
        assertEquals("2 filas cargadas, 0 rechazadas", registro.detalle)
        assertNull(registro.idPaciente)
    }

    @Test
    fun noDuplicaUnPacienteExistente() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        val texto = "$encabezado\nPAC-1001;I10;Enalapril 10 mg;Ninguna conocida;Presión 160/100"

        repository.importarTexto(texto)
        repository.importarTexto(texto)

        assertEquals(1, pacientes.listar().first().size)
        // Sí agrega un resumen nuevo, como registrar otro a mano
        val id = pacientes.buscarPorCodigo("PAC-1001")!!.id
        assertEquals(2, resumenes.listarConItems(id).first().size)
    }

    @Test
    fun unCie10FueraDelCatalogoSeRechazaConSuLinea() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val r = repository.importarTexto(
            "# Datos simulados\n$encabezado\nPAC-1001;Z99.9;;;\nPAC-1002;I10;;;\nPAC-1003;I10;;;DNI 45678912"
        )

        assertEquals(3, r.leidas)
        assertEquals(1, r.cargadas)
        assertEquals(listOf(3, 5), r.rechazadas.map { it.linea })
        assertEquals("El código CIE-10 no está en el catálogo", r.rechazadas.first().motivo)
        // La fila rechazada no deja un paciente suelto
        assertNull(pacientes.buscarPorCodigo("PAC-1001"))
        assertEquals("1 filas cargadas, 2 rechazadas", auditoriaDao.registros.single().detalle)
    }

    @Test
    fun unArchivoConDatosPersonalesNoCargaNadaYQuedaDenegado() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        val error = errorDe {
            repository.importarTexto("nombre;dni;cie10;medicamentos;alergias;resultados\nAna;45678912;I10;;;")
        }

        assertEquals("El archivo trae columnas con datos personales: no se carga nada", error)
        assertEquals(0, pacientes.listar().first().size)
        assertEquals(ResultadoAuditoria.DENEGADO, auditoriaDao.registros.single().resultado)
    }

    @Test
    fun elHospitalNoCarga() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        assertEquals(
            "Solo el personal del CMI carga datos de validación",
            errorDe { repository.importarTexto("$encabezado\nPAC-1001;I10;;;") }
        )
        assertEquals(0, pacientes.listar().first().size)
    }
}
