package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.repository.Comparacion
import pe.edu.unmsm.nexosalud.data.repository.Tendencia

class ComparacionTest {

    @Test
    fun bajarEsMejoraCuandoMenosEsMejor() {
        // Incompletas: de 16,9 % a 5 %
        assertEquals(Tendencia.MEJORA, Comparacion.tendencia(16.9, 5.0, menosEsMejor = true))
        // Contrarreferencias: de 0,06 a 40 por cada 100
        assertEquals(Tendencia.MEJORA, Comparacion.tendencia(0.06, 40.0, menosEsMejor = false))
    }

    @Test
    fun subirEsEmpeoraCuandoMenosEsMejor() {
        assertEquals(Tendencia.EMPEORA, Comparacion.tendencia(8.4, 10.0, menosEsMejor = true))
        assertEquals(Tendencia.EMPEORA, Comparacion.tendencia(50.0, 10.0, menosEsMejor = false))
    }

    @Test
    fun valoresIgualesSonIgual() {
        assertEquals(Tendencia.IGUAL, Comparacion.tendencia(8.4, 8.4, menosEsMejor = true))
    }

    @Test
    fun unSinDatoNoSeCompara() {
        assertEquals(Tendencia.SIN_COMPARACION, Comparacion.tendencia(null, 10.0, menosEsMejor = true))
        assertEquals(Tendencia.SIN_COMPARACION, Comparacion.tendencia(16.9, null, menosEsMejor = true))
        // Cero sí es un dato: se compara
        assertEquals(Tendencia.MEJORA, Comparacion.tendencia(16.9, 0.0, menosEsMejor = true))
    }

    @Test
    fun elTextoUsaComaDecimalYNuncaMuestraCeroPorUnNulo() {
        assertEquals("16,9 %", Comparacion.texto(16.9, "%"))
        assertEquals("0,06", Comparacion.texto(0.06, ""))
        assertEquals("33,33 %", Comparacion.texto(33.333, "%"))
        assertEquals("0 %", Comparacion.texto(0.0, "%"))
        assertEquals("Sin dato", Comparacion.texto(null, "%"))
    }
}
