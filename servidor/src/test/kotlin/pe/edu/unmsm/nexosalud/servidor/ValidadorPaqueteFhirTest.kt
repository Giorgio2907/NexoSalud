package pe.edu.unmsm.nexosalud.servidor

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import pe.edu.unmsm.nexosalud.servidor.servicio.ValidadorPaqueteFhir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ValidadorPaqueteFhirTest {

    private fun paquete(texto: String = paqueteValido()): JsonObject =
        Json.parseToJsonElement(texto).jsonObject

    // Asegura que el replace sí cambió algo (si no, la prueba no probaría nada)
    private fun cambiar(buscar: String, poner: String): String {
        val texto = paqueteValido().replace(buscar, poner)
        assertNotEquals(paqueteValido(), texto)
        return texto
    }

    @Test
    fun aceptaUnPaqueteValido() {
        ValidadorPaqueteFhir.validar(paquete(), "PAC-0001")
    }

    @Test
    fun rechazaSiLaPrimeraEntradaNoEsElComposition() {
        val texto = cambiar("\"resourceType\":\"Composition\"", "\"resourceType\":\"Observation\"")
        assertFailsWith<IllegalArgumentException> {
            ValidadorPaqueteFhir.validar(paquete(texto), "PAC-0001")
        }
    }

    @Test
    fun rechazaUnPatientConDatosPersonales() {
        val texto = cambiar(
            "\"resourceType\":\"Patient\"",
            "\"resourceType\":\"Patient\",\"name\":[{\"text\":\"Juan Perez\"}]"
        )
        assertFailsWith<IllegalArgumentException> {
            ValidadorPaqueteFhir.validar(paquete(texto), "PAC-0001")
        }
    }

    @Test
    fun rechazaSiElCodigoDelPatientNoCoincideConLaReferencia() {
        assertFailsWith<IllegalArgumentException> {
            ValidadorPaqueteFhir.validar(paquete(), "PAC-9999")
        }
    }

    @Test
    fun rechazaSiNoHayUnDiagnosticoCie10() {
        val texto = cambiar("http://hl7.org/fhir/sid/icd-10", "http://example.org/otro")
        assertFailsWith<IllegalArgumentException> {
            ValidadorPaqueteFhir.validar(paquete(texto), "PAC-0001")
        }
    }

    @Test
    fun rechazaUnaSeccionQueReferenciaUnRecursoInexistente() {
        val texto = cambiar(
            "\"entry\":[{\"reference\":\"urn:uuid:44444444-4444-4444-4444-444444444444\"}]",
            "\"entry\":[{\"reference\":\"urn:uuid:99999999-9999-9999-9999-999999999999\"}]"
        )
        assertFailsWith<IllegalArgumentException> {
            ValidadorPaqueteFhir.validar(paquete(texto), "PAC-0001")
        }
    }

    @Test
    fun aceptaElPaqueteGeneradoPorLaApp() {
        val archivo = File("../contrato/paquete-ejemplo.json")
        assertTrue(
            archivo.exists(),
            "Falta contrato/paquete-ejemplo.json: ejecute primero las pruebas de la app"
        )
        ValidadorPaqueteFhir.validar(paquete(archivo.readText(Charsets.UTF_8)), "PAC-0001")
    }
}
