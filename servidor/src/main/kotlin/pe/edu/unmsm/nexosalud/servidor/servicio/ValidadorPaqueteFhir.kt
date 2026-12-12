package pe.edu.unmsm.nexosalud.servidor.servicio

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// El servidor no confía en la app: revisa el paquete antes de guardarlo.
object ValidadorPaqueteFhir {

    private const val SISTEMA_CIE10 = "http://hl7.org/fhir/sid/icd-10"
    private val DATOS_PERSONALES = listOf("name", "birthDate", "telecom", "address", "gender")

    // Revisa que el paquete FHIR tenga la estructura y el paciente correctos
    fun validar(paquete: JsonObject, codigoPaciente: String) {
        require(texto(paquete, "resourceType") == "Bundle" && texto(paquete, "type") == "document") {
            "El paquete clínico debe ser un Bundle FHIR de tipo document"
        }
        require(paquete["identifier"] is JsonObject) { "El Bundle debe tener un identifier" }
        require(!texto(paquete, "timestamp").isNullOrBlank()) { "El Bundle debe tener timestamp" }

        val entradas = (paquete["entry"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        require(entradas.isNotEmpty()) { "El Bundle no tiene entradas" }

        val recursos = entradas.map { entrada ->
            val recurso = entrada["resource"] as? JsonObject
            val url = texto(entrada, "fullUrl")
            require(recurso != null && !url.isNullOrBlank()) {
                "Cada entrada del Bundle debe tener fullUrl y resource"
            }
            url to recurso
        }

        require(tipoDe(recursos.first().second) == "Composition") {
            "La primera entrada del Bundle debe ser el Composition"
        }

        val pacientes = recursos.filter { tipoDe(it.second) == "Patient" }
        require(pacientes.size == 1) { "El Bundle debe tener exactamente un Patient" }
        require(recursos.count { tipoDe(it.second) == "Organization" } == 1) {
            "El Bundle debe tener exactamente una Organization"
        }

        // Anonimización: el Patient no puede traer datos de identificación personal
        val patient = pacientes.single().second
        DATOS_PERSONALES.forEach { campo ->
            require(campo !in patient) {
                "El Patient no debe incluir datos de identificación personal ($campo)"
            }
        }
        val identificador = (patient["identifier"] as? JsonArray)?.firstOrNull() as? JsonObject
        require(texto(identificador, "value")?.uppercase() == codigoPaciente) {
            "El código del Patient no coincide con el de la referencia"
        }

        // Composition
        val composition = recursos.first().second
        listOf("status", "date", "title").forEach { campo ->
            require(!texto(composition, campo).isNullOrBlank()) { "El Composition debe tener $campo" }
        }
        require(composition["type"] is JsonObject) { "El Composition debe tener type" }

        val urls = recursos.map { it.first }.toSet()
        val sujeto = texto(composition["subject"] as? JsonObject, "reference")
        require(sujeto == pacientes.single().first) {
            "El Composition debe referirse al Patient del Bundle"
        }
        (composition["section"] as? JsonArray).orEmpty().forEach { seccion ->
            ((seccion as? JsonObject)?.get("entry") as? JsonArray).orEmpty().forEach { ref ->
                val destino = texto(ref as? JsonObject, "reference")
                require(destino != null && destino in urls) {
                    "Una sección del Composition referencia un recurso que no está en el Bundle"
                }
            }
        }

        // RF03: el diagnóstico CIE-10 es obligatorio
        val conCie10 = recursos.map { it.second }
            .filter { tipoDe(it) == "Condition" }
            .any { condition ->
                val codificaciones = ((condition["code"] as? JsonObject)?.get("coding") as? JsonArray)
                    .orEmpty().mapNotNull { it as? JsonObject }
                codificaciones.any {
                    texto(it, "system") == SISTEMA_CIE10 && !texto(it, "code").isNullOrBlank()
                }
            }
        require(conCie10) { "El resumen debe incluir al menos un diagnóstico codificado en CIE-10" }
    }

    // Lee un campo de texto de un objeto JSON
    private fun texto(objeto: JsonObject?, clave: String): String? =
        (objeto?.get(clave) as? JsonPrimitive)?.contentOrNull

    // Devuelve el tipo de recurso FHIR de un objeto
    private fun tipoDe(recurso: JsonObject?): String? = texto(recurso, "resourceType")
}
