package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.repository.Indicadores
import pe.edu.unmsm.nexosalud.data.repository.ReferenciaMedida

class IndicadoresTest {

    private val completos = setOf(TipoItem.DIAGNOSTICO, TipoItem.MEDICAMENTO, TipoItem.ALERGIA, TipoItem.RESULTADO)

    private fun medida(
        id: Int,
        enviada: Boolean = true,
        tipos: Set<String> = completos,
        contra: Boolean = false,
        auditado: Boolean = true
    ) = ReferenciaMedida(id, enviada, tipos, contra, auditado)

    @Test
    fun sinEnviadasLosPorcentajesSonNulos() {
        val r = Indicadores.calcular(listOf(medida(1, enviada = false)), registradas = 0, decisionesPertinencia = 0)

        assertEquals(0, r.enviadas)
        assertNull(r.pctIncompletas)
        assertNull(r.pctNoPertinentes)
        assertNull(r.contrarreferenciasPor100)
        assertNull(r.pctAccesosAutorizados)
    }

    @Test
    fun unaReferenciaSinAlergiaCuentaComoIncompleta() {
        val sinAlergia = completos - TipoItem.ALERGIA

        val r = Indicadores.calcular(listOf(medida(1, tipos = sinAlergia), medida(2)), 2, 0)

        assertEquals(50.0, r.pctIncompletas!!, 0.0)
    }

    @Test
    fun elPorcentajeSeRedondeaADosDecimales() {
        assertEquals(33.33, Indicadores.porcentaje(1, 3)!!, 0.0)
        assertEquals(66.67, Indicadores.porcentaje(2, 3)!!, 0.0)
    }

    @Test
    fun soloCuentanLasEnviadas() {
        // La REGISTRADA está incompleta, pero no entra en el denominador
        val r = Indicadores.calcular(
            listOf(medida(1), medida(2, enviada = false, tipos = emptySet())),
            registradas = 2, decisionesPertinencia = 0
        )

        assertEquals(1, r.enviadas)
        assertEquals(0.0, r.pctIncompletas!!, 0.0)
    }

    @Test
    fun contrarreferenciasPor100() {
        val r = Indicadores.calcular(
            listOf(medida(1, contra = true), medida(2, contra = true), medida(3), medida(4)),
            registradas = 4, decisionesPertinencia = 0
        )

        assertEquals(50.0, r.contrarreferenciasPor100!!, 0.0)
    }

    @Test
    fun noPertinentesUsaLasRegistradasComoBase() {
        // 1 decisión sobre 4 referencias registradas, aunque solo 2 se hayan enviado
        val r = Indicadores.calcular(
            listOf(medida(1), medida(2), medida(3, enviada = false), medida(4, enviada = false)),
            registradas = 4, decisionesPertinencia = 1
        )

        assertEquals(25.0, r.pctNoPertinentes!!, 0.0)
    }

    @Test
    fun accesosAutorizadosCuentaLosEnviosConAuditoria() {
        val r = Indicadores.calcular(listOf(medida(1), medida(2, auditado = false)), 2, 0)

        assertEquals(50.0, r.pctAccesosAutorizados!!, 0.0)
    }

    @Test
    fun leeElIdDeLaReferenciaDelDetalleDeAuditoria() {
        assertEquals(12, Indicadores.idReferenciaDelDetalle("Referencia 12 a Hospital Nacional Sergio E. Bernales"))
        assertNull(Indicadores.idReferenciaDelDetalle("Sin autorización vigente para Hospital"))
        assertNull(Indicadores.idReferenciaDelDetalle(null))
    }
}
