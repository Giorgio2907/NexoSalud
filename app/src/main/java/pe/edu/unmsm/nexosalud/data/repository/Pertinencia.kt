package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoItem

object Pertinencia {

    // Devuelve el diagnóstico marcado como no pertinente, o null si no hay alerta
    fun diagnosticoNoPertinente(
        items: List<ItemClinicoEntity>,
        catalogo: List<DiagnosticoCie10Entity>
    ): DiagnosticoCie10Entity? {
        val noPertinentes = catalogo.filter { it.noPertinente }.associateBy { it.codigo }
        return items.asSequence()
            .filter { it.tipo == TipoItem.DIAGNOSTICO }
            .mapNotNull { item -> item.codigoCie10?.let { noPertinentes[it] } }
            .firstOrNull()
    }

    // Texto de la alerta de pertinencia de un diagnóstico
    fun mensaje(diagnostico: DiagnosticoCie10Entity): String =
        "Alerta de pertinencia: ${diagnostico.codigo} figura en la lista de diagnósticos " +
                "no pertinentes de la DIRIS Lima Norte"
}