package pe.edu.unmsm.nexosalud.servidor.modelo

import kotlinx.serialization.Serializable

// RF11: qué se hizo y con qué resultado
object AccionAuditoria {
    const val INICIO_SESION = "INICIO_SESION"
    const val ENVIO_REFERENCIA = "ENVIO_REFERENCIA"
    const val CONSULTA_RESUMEN = "CONSULTA_RESUMEN"
    const val REVOCACION_AUTORIZACION = "REVOCACION_AUTORIZACION"
    const val ACCESO_NO_PERMITIDO = "ACCESO_NO_PERMITIDO"
    const val REGISTRO_CONTRARREFERENCIA = "REGISTRO_CONTRARREFERENCIA"
    const val CONFIRMACION_CONTRARREFERENCIA = "CONFIRMACION_CONTRARREFERENCIA"
}

object ResultadoAuditoria {
    const val PERMITIDO = "PERMITIDO"
    const val DENEGADO = "DENEGADO"
}

@Serializable
data class AuditoriaResponse(
    val id: Int,
    val usuario: String,
    val rol: String?,
    val establecimiento: String?,
    val codigoPaciente: String?,
    val fechaHora: String,
    val accion: String,
    val resultado: String,
    val detalle: String?
)
