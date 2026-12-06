package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.EscenarioMedicion
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ReferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaEntity
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.MedicionManual
import pe.edu.unmsm.nexosalud.data.repository.PanelRepository
import java.time.LocalDateTime

class PanelRepositoryTest {

    private val referencias = FakeReferenciaDao()
    private val resumenes = FakeResumenClinicoDao()
    private val contrarreferencias = FakeContrarreferenciaDao()
    private val auditoria = FakeRegistroAuditoriaDao()
    private val mediciones = FakeMedicionProcesoDao()
    private val establecimientos = FakeEstablecimientoDao()
    private lateinit var auth: AuthRepository
    private lateinit var repository: PanelRepository
    private val idCmi = 1
    private val idHospital = 2

    @Before
    fun preparar() {
        runBlocking {
            establecimientos.insertar(EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI))
            establecimientos.insertar(EstablecimientoEntity(nombre = "Hospital Bernales", tipo = TipoEstablecimiento.HOSPITAL))
            val usuarios = FakeUsuarioDao()
            usuarios.insertar(UsuarioEntity(1, idCmi, "admin.cmi", HashClave.crear("Clave123!")))
            usuarios.insertar(UsuarioEntity(2, idHospital, "admin.hospital", HashClave.crear("Clave123!")))
            // Su auditoría va a otro fake: el login no debe mezclarse con los datos del panel
            auth = AuthRepository(usuarios, establecimientos, AuditoriaRepository(FakeRegistroAuditoriaDao()))
            repository = PanelRepository(referencias, resumenes, contrarreferencias, auditoria, mediciones, auth)
        }
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    private suspend fun resumen(idPaciente: Int, vararg tipos: String) {
        resumenes.guardarCompleto(
            ResumenClinicoEntity(idPaciente = idPaciente, idEstablecimientoOrigen = idCmi, fechaGeneracion = "2026-12-21T09:00:00"),
            (listOf(TipoItem.DIAGNOSTICO) + tipos).map {
                ItemClinicoEntity(idResumen = 0, tipo = it, descripcion = "Dato", fechaRegistro = "2026-12-21T09:00:00")
            }
        )
    }

    private suspend fun referencia(idPaciente: Int, estado: String, origen: Int = idCmi): Int =
        referencias.insertar(
            ReferenciaEntity(
                idPaciente = idPaciente, idEstablecimientoOrigen = origen, idEstablecimientoDestino = idHospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-12-21T10:00:00", estado = estado
            )
        ).toInt()

    private suspend fun auditar(accion: String, detalle: String) {
        auditoria.insertar(
            RegistroAuditoriaEntity(
                idUsuario = 1, idPaciente = 1, fechaHora = "2026-12-21T10:00:00",
                accion = accion, resultado = ResultadoAuditoria.PERMITIDO, detalle = detalle
            )
        )
    }

    // Dos enviadas (una incompleta y contrarreferida), una registrada y una de otro CMI
    private suspend fun datosDelPiloto() {
        resumen(1, TipoItem.MEDICAMENTO, TipoItem.ALERGIA, TipoItem.RESULTADO)
        resumen(2, TipoItem.MEDICAMENTO, TipoItem.RESULTADO)
        resumen(3)
        val r1 = referencia(1, EstadoReferencia.ENVIADA)
        val r2 = referencia(2, EstadoReferencia.CONTRARREFERIDA)
        referencia(3, EstadoReferencia.REGISTRADA)
        referencia(3, EstadoReferencia.ENVIADA, origen = 99)
        contrarreferencias.insertar(
            ContrarreferenciaEntity(idReferencia = r2, indicaciones = "Control", fechaEnvio = "2026-12-22T10:00:00")
        )
        auditar(AccionAuditoria.ENVIO_REFERENCIA, "Referencia $r1 a Hospital Bernales")
        auditar(AccionAuditoria.ENVIO_REFERENCIA, "Referencia $r2 a Hospital Bernales")
        auditar(AccionAuditoria.DECISION_PERTINENCIA, "Se mantuvo la referencia con el diagnóstico J00")
    }

    @Test
    fun calculaConLosDatosDelCmi() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        datosDelPiloto()

        val r = repository.calcular()

        assertEquals(2, r.enviadas)
        assertEquals(50.0, r.pctIncompletas!!, 0.0)
        assertEquals(33.33, r.pctNoPertinentes!!, 0.0)
        assertEquals(50.0, r.contrarreferenciasPor100!!, 0.0)
        assertEquals(100.0, r.pctAccesosAutorizados!!, 0.0)
    }

    @Test
    fun guardarCorteIncluyeLosDatosManuales() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")
        datosDelPiloto()

        repository.guardarCorte(MedicionManual(12.5, 4, 6.0), LocalDateTime.of(2026, 12, 28, 10, 0))

        val corte = repository.ultimoCorte(idCmi).first()!!
        assertEquals(EscenarioMedicion.PILOTO, corte.escenario)
        assertEquals(50.0, corte.pctReferenciasIncompletas!!, 0.0)
        assertEquals(12.5, corte.pctExamenesRepetidos!!, 0.0)
        assertEquals(4, corte.pasosRegistro)
        assertEquals(6.0, corte.tiempoRegistroMin!!, 0.0)
        assertEquals("2026-12-28T10:00:00", corte.fechaRegistro)
        assertEquals("Piloto NEXO SALUD: 2 referencias enviadas", corte.fuente)
        // La línea base no se toca
        assertNull(repository.lineaBase(idCmi).first())
    }

    @Test
    fun unDatoManualVacioSeGuardaComoNulo() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        repository.guardarCorte(MedicionManual(null, null, null))

        val corte = repository.ultimoCorte(idCmi).first()!!
        assertNull(corte.pctExamenesRepetidos)
        assertNull(corte.pasosRegistro)
        // Sin enviadas, los calculados también son "sin dato"
        assertNull(corte.pctReferenciasIncompletas)
    }

    @Test
    fun rechazaUnPorcentajeFueraDeRango() = runBlocking {
        auth.iniciarSesion("admin.cmi", "Clave123!")

        assertEquals(
            "El porcentaje debe estar entre 0 y 100",
            errorDe { repository.guardarCorte(MedicionManual(120.0, null, null)) }
        )
        assertEquals(
            "Los pasos deben estar entre 1 y 100",
            errorDe { repository.guardarCorte(MedicionManual(null, 0, null)) }
        )
        assertEquals(
            "El tiempo debe estar entre 0 y 240 minutos",
            errorDe { repository.guardarCorte(MedicionManual(null, null, 0.0)) }
        )
        assertEquals(0, mediciones.contar(EscenarioMedicion.PILOTO))
    }

    @Test
    fun leeLosDatosManualesConComaDecimalYVaciosComoNulos() = runBlocking {
        assertEquals(MedicionManual(12.5, 4, null), MedicionManual.leer("12,5", " 4 ", ""))
        assertEquals("Pasos: escriba un número entero", errorDe { MedicionManual.leer("", "4.5", "") })
        assertEquals("Tiempo: escriba un número", errorDe { MedicionManual.leer("", "", "diez") })
    }

    @Test
    fun elHospitalNoCalculaElPanelDelCmi() = runBlocking {
        auth.iniciarSesion("admin.hospital", "Clave123!")

        assertEquals(
            "El panel del piloto se calcula con los datos del CMI",
            errorDe { repository.calcular() }
        )
    }
}
