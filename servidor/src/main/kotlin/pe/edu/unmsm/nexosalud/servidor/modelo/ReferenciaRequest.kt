package pe.edu.unmsm.nexosalud.servidor.modelo

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class AutorizacionRequest(
    val idAutorizacionOrigen: Int = 0,
    val fechaInicio: String = "",
    val fechaFin: String = "",
    val estado: String = ""
)

@Serializable
data class ReferenciaRequest(
    val idReferenciaOrigen: Int = 0,
    val origen: String = "",
    val codigoPaciente: String = "",
    val especialidad: String = "",
    val fecha: String = "",
    val autorizacion: AutorizacionRequest = AutorizacionRequest(),
    val paquete: JsonObject = JsonObject(emptyMap())
)

@Serializable
data class RevocacionRequest(
    val origen: String = "",
    val idAutorizacionOrigen: Int = 0
)
