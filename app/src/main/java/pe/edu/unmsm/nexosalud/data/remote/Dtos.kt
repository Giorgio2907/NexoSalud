package pe.edu.unmsm.nexosalud.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// Se duplican a propósito en la app y en el servidor, como Persona en la bitácora del profesor
@Serializable
data class AutorizacionRequest(
    val idAutorizacionOrigen: Int,
    val fechaInicio: String,
    val fechaFin: String,
    val estado: String
)

@Serializable
data class ReferenciaRequest(
    val idReferenciaOrigen: Int,
    val origen: String,
    val codigoPaciente: String,
    val especialidad: String,
    val fecha: String,
    val autorizacion: AutorizacionRequest,
    val paquete: JsonObject
)

@Serializable
data class ConfirmacionResponse(
    val idServidor: Int = 0,
    val idReferenciaOrigen: Int = 0,
    val mensaje: String = ""
)

@Serializable
data class ErrorResponse(val mensaje: String = "")

@Serializable
data class ReferenciaResponse(
    val id: Int = 0,
    val idReferenciaOrigen: Int = 0,
    val origen: String = "",
    val codigoPaciente: String = "",
    val especialidad: String = "",
    val fecha: String = "",
    val estado: String = "",
    val fechaRecepcion: String = "",
    val autorizacionId: Int = 0,
    val autorizacionHasta: String = "",
    val autorizacionEstado: String = "",
    // RF13: la contrarreferencia, si el hospital ya la registró
    val contrarreferenciaIndicaciones: String? = null,
    val contrarreferenciaFecha: String? = null
)

@Serializable
data class ReferenciaDetalleResponse(
    val referencia: ReferenciaResponse = ReferenciaResponse(),
    val paquete: JsonObject = JsonObject(emptyMap())
)

@Serializable
data class RevocacionRequest(
    val origen: String,
    val idAutorizacionOrigen: Int
)

@Serializable
data class RevocacionResponse(
    val afectadas: Int = 0,
    val mensaje: String = ""
)

@Serializable
data class LoginRequest(val usuario: String, val clave: String)

@Serializable
data class LoginResponse(
    val token: String = "",
    val expiraEnEpoch: Long = 0,
    val usuario: String = "",
    val rol: String = "",
    val establecimiento: String = ""
)

// RF12: una fila de la auditoría del servidor
@Serializable
data class AuditoriaDto(
    val id: Int,
    val usuario: String,
    val rol: String? = null,
    val establecimiento: String? = null,
    val codigoPaciente: String? = null,
    val fechaHora: String,
    val accion: String,
    val resultado: String,
    val detalle: String? = null
)

// RF13: lo que el hospital devuelve al CMI
@Serializable
data class ContrarreferenciaRequest(val indicaciones: String)

@Serializable
data class ContrarreferenciaResponse(
    val idContrarreferencia: Int,
    val idServidor: Int,
    val fechaEnvio: String,
    val mensaje: String
)

// RF14: una contrarreferencia que el CMI todavía no confirma
@Serializable
data class ContrarreferenciaPendienteDto(
    val idReferenciaOrigen: Int,
    val codigoPaciente: String,
    val especialidad: String,
    val indicaciones: String,
    val fechaEnvio: String
)

@Serializable
data class ConfirmacionContrarreferenciaRequest(val idReferenciaOrigen: Int)
