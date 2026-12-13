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

// Nombre legible de un tipo de ítem clínico
fun nombreTipoItem(tipo: String): String = when (tipo) {
    TipoItem.DIAGNOSTICO -> "Diagnóstico"
    TipoItem.MEDICAMENTO -> "Medicamento"
    TipoItem.ALERGIA -> "Alergia"
    TipoItem.RESULTADO -> "Resultado"
    else -> tipo
}

// Nombre legible de un estado de referencia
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

// Nombre legible de un estado de autorización
fun nombreEstadoAutorizacion(estado: String): String = when (estado) {
    EstadoAutorizacion.VIGENTE -> "Vigente"
    EstadoAutorizacion.REVOCADA -> "Revocada"
    EstadoAutorizacion.VENCIDA -> "Vencida"
    else -> estado
}

// RF11: qué se hizo y con qué resultado
object AccionAuditoria {
    const val INICIO_SESION = "INICIO_SESION"
    const val CONSULTA_RESUMEN = "CONSULTA_RESUMEN"
    const val ENVIO_REFERENCIA = "ENVIO_REFERENCIA"
    const val DECISION_PERTINENCIA = "DECISION_PERTINENCIA"
    const val REGISTRO_AUTORIZACION = "REGISTRO_AUTORIZACION"
    const val REVOCACION_AUTORIZACION = "REVOCACION_AUTORIZACION"
    const val CONFIRMACION_CONTRARREFERENCIA = "CONFIRMACION_CONTRARREFERENCIA"
    // RF17: carga del CSV de validación anonimizado
    const val CARGA_VALIDACION = "CARGA_VALIDACION"
    // RF09: lo registra VencimientoWorker (WorkManager), sin usuario porque lo hace la app sola
    const val VENCIMIENTO_AUTOMATICO = "VENCIMIENTO_AUTOMATICO"
    // Solo los registra el servidor
    const val ACCESO_NO_PERMITIDO = "ACCESO_NO_PERMITIDO"
    const val REGISTRO_CONTRARREFERENCIA = "REGISTRO_CONTRARREFERENCIA"
}

object ResultadoAuditoria {
    const val PERMITIDO = "PERMITIDO"
    const val DENEGADO = "DENEGADO"
}

// Nombre legible de una acción de auditoría
fun nombreAccionAuditoria(accion: String): String = when (accion) {
    AccionAuditoria.INICIO_SESION -> "Inicio de sesión"
    AccionAuditoria.CONSULTA_RESUMEN -> "Consulta de resumen"
    AccionAuditoria.ENVIO_REFERENCIA -> "Envío de referencia"
    AccionAuditoria.DECISION_PERTINENCIA -> "Decisión de pertinencia"
    AccionAuditoria.REGISTRO_AUTORIZACION -> "Registro de autorización"
    AccionAuditoria.REVOCACION_AUTORIZACION -> "Revocación de autorización"
    AccionAuditoria.CONFIRMACION_CONTRARREFERENCIA -> "Confirmación de contrarreferencia"
    AccionAuditoria.CARGA_VALIDACION -> "Carga de datos de validación"
    AccionAuditoria.VENCIMIENTO_AUTOMATICO -> "Vencimiento automático"
    AccionAuditoria.ACCESO_NO_PERMITIDO -> "Acceso fuera de su perfil"
    AccionAuditoria.REGISTRO_CONTRARREFERENCIA -> "Registro de contrarreferencia"
    else -> accion
}

// RF15: los dos escenarios que compara el panel
object EscenarioMedicion {
    const val LINEA_BASE = "LINEA_BASE"
    const val PILOTO = "PILOTO"
}
