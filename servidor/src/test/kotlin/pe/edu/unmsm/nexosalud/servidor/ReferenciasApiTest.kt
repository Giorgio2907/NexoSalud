package pe.edu.unmsm.nexosalud.servidor

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pe.edu.unmsm.nexosalud.servidor.database.DatabaseFactory
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReferenciasApiTest {

    @BeforeTest
    fun prepararBaseTemporal() {
        val archivo = File.createTempFile("nexo-servidor-", ".db")
        archivo.deleteOnExit()
        DatabaseFactory.init(archivo.absolutePath)
    }

    private fun cuerpo(
        id: Int = 1,
        codigo: String = "PAC-0001",
        especialidad: String = "Cardiología",
        tipoPaquete: String = "document"
    ): String {
        val paquete = paqueteValido(codigo)
            .replace("\"type\":\"document\"", "\"type\":\"$tipoPaquete\"")
        return """
            {"idReferenciaOrigen":$id,"origen":"CMI El Progreso","codigoPaciente":"$codigo",
             "especialidad":"$especialidad","fecha":"2026-11-27T10:00:00","paquete":$paquete}
        """.trimIndent()
    }

    // "environment { config = ... }" evita que la prueba cargue application.yaml
    // y los módulos se instalen dos veces
    private fun probar(bloque: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        environment { config = MapApplicationConfig() }
        application {
            configurarSerializacion()
            configureRouting()
        }
        bloque()
    }

    private suspend fun ApplicationTestBuilder.enviar(json: String) =
        client.post("/api/referencias") {
            contentType(ContentType.Application.Json)
            setBody(json)
        }

    private fun idServidorDe(texto: String): Int =
        Json.parseToJsonElement(texto).jsonObject["idServidor"]!!.jsonPrimitive.int

    @Test
    fun recibeUnaReferenciaNuevaYResponde201() = probar {
        val respuesta = enviar(cuerpo())
        assertEquals(HttpStatusCode.Created, respuesta.status)
        assertEquals(1, idServidorDe(respuesta.bodyAsText()))
    }

    @Test
    fun elReintentoNoDuplicaYResponde200ConElMismoId() = probar {
        val primera = enviar(cuerpo())
        val segunda = enviar(cuerpo())
        assertEquals(HttpStatusCode.Created, primera.status)
        assertEquals(HttpStatusCode.OK, segunda.status)
        assertEquals(idServidorDe(primera.bodyAsText()), idServidorDe(segunda.bodyAsText()))

        val lista = client.get("/api/referencias").bodyAsText()
        assertEquals(1, Json.parseToJsonElement(lista).jsonArray.size)
    }

    @Test
    fun unaMismaReferenciaConOtrosDatosResponde409() = probar {
        enviar(cuerpo())
        val respuesta = enviar(cuerpo(especialidad = "Neurología"))
        assertEquals(HttpStatusCode.Conflict, respuesta.status)
    }

    @Test
    fun rechazaUnCodigoDePacienteConEspacios() = probar {
        val respuesta = enviar(cuerpo(codigo = "JUAN PEREZ"))
        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun rechazaUnPaqueteQueNoEsUnBundleDocument() = probar {
        val respuesta = enviar(cuerpo(tipoPaquete = "message"))
        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun rechazaUnJsonMalformado() = probar {
        val respuesta = enviar("esto no es json")
        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun consultaLaReferenciaConSuPaquete() = probar {
        val id = idServidorDe(enviar(cuerpo()).bodyAsText())
        val respuesta = client.get("/api/referencias/$id")
        assertEquals(HttpStatusCode.OK, respuesta.status)

        val json = Json.parseToJsonElement(respuesta.bodyAsText()).jsonObject
        assertEquals("PAC-0001", json["referencia"]!!.jsonObject["codigoPaciente"]!!.jsonPrimitive.content)
        assertEquals("Bundle", json["paquete"]!!.jsonObject["resourceType"]!!.jsonPrimitive.content)
    }

    @Test
    fun unaReferenciaInexistenteResponde404() = probar {
        assertEquals(HttpStatusCode.NotFound, client.get("/api/referencias/999").status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/api/referencias/abc").status)
    }

    @Test
    fun laListaIncluyeLasReferenciasRecibidas() = probar {
        enviar(cuerpo(id = 1))
        enviar(cuerpo(id = 2, especialidad = "Neurología"))
        val lista = Json.parseToJsonElement(client.get("/api/referencias").bodyAsText()).jsonArray
        assertEquals(2, lista.size)
    }

    @Test
    fun saludResponde200() = probar {
        val respuesta = client.get("/salud")
        assertEquals(HttpStatusCode.OK, respuesta.status)
        assertTrue(respuesta.bodyAsText().contains("OK"))
    }

    @Test
    fun recibeElPaqueteRealGeneradoPorLaApp() = probar {
        val archivo = File("../contrato/paquete-ejemplo.json")
        assertTrue(
            archivo.exists(),
            "Falta contrato/paquete-ejemplo.json: ejecute primero las pruebas de la app"
        )
        val cuerpo = """
            {"idReferenciaOrigen":1,"origen":"CMI El Progreso","codigoPaciente":"PAC-0001",
             "especialidad":"Cardiología","fecha":"2026-11-27T10:00:00",
             "paquete":${archivo.readText(Charsets.UTF_8)}}
        """.trimIndent()
        val respuesta = enviar(cuerpo)
        assertEquals(HttpStatusCode.Created, respuesta.status)
    }
}
