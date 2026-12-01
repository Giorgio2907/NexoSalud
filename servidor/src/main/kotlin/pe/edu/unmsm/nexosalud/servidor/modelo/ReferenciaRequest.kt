package pe.edu.unmsm.nexosalud.servidor.modelo

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ReferenciaRequest(
    val idReferenciaOrigen: Int = 0,
    val origen: String = "",
    val codigoPaciente: String = "",
    val especialidad: String = "",
    val fecha: String = "",
    val paquete: JsonObject = JsonObject(emptyMap())
)
