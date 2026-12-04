package pe.edu.unmsm.nexosalud

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.fhir.PaqueteFhir
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenConItems
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.remote.AutorizacionRequest
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaRequest
import java.io.File

class PaqueteFhirTest {

    private val paciente =
        PacienteEntity(id = 1, codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")

    private val cmi =
        EstablecimientoEntity(id = 1, nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)

    private val diagnostico = ItemClinicoEntity(
        id = 1, idResumen = 1, codigoCie10 = "I10", tipo = TipoItem.DIAGNOSTICO,
        descripcion = "Hipertensión esencial", fechaRegistro = "2026-11-27T09:00:00"
    )

    private fun extra(id: Int, tipo: String, texto: String) = ItemClinicoEntity(
        id = id, idResumen = 1, tipo = tipo, descripcion = texto, fechaRegistro = "2026-11-27T09:00:00"
    )

    private fun resumen(vararg extras: ItemClinicoEntity) = ResumenConItems(
        resumen = ResumenClinicoEntity(
            id = 1, idPaciente = 1, idEstablecimientoOrigen = 1, fechaGeneracion = "2026-11-27T09:00:00"
        ),
        items = listOf(diagnostico) + extras
    )

    private fun construir(vararg extras: ItemClinicoEntity) =
        PaqueteFhir.construir(paciente, cmi, resumen(*extras))

    private fun entradas(p: JsonObject) = p["entry"]!!.jsonArray.map { it.jsonObject }

    private fun recursos(p: JsonObject, tipo: String) =
        entradas(p).map { it["resource"]!!.jsonObject }
            .filter { it["resourceType"]!!.jsonPrimitive.content == tipo }

    @Test
    fun esUnBundleDocumentYElPrimerRecursoEsElComposition() {
        val p = construir()
        assertEquals("Bundle", p["resourceType"]!!.jsonPrimitive.content)
        assertEquals("document", p["type"]!!.jsonPrimitive.content)
        val primero = entradas(p)[0]["resource"]!!.jsonObject
        assertEquals("Composition", primero["resourceType"]!!.jsonPrimitive.content)
        val codigo = primero["type"]!!.jsonObject["coding"]!!.jsonArray[0].jsonObject["code"]!!
        assertEquals("60591-5", codigo.jsonPrimitive.content)
    }

    @Test
    fun elPatientSoloLlevaElCodigoAnonimizado() {
        val patient = recursos(construir(), "Patient").single()
        val valor = patient["identifier"]!!.jsonArray[0].jsonObject["value"]!!.jsonPrimitive.content
        assertEquals("PAC-0001", valor)
        assertFalse("name" in patient)
        assertFalse("birthDate" in patient)
        assertFalse("telecom" in patient)
        assertFalse("address" in patient)
    }

    @Test
    fun elDiagnosticoUsaElSistemaCie10() {
        val condition = recursos(construir(), "Condition").single()
        val coding = condition["code"]!!.jsonObject["coding"]!!.jsonArray[0].jsonObject
        assertEquals(PaqueteFhir.SISTEMA_CIE10, coding["system"]!!.jsonPrimitive.content)
        assertEquals("I10", coding["code"]!!.jsonPrimitive.content)
    }

    @Test
    fun mapeaAlergiaMedicamentoYResultadoASuRecurso() {
        val p = construir(
            extra(2, TipoItem.ALERGIA, "Penicilina"),
            extra(3, TipoItem.MEDICAMENTO, "Enalapril 10 mg"),
            extra(4, TipoItem.RESULTADO, "Hemoglobina 11 g/dL")
        )
        assertEquals(1, recursos(p, "AllergyIntolerance").size)
        assertEquals(1, recursos(p, "MedicationStatement").size)
        assertEquals(1, recursos(p, "Observation").size)
    }

    @Test
    fun lasReferenciasDelCompositionApuntanAEntradasQueExisten() {
        val p = construir(extra(2, TipoItem.ALERGIA, "Penicilina"))
        val urls = entradas(p).map { it["fullUrl"]!!.jsonPrimitive.content }.toSet()
        val composition = recursos(p, "Composition").single()
        val sujeto = composition["subject"]!!.jsonObject["reference"]!!.jsonPrimitive.content
        assertTrue(sujeto in urls)
        composition["section"]!!.jsonArray.forEach { seccion ->
            seccion.jsonObject["entry"]!!.jsonArray.forEach { ref ->
                assertTrue(ref.jsonObject["reference"]!!.jsonPrimitive.content in urls)
            }
        }
    }

    @Test
    fun noCreaSeccionesVacias() {
        val composition = recursos(construir(), "Composition").single()
        val secciones = composition["section"]!!.jsonArray
        assertEquals(1, secciones.size)
        assertEquals(
            "Condiciones del paciente",
            secciones[0].jsonObject["title"]!!.jsonPrimitive.content
        )
    }

    @Test
    fun lasFechasLlevanElDesplazamientoDeLima() {
        val p = construir()
        assertEquals("2026-11-27T09:00:00-05:00", p["timestamp"]!!.jsonPrimitive.content)
    }

    @Test
    fun elMismoResumenGeneraSiempreElMismoPaquete() {
        assertEquals(construir(), construir())
    }

    // Contrato entre la app y el servidor: el servidor valida este archivo en sus pruebas
    @Test
    fun generaElPaqueteDeEjemploQueValidaElServidor() {
        val paquete = construir(
            extra(2, TipoItem.ALERGIA, "Penicilina"),
            extra(3, TipoItem.MEDICAMENTO, "Enalapril 10 mg"),
            extra(4, TipoItem.RESULTADO, "Hemoglobina 11 g/dL")
        )
        // Las pruebas locales corren dentro de app/, así que ../contrato queda en la raíz
        val carpeta = File("../contrato").also { it.mkdirs() }
        val archivo = File(carpeta, "paquete-ejemplo.json")
        archivo.writeText(
            Json { prettyPrint = true }.encodeToString(JsonElement.serializer(), paquete) + "\n",
            Charsets.UTF_8
        )
        assertTrue(archivo.exists())
    }

    // Contrato: la SOLICITUD COMPLETA que arma la app y que el servidor valida en sus pruebas.
    // La fecha de fin es lejana para que el ejemplo no caduque.
    @Test
    fun generaLaSolicitudDeEjemploQueValidaElServidor() {
        val solicitud = ReferenciaRequest(
            idReferenciaOrigen = 1,
            origen = "CMI El Progreso",
            codigoPaciente = "PAC-0001",
            especialidad = "Cardiología",
            fecha = "2026-11-27T10:00:00",
            autorizacion = AutorizacionRequest(
                idAutorizacionOrigen = 1,
                fechaInicio = "2026-11-27T10:00:00",
                fechaFin = "2099-12-31T23:59:59",
                estado = "VIGENTE"
            ),
            paquete = construir(
                extra(2, TipoItem.ALERGIA, "Penicilina"),
                extra(3, TipoItem.MEDICAMENTO, "Enalapril 10 mg")
            )
        )
        val carpeta = File("../contrato").also { it.mkdirs() }
        val archivo = File(carpeta, "solicitud-ejemplo.json")

        archivo.writeText(
            Json { prettyPrint = true }.encodeToString(ReferenciaRequest.serializer(), solicitud),
            Charsets.UTF_8
        )

        assertTrue(archivo.exists())
    }

    @Test
    fun losIdentificadoresSonUuidValidosQueNoDependenDeMd5() {
        val p = construir(extra(2, TipoItem.ALERGIA, "Penicilina"))
        val formato = Regex(
            "^urn:uuid:[0-9a-f]{8}-[0-9a-f]{4}-8[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$"
        )

        assertTrue(entradas(p).all { formato.matches(it["fullUrl"]!!.jsonPrimitive.content) })
    }
}
