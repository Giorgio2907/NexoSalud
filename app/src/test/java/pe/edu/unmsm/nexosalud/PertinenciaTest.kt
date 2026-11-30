package pe.edu.unmsm.nexosalud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.repository.Pertinencia

class PertinenciaTest {

    private val catalogo = listOf(
        DiagnosticoCie10Entity("J00", "Rinofaringitis aguda", noPertinente = true),
        DiagnosticoCie10Entity("I10", "Hipertensión esencial", noPertinente = false)
    )

    private fun item(codigo: String, tipo: String = TipoItem.DIAGNOSTICO) =
        ItemClinicoEntity(
            idResumen = 1,
            codigoCie10 = codigo,
            tipo = tipo,
            descripcion = "x",
            fechaRegistro = "2026-11-27T09:00:00"
        )

    @Test
    fun devuelveElDiagnosticoCuandoEstaMarcadoComoNoPertinente() {
        val resultado = Pertinencia.diagnosticoNoPertinente(listOf(item("J00")), catalogo)

        assertEquals("J00", resultado?.codigo)
    }

    @Test
    fun noHayAlertaConUnDiagnosticoPertinente() {
        assertNull(Pertinencia.diagnosticoNoPertinente(listOf(item("I10")), catalogo))
    }

    @Test
    fun ignoraLosItemsQueNoSonDiagnostico() {
        val soloResultado = listOf(item("J00", TipoItem.RESULTADO))

        assertNull(Pertinencia.diagnosticoNoPertinente(soloResultado, catalogo))
    }

    @Test
    fun unCodigoFueraDelCatalogoNoGeneraAlerta() {
        assertNull(Pertinencia.diagnosticoNoPertinente(listOf(item("Z99")), catalogo))
    }
}