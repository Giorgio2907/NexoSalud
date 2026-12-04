package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.repository.ReglasAutorizacion
import java.time.LocalDateTime

class ReglasAutorizacionTest {

    private val inicio = LocalDateTime.of(2026, 11, 27, 10, 0, 0)

    private fun autorizacion(
        estado: String = EstadoAutorizacion.VIGENTE,
        dias: Int = 30,
        fechaFin: String? = null
    ) = AutorizacionEntity(
        id = 1,
        idPaciente = 1,
        idEstablecimientoAutorizado = 2,
        idUsuarioRegistro = 1,
        fechaInicio = ReglasAutorizacion.aIso(inicio),
        fechaFin = fechaFin ?: ReglasAutorizacion.aIso(ReglasAutorizacion.fechaFin(inicio, dias)),
        estado = estado
    )

    @Test
    fun naceVigenteYSigueVigenteHastaSuFechaFin() {
        val a = autorizacion(dias = 30)
        assertTrue(ReglasAutorizacion.estaVigente(a, inicio))
        // En la fecha de fin exacta todavía rige
        assertTrue(ReglasAutorizacion.estaVigente(a, inicio.plusDays(30)))
    }

    @Test
    fun pasaAVencidaCuandoLaFechaActualSuperaLaFechaFin() {
        val a = autorizacion(dias = 30)
        val estado = ReglasAutorizacion.estadoEfectivo(a, inicio.plusDays(30).plusSeconds(1))
        assertEquals(EstadoAutorizacion.VENCIDA, estado)
    }

    @Test
    fun unaRevocadaNuncaVuelveAVigenteAunqueSuFechaFinSeaFutura() {
        val a = autorizacion(estado = EstadoAutorizacion.REVOCADA, dias = 180)
        assertEquals(EstadoAutorizacion.REVOCADA, ReglasAutorizacion.estadoEfectivo(a, inicio))
        assertFalse(ReglasAutorizacion.estaVigente(a, inicio))
    }

    @Test
    fun unaVencidaGuardadaSigueVencidaAunqueLaFechaFinSeaFutura() {
        val a = autorizacion(estado = EstadoAutorizacion.VENCIDA, dias = 180)
        assertFalse(ReglasAutorizacion.estaVigente(a, inicio))
    }

    @Test
    fun unaFechaFinIlegibleSeTrataComoVencidaPorSeguridad() {
        val a = autorizacion(fechaFin = "no es una fecha")
        assertEquals(EstadoAutorizacion.VENCIDA, ReglasAutorizacion.estadoEfectivo(a, inicio))
    }

    @Test
    fun unEstadoDesconocidoNoDaAcceso() {
        val a = autorizacion(estado = "OTRO")
        assertFalse(ReglasAutorizacion.estaVigente(a, inicio))
    }

    @Test
    fun calculaLaFechaFinSumandoLosDias() {
        val fin = ReglasAutorizacion.fechaFin(inicio, 30)
        assertEquals("2026-12-27T10:00:00", ReglasAutorizacion.aIso(fin))
    }

    @Test
    fun soloSeAceptanLasDuracionesDeLaLista() {
        assertTrue(ReglasAutorizacion.esDuracionValida(30))
        assertFalse(ReglasAutorizacion.esDuracionValida(31))
        assertFalse(ReglasAutorizacion.esDuracionValida(0))
    }

    @Test
    fun losDiasRestantesDeUnaRecienCreadaSonSuDuracion() {
        assertEquals(30L, ReglasAutorizacion.diasRestantes(autorizacion(dias = 30), inicio))
    }

    @Test
    fun losDiasRestantesDisminuyenConElPasoDelTiempo() {
        val a = autorizacion(dias = 30)

        assertEquals(20L, ReglasAutorizacion.diasRestantes(a, inicio.plusDays(10)))
    }

    @Test
    fun losDiasRestantesRedondeanHaciaArribaYEnLaFechaFinSonCero() {
        val a = autorizacion(dias = 30)
        val fin = inicio.plusDays(30)

        assertEquals(0L, ReglasAutorizacion.diasRestantes(a, fin))
        assertEquals(1L, ReglasAutorizacion.diasRestantes(a, fin.minusSeconds(1)))
    }

    @Test
    fun losDiasRestantesSonNulosSiYaNoEstaVigente() {
        assertNull(
            ReglasAutorizacion.diasRestantes(autorizacion(estado = EstadoAutorizacion.REVOCADA), inicio)
        )
        assertNull(
            ReglasAutorizacion.diasRestantes(autorizacion(dias = 30), inicio.plusDays(31))
        )
    }
}
