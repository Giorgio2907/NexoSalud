package pe.edu.unmsm.nexosalud.servidor.modelo

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ReferenciaResponse(
    val id: Int,
    val idReferenciaOrigen: Int,
    val origen: String,
    val codigoPaciente: String,
    val especialidad: String,
    val fecha: String,
    val estado: String,
    val fechaRecepcion: String,
    val autorizacionId: Int,
    val autorizacionHasta: String,
    val autorizacionEstado: String,
    // RF13: la contrarreferencia, si el hospital ya la registró
    val contrarreferenciaIndicaciones: String? = null,
    val contrarreferenciaFecha: String? = null
)

@Serializable
data class ReferenciaDetalleResponse(
    val referencia: ReferenciaResponse,
    val paquete: JsonObject
)

@Serializable
data class ConfirmacionResponse(
    val idServidor: Int,
    val idReferenciaOrigen: Int,
    val mensaje: String
)

@Serializable
data class ErrorResponse(val mensaje: String)

@Serializable
data class RevocacionResponse(val afectadas: Int, val mensaje: String)

@Serializable
data class ContrarreferenciaRequest(val indicaciones: String)

@Serializable
data class ContrarreferenciaResponse(
    val idContrarreferencia: Int,
    val idServidor: Int,
    val fechaEnvio: String,
    val mensaje: String
)

// RF14: lo que el CMI descarga para confirmar
@Serializable
data class ContrarreferenciaPendienteResponse(
    val idReferenciaOrigen: Int,
    val codigoPaciente: String,
    val especialidad: String,
    val indicaciones: String,
    val fechaEnvio: String
)

@Serializable
data class ConfirmacionContrarreferenciaRequest(val idReferenciaOrigen: Int)
