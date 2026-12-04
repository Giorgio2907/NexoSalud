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
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import pe.edu.unmsm.nexosalud.servidor.database.ReferenciaRecibidaTabla
import kotlin.test.assertFalse
import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import java.time.format.DateTimeFormatter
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

    // Fecha de Lima desplazada en días: así las pruebas no dependen del día en que corren
    private fun fecha(dias: Long): String =
        ReglasAutorizacion.ahora().plusDays(dias).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    private fun cuerpo(
        id: Int = 1,
        codigo: String = "PAC-0001",
        especialidad: String = "Cardiología",
        tipoPaquete: String = "document",
        idAutorizacion: Int = 1,
        estadoAutorizacion: String = "VIGENTE",
        diasFin: Long = 30,
        finAutorizacion: String? = null
    ): String {
        val paquete = paqueteValido(codigo)
            .replace("\"type\":\"document\"", "\"type\":\"$tipoPaquete\"")
        val fin = finAutorizacion ?: fecha(diasFin)
        return """
            {"idReferenciaOrigen":$id,"origen":"CMI El Progreso","codigoPaciente":"$codigo",
             "especialidad":"$especialidad","fecha":"2026-11-27T10:00:00",
             "autorizacion":{"idAutorizacionOrigen":$idAutorizacion,"fechaInicio":"${fecha(-40)}",
               "fechaFin":"$fin","estado":"$estadoAutorizacion"},
             "paquete":$paquete}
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

    private suspend fun ApplicationTestBuilder.revocar(
        origen: String = "CMI El Progreso",
        id: Int = 1
    ) = client.post("/api/autorizaciones/revocar") {
        contentType(ContentType.Application.Json)
        setBody("""{"origen":"$origen","idAutorizacionOrigen":$id}""")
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
    fun recibeLaSolicitudRealGeneradaPorLaApp() = probar {
        val archivo = File("../contrato/solicitud-ejemplo.json")
        assertTrue(
            archivo.exists(),
            "Falta contrato/solicitud-ejemplo.json: ejecute primero las pruebas de la app"
        )

        val respuesta = enviar(archivo.readText(Charsets.UTF_8))

        assertEquals(HttpStatusCode.Created, respuesta.status)
    }

    @Test
    fun unaAutorizacionVencidaResponde403YNoGuardaNada() = probar {
        val respuesta = enviar(cuerpo(diasFin = -1))

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
        val lista = Json.parseToJsonElement(client.get("/api/referencias").bodyAsText()).jsonArray
        assertEquals(0, lista.size)
    }

    @Test
    fun unaAutorizacionRevocadaResponde403() = probar {
        val respuesta = enviar(cuerpo(estadoAutorizacion = "REVOCADA"))

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
    }

    @Test
    fun rechazaUnaAutorizacionConFechasInvalidasConUn400() = probar {
        val respuesta = enviar(cuerpo(finAutorizacion = "mañana"))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun laRespuestaIncluyeLaAutorizacionQueRespaldaLaReferencia() = probar {
        val id = idServidorDe(enviar(cuerpo(idAutorizacion = 7)).bodyAsText())

        val detalle = Json.parseToJsonElement(client.get("/api/referencias/$id").bodyAsText())
            .jsonObject["referencia"]!!.jsonObject

        assertEquals(7, detalle["autorizacionId"]!!.jsonPrimitive.int)
        assertEquals("VIGENTE", detalle["autorizacionEstado"]!!.jsonPrimitive.content)
    }

    @Test
    fun unReintentoConUnaNuevaAutorizacionActualizaLaDelServidor() = probar {
        val primera = enviar(cuerpo(idAutorizacion = 1))
        val segunda = enviar(cuerpo(idAutorizacion = 2))

        assertEquals(HttpStatusCode.Created, primera.status)
        assertEquals(HttpStatusCode.OK, segunda.status)
        val id = idServidorDe(primera.bodyAsText())
        val detalle = Json.parseToJsonElement(client.get("/api/referencias/$id").bodyAsText())
            .jsonObject["referencia"]!!.jsonObject
        assertEquals(2, detalle["autorizacionId"]!!.jsonPrimitive.int)
    }

    @Test
    fun consultarConUnaAutorizacionVencidaResponde403SinEntregarElPaquete() = probar {
        val id = idServidorDe(enviar(cuerpo()).bodyAsText())
        // Se simula el paso del tiempo: la fecha de fin queda en el pasado
        transaction {
            ReferenciaRecibidaTabla.update({ ReferenciaRecibidaTabla.id eq id }) {
                it[ReferenciaRecibidaTabla.autorizacionFin] = fecha(-1)
            }
        }

        val respuesta = client.get("/api/referencias/$id")

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
        assertFalse(respuesta.bodyAsText().contains("resourceType"))
    }

    @Test
    fun laRevocacionCortaElAccesoDelHospital() = probar {
        val id = idServidorDe(enviar(cuerpo()).bodyAsText())
        assertEquals(HttpStatusCode.OK, client.get("/api/referencias/$id").status)

        val revocacion = revocar(id = 1)

        assertEquals(HttpStatusCode.OK, revocacion.status)
        assertEquals(HttpStatusCode.Forbidden, client.get("/api/referencias/$id").status)
    }

    @Test
    fun revocarDosVecesEsSeguro() = probar {
        enviar(cuerpo())

        assertEquals(HttpStatusCode.OK, revocar(id = 1).status)
        assertEquals(HttpStatusCode.OK, revocar(id = 1).status)
    }

    @Test
    fun revocarUnaAutorizacionSinReferenciasResponde200ConCero() = probar {
        val respuesta = revocar(id = 99)

        assertEquals(HttpStatusCode.OK, respuesta.status)
        val afectadas = Json.parseToJsonElement(respuesta.bodyAsText())
            .jsonObject["afectadas"]!!.jsonPrimitive.int
        assertEquals(0, afectadas)
    }

    @Test
    fun revocarConDatosInvalidosResponde400() = probar {
        val respuesta = client.post("/api/autorizaciones/revocar") {
            contentType(ContentType.Application.Json)
            setBody("""{"origen":"","idAutorizacionOrigen":0}""")
        }

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun unReintentoConLaAutorizacionYaRevocadaSigueDenegado() = probar {
        enviar(cuerpo())
        revocar(id = 1)

        val reintento = enviar(cuerpo())

        assertEquals(HttpStatusCode.Forbidden, reintento.status)
    }

    @Test
    fun laListaMuestraElEstadoRevocadoDeLaAutorizacion() = probar {
        enviar(cuerpo())
        revocar(id = 1)

        val lista = Json.parseToJsonElement(client.get("/api/referencias").bodyAsText()).jsonArray

        assertEquals(
            "REVOCADA",
            lista[0].jsonObject["autorizacionEstado"]!!.jsonPrimitive.content
        )
    }
}
