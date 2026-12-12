package pe.edu.unmsm.nexosalud.data.fhir

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenConItems
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

// Arma el resumen clínico como un Bundle FHIR de tipo "document" (subconjunto).
object PaqueteFhir {

    const val SISTEMA_CIE10 = "http://hl7.org/fhir/sid/icd-10"
    private const val SISTEMA_LOINC = "http://loinc.org"
    private const val SISTEMA_PACIENTE = "urn:nexosalud:codigoanonimizado"
    private const val SISTEMA_DOCUMENTO = "urn:nexosalud:resumen"
    private val ZONA_LIMA = ZoneOffset.ofHours(-5)

    private data class Seccion(
        val tipo: String,
        val titulo: String,
        val codigo: String,
        val nombreLoinc: String
    )

    private val SECCIONES = listOf(
        Seccion(TipoItem.DIAGNOSTICO, "Condiciones del paciente", "11450-4", "Problem list - Reported"),
        Seccion(TipoItem.ALERGIA, "Alergias e intolerancias", "48765-2", "Allergies and adverse reactions Document"),
        Seccion(TipoItem.MEDICAMENTO, "Medicación", "10160-0", "History of Medication use Narrative"),
        Seccion(TipoItem.RESULTADO, "Resultados relevantes", "30954-2", "Relevant diagnostic tests/laboratory data Narrative")
    )

    private class Recurso(val url: String, val json: JsonObject, val tipo: String)

    // Construye el Bundle FHIR con el paciente, el establecimiento y el resumen
    fun construir(
        paciente: PacienteEntity,
        establecimiento: EstablecimientoEntity,
        resumen: ResumenConItems
    ): JsonObject {
        val urlPaciente = urn("paciente-${paciente.id}")
        val urlOrganizacion = urn("organizacion-${establecimiento.id}")
        val urlComposition = urn("composition-${resumen.resumen.id}")
        val fecha = fechaFhir(resumen.resumen.fechaGeneracion)

        val recursos = resumen.items.sortedBy { it.id }.map { item ->
            Recurso(urn("item-${item.id}"), recursoDe(item, urlPaciente, fecha), item.tipo)
        }

        // Una sección por tipo, y solo si tiene datos (no se crean secciones vacías)
        val secciones = SECCIONES.mapNotNull { seccion ->
            val delTipo = recursos.filter { it.tipo == seccion.tipo }
            if (delTipo.isEmpty()) null else buildJsonObject {
                put("title", seccion.titulo)
                put("code", codificacion(SISTEMA_LOINC, seccion.codigo, seccion.nombreLoinc))
                put("entry", JsonArray(delTipo.map { referencia(it.url) }))
            }
        }

        val composition = buildJsonObject {
            put("resourceType", "Composition")
            put("status", "final")
            put("type", codificacion(SISTEMA_LOINC, "60591-5", "Patient summary Document"))
            put("subject", referencia(urlPaciente))
            put("date", fecha)
            putJsonArray("author") { add(referencia(urlOrganizacion)) }
            put("title", "Resumen clínico del paciente")
            put("custodian", referencia(urlOrganizacion))
            put("section", JsonArray(secciones))
        }

        // Solo el código anonimizado: nunca nombre, DNI ni fecha de nacimiento
        val patient = buildJsonObject {
            put("resourceType", "Patient")
            putJsonArray("identifier") {
                add(buildJsonObject {
                    put("system", SISTEMA_PACIENTE)
                    put("value", paciente.codigoAnonimo)
                })
            }
        }

        val organization = buildJsonObject {
            put("resourceType", "Organization")
            put("name", establecimiento.nombre)
        }

        val entradas = listOf(
            entrada(urlComposition, composition),
            entrada(urlPaciente, patient),
            entrada(urlOrganizacion, organization)
        ) + recursos.map { entrada(it.url, it.json) }

        return buildJsonObject {
            put("resourceType", "Bundle")
            put("type", "document")
            put("identifier", buildJsonObject {
                put("system", SISTEMA_DOCUMENTO)
                put("value", "${establecimiento.id}-${resumen.resumen.id}")
            })
            put("timestamp", fecha)
            put("entry", JsonArray(entradas))
        }
    }

