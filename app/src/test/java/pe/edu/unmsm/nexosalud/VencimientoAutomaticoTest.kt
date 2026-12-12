package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.AutorizacionRepository
import pe.edu.unmsm.nexosalud.data.repository.ReglasAutorizacion
import pe.edu.unmsm.nexosalud.data.repository.VencimientoAutomatico
import pe.edu.unmsm.nexosalud.worker.SegundoPlano
import java.time.LocalDateTime

// Lo que hace VencimientoWorker (WorkManager) en cada ejecución, sin Android
class VencimientoAutomaticoTest {

    private val ahora = LocalDateTime.of(2026, 12, 11, 10, 0, 0)
    private lateinit var autorizaciones: FakeAutorizacionDao
    private lateinit var auditoria: FakeRegistroAuditoriaDao
    private lateinit var vencimiento: VencimientoAutomatico

    @Before
    fun preparar() {
        autorizaciones = FakeAutorizacionDao()
        auditoria = FakeRegistroAuditoriaDao()
        val establecimientos = FakeEstablecimientoDao()
        val auditoriaRepo = AuditoriaRepository(auditoria)
        val auth = AuthRepository(FakeUsuarioDao(), establecimientos, auditoriaRepo)
        val repository = AutorizacionRepository(
            autorizaciones, FakePacienteDao(), establecimientos, auth, FakeServidorApi(), auditoriaRepo
        )
        vencimiento = VencimientoAutomatico(repository, auditoriaRepo)
    }

    private suspend fun autorizacion(fin: LocalDateTime, estado: String = EstadoAutorizacion.VIGENTE) =
        autorizaciones.insertar(
            AutorizacionEntity(
                idPaciente = 1, idEstablecimientoAutorizado = 2, idUsuarioRegistro = 1,
                fechaInicio = "2026-11-01T08:00:00", fechaFin = ReglasAutorizacion.aIso(fin), estado = estado
            )
        )

    @Test
    fun venceLasQuePasaronSuFechaFinYLoRegistraSinUsuario() = runBlocking {
        autorizacion(ahora.minusDays(1))
        autorizacion(ahora.minusHours(2))
        autorizacion(ahora.plusDays(5))

        val vencidas = vencimiento.ejecutar(SegundoPlano.ORIGEN_PERIODICO, ahora)

        assertEquals(2, vencidas)
        val registro = auditoria.registros.single()
        assertEquals(AccionAuditoria.VENCIMIENTO_AUTOMATICO, registro.accion)
        assertEquals(ResultadoAuditoria.PERMITIDO, registro.resultado)
        assertEquals("2 autorizaciones vencidas (revisión periódica)", registro.detalle)
        // Lo hizo la app sola: no hay usuario ni un único paciente
        assertNull(registro.idUsuario)
        assertNull(registro.idPaciente)
    }

    @Test
    fun siNoVenceNingunaNoLlenaLaAuditoria() = runBlocking {
        autorizacion(ahora.plusDays(5))
        // Una revocada que ya pasó su fecha tampoco cambia: solo vencen las VIGENTES
        autorizacion(ahora.minusDays(1), EstadoAutorizacion.REVOCADA)

        val vencidas = vencimiento.ejecutar(SegundoPlano.ORIGEN_MANUAL, ahora)

        assertEquals(0, vencidas)
        assertTrue(auditoria.registros.isEmpty())
    }

    @Test
    fun unaSegundaRevisionNoVuelveAContarLasYaVencidas() = runBlocking {
        autorizacion(ahora.minusDays(1))

        assertEquals(1, vencimiento.ejecutar(SegundoPlano.ORIGEN_MANUAL, ahora))
        assertEquals(0, vencimiento.ejecutar(SegundoPlano.ORIGEN_PERIODICO, ahora.plusMinutes(15)))

        assertEquals("1 autorización vencida (revisión manual)", auditoria.registros.single().detalle)
    }
}
