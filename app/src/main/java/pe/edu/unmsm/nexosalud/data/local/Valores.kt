package pe.edu.unmsm.nexosalud.data.local

object TipoEstablecimiento {
    const val CMI = "CMI"
    const val HOSPITAL = "HOSPITAL"
}

object TipoItem {
    const val DIAGNOSTICO = "DIAGNOSTICO"
    const val MEDICAMENTO = "MEDICAMENTO"
    const val ALERGIA = "ALERGIA"
    const val RESULTADO = "RESULTADO"
}

object EstadoReferencia {
    const val REGISTRADA = "REGISTRADA"
    const val ENVIADA = "ENVIADA"
    const val RECIBIDA = "RECIBIDA"
    const val CONTRARREFERIDA = "CONTRARREFERIDA"
    const val CERRADA = "CERRADA"
}

fun nombreTipoItem(tipo: String): String = when (tipo) {
    TipoItem.DIAGNOSTICO -> "Diagnóstico"
    TipoItem.MEDICAMENTO -> "Medicamento"
    TipoItem.ALERGIA -> "Alergia"
    TipoItem.RESULTADO -> "Resultado"
    else -> tipo
}

fun nombreEstadoReferencia(estado: String): String = when (estado) {
    EstadoReferencia.REGISTRADA -> "Registrada"
    EstadoReferencia.ENVIADA -> "Enviada"
    EstadoReferencia.RECIBIDA -> "Recibida"
    EstadoReferencia.CONTRARREFERIDA -> "Contrarreferida"
    EstadoReferencia.CERRADA -> "Cerrada"
    else -> estado
}

// Lista de ejemplo. La lista real la define el hospital de referencia.
object Especialidades {
    val lista = listOf(
        "Cardiología", "Cirugía general", "Dermatología", "Endocrinología",
        "Gastroenterología", "Ginecología y obstetricia", "Medicina interna",
        "Neumología", "Neurología", "Oftalmología", "Otorrinolaringología",
        "Pediatría", "Psiquiatría", "Traumatología", "Urología"
    )
}

object EstadoAutorizacion {
    const val VIGENTE = "VIGENTE"
    const val REVOCADA = "REVOCADA"
    const val VENCIDA = "VENCIDA"
}

fun nombreEstadoAutorizacion(estado: String): String = when (estado) {
    EstadoAutorizacion.VIGENTE -> "Vigente"
    EstadoAutorizacion.REVOCADA -> "Revocada"
    EstadoAutorizacion.VENCIDA -> "Vencida"
    else -> estado
}
