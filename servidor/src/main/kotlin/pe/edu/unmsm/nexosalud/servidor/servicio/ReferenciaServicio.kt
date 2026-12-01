package pe.edu.unmsm.nexosalud.servidor.servicio

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import pe.edu.unmsm.nexosalud.servidor.modelo.Recepcion
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import java.time.LocalDateTime

class ReferenciaServicio(private val repositorio: ReferenciaRepositorio) {

    suspend fun recibir(request: ReferenciaRequest): Recepcion =
        repositorio.recibir(validar(request))

    // Valida y normaliza. Lanza IllegalArgumentException con un mensaje para el cliente.
    fun validar(request: ReferenciaRequest): ReferenciaRequest {
        require(request.idReferenciaOrigen > 0) {
            "El identificador de la referencia no es válido"
        }

        val origen = request.origen.trim()
        require(origen.length in 3..100) { "El establecimiento de origen es obligatorio" }

        val codigo = request.codigoPaciente.trim().uppercase()
        require(REGLA_CODIGO.matches(codigo)) { "El código del paciente no es válido" }

        val especialidad = request.especialidad.trim()
        require(especialidad.length in 3..60) { "La especialidad es obligatoria" }

        val fecha = request.fecha.trim()
        require(runCatching { LocalDateTime.parse(fecha) }.isSuccess) {
            "La fecha debe estar en formato ISO 8601"
        }

        require(esPaqueteFhir(request.paquete)) {
            "El paquete clínico debe ser un Bundle FHIR de tipo document"
        }

        return request.copy(
            origen = origen,
            codigoPaciente = codigo,
            especialidad = especialidad,
            fecha = fecha
        )
    }

    private fun esPaqueteFhir(paquete: JsonObject): Boolean =
        (paquete["resourceType"] as? JsonPrimitive)?.contentOrNull == "Bundle" &&
            (paquete["type"] as? JsonPrimitive)?.contentOrNull == "document"

    private companion object {
        // La misma regla que aplica la app al registrar un paciente
        val REGLA_CODIGO = Regex("^[A-Z0-9-]{4,20}$")
    }
}
