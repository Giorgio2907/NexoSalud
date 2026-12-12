package pe.edu.unmsm.nexosalud.data.fhir

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class DatoFhir(val codigo: String?, val texto: String)

data class ResumenFhir(
    val codigoPaciente: String,
    val establecimiento: String,
    val fecha: String,
    val diagnosticos: List<DatoFhir>,
    val alergias: List<String>,
    val medicamentos: List<String>,
    val resultados: List<String>
)

// Hace lo contrario de PaqueteFhir.construir: lee el Bundle y devuelve un resumen.
object LectorPaqueteFhir {

    // Lee un Bundle FHIR y extrae el paciente y su resumen clínico
    fun leer(paquete: JsonObject): ResumenFhir {
        require(texto(paquete, "resourceType") == "Bundle") { "El paquete no es un Bundle" }

        val recursos = lista(paquete, "entry").mapNotNull { it["resource"] as? JsonObject }
        // Filtra los recursos del paquete por su tipo
        fun de(tipo: String) = recursos.filter { texto(it, "resourceType") == tipo }

        val paciente = de("Patient").firstOrNull()
            ?: throw IllegalArgumentException("El paquete no tiene Patient")
        val composition = de("Composition").firstOrNull()
            ?: throw IllegalArgumentException("El paquete no tiene Composition")
        val codigoPaciente = texto(lista(paciente, "identifier").firstOrNull(), "value")
            ?: throw IllegalArgumentException("El Patient no tiene código")

        val fecha = texto(composition, "date") ?: texto(paquete, "timestamp").orEmpty()

        val diagnosticos = de("Condition").map { condition ->
            val code = condition["code"] as? JsonObject
            val coding = lista(code, "coding").firstOrNull()
            DatoFhir(
                codigo = texto(coding, "code"),
                texto = texto(coding, "display") ?: texto(code, "text") ?: "Sin descripción"
            )
        }

        return ResumenFhir(
            codigoPaciente = codigoPaciente,
            establecimiento = texto(de("Organization").firstOrNull(), "name").orEmpty(),
            fecha = fechaLegible(fecha),
            diagnosticos = diagnosticos,
            alergias = de("AllergyIntolerance")
                .mapNotNull { texto(it["code"] as? JsonObject, "text") },
            medicamentos = de("MedicationStatement")
                .mapNotNull { texto(it["medicationCodeableConcept"] as? JsonObject, "text") },
            resultados = de("Observation").mapNotNull { texto(it, "valueString") }
        )
    }

    // Lee un campo de texto de un objeto JSON
    private fun texto(objeto: JsonObject?, clave: String): String? =
        (objeto?.get(clave) as? JsonPrimitive)?.contentOrNull

    // Lee un arreglo de objetos de un objeto JSON
    private fun lista(objeto: JsonObject?, clave: String): List<JsonObject> =
        (objeto?.get(clave) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

    // El paquete trae fechas con zona (-05:00); en pantalla se muestran como dd/MM/yyyy HH:mm
    private fun fechaLegible(fecha: String): String =
        runCatching {
            OffsetDateTime.parse(fecha).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        }.getOrDefault(fecha)
}
