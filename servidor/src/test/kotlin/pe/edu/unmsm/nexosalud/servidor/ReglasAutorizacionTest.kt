package pe.edu.unmsm.nexosalud.servidor

import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class ReglasAutorizacionTest {

    private val fin = "2026-12-27T10:00:00"
    private val ahora = LocalDateTime.of(2026, 11, 27, 10, 0, 0)

    @Test
    fun unaVigenteRigeHastaSuFechaFinExacta() {
        assertEquals(
            ReglasAutorizacion.VIGENTE,
            ReglasAutorizacion.estadoEfectivo(ReglasAutorizacion.VIGENTE, fin, ahora)
        )
        assertEquals(
            ReglasAutorizacion.VIGENTE,
            ReglasAutorizacion.estadoEfectivo(
                ReglasAutorizacion.VIGENTE, fin, LocalDateTime.parse(fin)
            )
        )
    }

    @Test
    fun pasaAVencidaCuandoLaFechaActualSuperaLaFechaFin() {
        val despues = LocalDateTime.parse(fin).plusSeconds(1)

        assertEquals(
            ReglasAutorizacion.VENCIDA,
            ReglasAutorizacion.estadoEfectivo(ReglasAutorizacion.VIGENTE, fin, despues)
        )
    }

    @Test
    fun unaRevocadaNuncaVuelveAVigente() {
        assertEquals(
            ReglasAutorizacion.REVOCADA,
            ReglasAutorizacion.estadoEfectivo(ReglasAutorizacion.REVOCADA, fin, ahora)
        )
    }

    @Test
    fun unaFechaIlegibleOUnEstadoDesconocidoDeniegan() {
        assertEquals(
            ReglasAutorizacion.VENCIDA,
            ReglasAutorizacion.estadoEfectivo(ReglasAutorizacion.VIGENTE, "no es fecha", ahora)
        )
        assertEquals(
            ReglasAutorizacion.VENCIDA,
            ReglasAutorizacion.estadoEfectivo("OTRO", fin, ahora)
        )
    }
}