    // Convierte un ítem clínico en su recurso FHIR (Condition, MedicationStatement, etc.)
    private fun recursoDe(item: ItemClinicoEntity, urlPaciente: String, fecha: String): JsonObject =
        when (item.tipo) {
            TipoItem.DIAGNOSTICO -> buildJsonObject {
                put("resourceType", "Condition")
                put(
                    "clinicalStatus",
                    codificacion("http://terminology.hl7.org/CodeSystem/condition-clinical", "active")
                )
                put(
                    "verificationStatus",
                    codificacion("http://terminology.hl7.org/CodeSystem/condition-ver-status", "confirmed")
                )
                put("code", buildJsonObject {
                    putJsonArray("coding") {
                        add(buildJsonObject {
                            put("system", SISTEMA_CIE10)
                            put("code", item.codigoCie10.orEmpty())
                            put("display", item.descripcion)
                        })
                    }
                    put("text", item.descripcion)
                })
                put("subject", referencia(urlPaciente))
                put("recordedDate", fecha)
            }

            TipoItem.ALERGIA -> buildJsonObject {
                put("resourceType", "AllergyIntolerance")
                put(
                    "clinicalStatus",
                    codificacion("http://terminology.hl7.org/CodeSystem/allergyintolerance-clinical", "active")
                )
                put(
                    "verificationStatus",
                    codificacion("http://terminology.hl7.org/CodeSystem/allergyintolerance-verification", "confirmed")
                )
                put("code", buildJsonObject { put("text", item.descripcion) })
                put("patient", referencia(urlPaciente))
                put("recordedDate", fecha)
            }

            TipoItem.MEDICAMENTO -> buildJsonObject {
                put("resourceType", "MedicationStatement")
                put("status", "active")
                put("medicationCodeableConcept", buildJsonObject { put("text", item.descripcion) })
                put("subject", referencia(urlPaciente))
                put("dateAsserted", fecha)
            }

            TipoItem.RESULTADO -> buildJsonObject {
                put("resourceType", "Observation")
                put("status", "final")
                put("code", buildJsonObject { put("text", "Resultado relevante") })
                put("subject", referencia(urlPaciente))
                put("effectiveDateTime", fecha)
                put("valueString", item.descripcion)
            }

            else -> throw IllegalArgumentException("Tipo de dato clínico no soportado: ${item.tipo}")
        }

    // Arma una entrada del Bundle con su URL y su recurso
    private fun entrada(url: String, recurso: JsonObject) = buildJsonObject {
        put("fullUrl", url)
        put("resource", recurso)
    }

    // Arma una referencia FHIR a otro recurso
    private fun referencia(url: String) = buildJsonObject { put("reference", url) }

    // Arma un CodeableConcept con sistema, código y nombre
    private fun codificacion(sistema: String, codigo: String, nombre: String? = null) = buildJsonObject {
        putJsonArray("coding") {
            add(buildJsonObject {
                put("system", sistema)
                put("code", codigo)
                if (nombre != null) put("display", nombre)
            })
        }
    }

    // Mismo texto, mismo UUID: un reintento genera el mismo paquete.
    // Se deriva de SHA-256 (no de MD5, que usa UUID.nameUUIDFromBytes).
    private fun urn(clave: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(clave.toByteArray(Charsets.UTF_8))
        hash[6] = ((hash[6].toInt() and 0x0f) or 0x80).toByte()   // versión 8: UUID personalizado
        hash[8] = ((hash[8].toInt() and 0x3f) or 0x80).toByte()   // variante estándar
        val buffer = ByteBuffer.wrap(hash)
        return "urn:uuid:" + UUID(buffer.long, buffer.long)
    }

    // Las fechas de la app no llevan zona; FHIR exige el desplazamiento si hay hora
    private fun fechaFhir(iso: String): String =
        runCatching {
            LocalDateTime.parse(iso).atOffset(ZONA_LIMA).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        }.getOrDefault(iso)
}
