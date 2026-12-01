package pe.edu.unmsm.nexosalud

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.fhir.LectorPaqueteFhir
import pe.edu.unmsm.nexosalud.data.fhir.PaqueteFhir
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenConItems
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem

class LectorPaqueteFhirTest {

    private val paciente =
        PacienteEntity(id = 1, codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")

    private val cmi =
        EstablecimientoEntity(id = 1, nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)

    private fun item(id: Int, tipo: String, texto: String, cie10: String? = null) = ItemClinicoEntity(
        id = id, idResumen = 1, codigoCie10 = cie10, tipo = tipo,
        descripcion = texto, fechaRegistro = "2026-11-27T09:00:00"
    )

    private fun paquete(vararg items: ItemClinicoEntity): JsonObject = PaqueteFhir.construir(
        paciente,
        cmi,
        ResumenConItems(
            ResumenClinicoEntity(
                id = 1, idPaciente = 1, idEstablecimientoOrigen = 1,
                fechaGeneracion = "2026-11-27T09:00:00"
            ),
            items.toList()
        )
    )

    @Test
    fun leeLoQueConstruyePaqueteFhir() {
        val bundle = paquete(
            item(1, TipoItem.DIAGNOSTICO, "Hipertensión esencial", "I10"),
            item(2, TipoItem.ALERGIA, "Penicilina"),
            item(3, TipoItem.MEDICAMENTO, "Enalapril 10 mg"),
            item(4, TipoItem.RESULTADO, "Hemoglobina 11 g/dL")
        )
        val resumen = LectorPaqueteFhir.leer(bundle)

        assertEquals("PAC-0001", resumen.codigoPaciente)
        assertEquals("CMI El Progreso", resumen.establecimiento)
        assertEquals("27/11/2026 09:00", resumen.fecha)
        assertEquals("I10", resumen.diagnosticos.single().codigo)
        assertEquals("Hipertensión esencial", resumen.diagnosticos.single().texto)
        assertEquals(listOf("Penicilina"), resumen.alergias)
        assertEquals(listOf("Enalapril 10 mg"), resumen.medicamentos)
        assertEquals(listOf("Hemoglobina 11 g/dL"), resumen.resultados)
    }

    @Test
    fun unResumenSoloConDiagnosticoDejaVaciasLasDemasListas() {
        val resumen = LectorPaqueteFhir.leer(
            paquete(item(1, TipoItem.DIAGNOSTICO, "Hipertensión esencial", "I10"))
        )
        assertEquals(1, resumen.diagnosticos.size)
        assertTrue(resumen.alergias.isEmpty())
        assertTrue(resumen.medicamentos.isEmpty())
        assertTrue(resumen.resultados.isEmpty())
    }

    @Test
    fun rechazaUnPaqueteQueNoEsUnBundle() {
        val noEsBundle = buildJsonObject { put("resourceType", "Patient") }
        assertThrows(IllegalArgumentException::class.java) {
            LectorPaqueteFhir.leer(noEsBundle)
        }
    }

    @Test
    fun rechazaUnPaqueteSinPatient() {
        val sinPatient = Json.parseToJsonElement(
            """{"resourceType":"Bundle","type":"document","entry":[
               {"fullUrl":"urn:uuid:1","resource":{"resourceType":"Composition"}}]}"""
        ).jsonObject
        assertThrows(IllegalArgumentException::class.java) {
            LectorPaqueteFhir.leer(sinPatient)
        }
    }

    @Test
    fun ignoraLosRecursosQueNoConoce() {
        val conExtras = Json.parseToJsonElement(
            """{"resourceType":"Bundle","type":"document","entry":[
               {"fullUrl":"urn:uuid:1","resource":{"resourceType":"Composition","date":"2026-11-27T09:00:00-05:00"}},
               {"fullUrl":"urn:uuid:2","resource":{"resourceType":"Patient","identifier":[{"value":"PAC-0002"}]}},
               {"fullUrl":"urn:uuid:3","resource":{"resourceType":"Device"}}]}"""
        ).jsonObject
        val resumen = LectorPaqueteFhir.leer(conExtras)
        assertEquals("PAC-0002", resumen.codigoPaciente)
        assertTrue(resumen.diagnosticos.isEmpty())
    }
}
