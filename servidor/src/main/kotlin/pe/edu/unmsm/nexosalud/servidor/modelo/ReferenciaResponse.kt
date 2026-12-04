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
    val autorizacionEstado: String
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
