package pe.edu.unmsm.nexosalud.servidor

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ValidacionApiTest {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    private suspend fun ApplicationTestBuilder.enviarComoCmi(json: String) =
        client.post("/api/referencias") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenDe("admin.cmi"))
            setBody(json)
        }

    @Test
    fun unIntentoDeInyeccionSqlEnElCodigoDelPacienteSeRechazaConUn400() = probarApi {
        val respuesta = enviarComoCmi(solicitudJson(codigo = "1 OR 1=1"))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun unTextoConSqlSeGuardaTalCualYNoRompeLaBaseDeDatos() = probarApi {
        val ataque = "'; DROP TABLE referencia_recibida; --"

        val envio = enviarComoCmi(solicitudJson(especialidad = ataque))
        assertEquals(HttpStatusCode.Created, envio.status)

        // La tabla sigue existiendo y el texto se guardó literal: las consultas van parametrizadas
        val lista = Json.parseToJsonElement(
            client.get("/api/referencias") { bearerAuth(tokenDe("admin.hospital")) }.bodyAsText()
        ).jsonArray
        assertEquals(1, lista.size)
        assertEquals(ataque, lista[0].jsonObject["especialidad"]!!.jsonPrimitive.content)
    }

    @Test
    fun elLoginConInyeccionSqlNoEntra() = probarApi {
        val enElUsuario = iniciarSesion("admin.cmi' OR '1'='1", "x")
        val enLaClave = iniciarSesion("admin.cmi", "' OR '1'='1")

        assertEquals(HttpStatusCode.Unauthorized, enElUsuario.status)
        assertEquals(HttpStatusCode.Unauthorized, enLaClave.status)
    }

    @Test
    fun unTipoDeDatoIncorrectoResponde400() = probarApi {
        // El identificador debe ser un número, no un texto
        val respuesta = enviarComoCmi(solicitudJson(idReferenciaTexto = "\"abc\""))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun unaEspecialidadDemasiadoLargaResponde400() = probarApi {
        val respuesta = enviarComoCmi(solicitudJson(especialidad = "A".repeat(61)))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }
}