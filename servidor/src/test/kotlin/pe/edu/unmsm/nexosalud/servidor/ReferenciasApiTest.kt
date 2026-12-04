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
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import pe.edu.unmsm.nexosalud.servidor.database.ReferenciaRecibidaTabla
import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import java.io.File
import java.time.format.DateTimeFormatter
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReferenciasApiTest {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    // Fecha de Lima desplazada en días: las pruebas no dependen del día en que corren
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

    // Cada llamada se identifica con la cuenta que corresponde a su rol
    private suspend fun ApplicationTestBuilder.enviar(json: String) =
        client.post("/api/referencias") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenDe("admin.cmi"))
            setBody(json)
        }

    private suspend fun ApplicationTestBuilder.consultar(ruta: String) =
        client.get(ruta) { bearerAuth(tokenDe("admin.hospital")) }

    private suspend fun ApplicationTestBuilder.revocar(
        origen: String = "CMI El Progreso",
        id: Int = 1
    ) = client.post("/api/autorizaciones/revocar") {
        contentType(ContentType.Application.Json)
        bearerAuth(tokenDe("admin.cmi"))
        setBody("""{"origen":"$origen","idAutorizacionOrigen":$id}""")
    }

    private fun idServidorDe(texto: String): Int =
        Json.parseToJsonElement(texto).jsonObject["idServidor"]!!.jsonPrimitive.int

    @Test
    fun recibeUnaReferenciaNuevaYResponde201() = probarApi {
        val respuesta = enviar(cuerpo())

        assertEquals(HttpStatusCode.Created, respuesta.status)
        assertEquals(1, idServidorDe(respuesta.bodyAsText()))
    }

    @Test
    fun elReintentoNoDuplicaYResponde200ConElMismoId() = probarApi {
        val primera = enviar(cuerpo())
        val segunda = enviar(cuerpo())

        assertEquals(HttpStatusCode.Created, primera.status)
        assertEquals(HttpStatusCode.OK, segunda.status)
        assertEquals(idServidorDe(primera.bodyAsText()), idServidorDe(segunda.bodyAsText()))

        val lista = consultar("/api/referencias").bodyAsText()
        assertEquals(1, Json.parseToJsonElement(lista).jsonArray.size)
    }

    @Test
    fun unaMismaReferenciaConOtrosDatosResponde409() = probarApi {
        enviar(cuerpo())

        val respuesta = enviar(cuerpo(especialidad = "Neurología"))

        assertEquals(HttpStatusCode.Conflict, respuesta.status)
    }

    @Test
    fun rechazaUnCodigoDePacienteConEspacios() = probarApi {
        val respuesta = enviar(cuerpo(codigo = "JUAN PEREZ"))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun rechazaUnPaqueteQueNoEsUnBundleDocument() = probarApi {
        val respuesta = enviar(cuerpo(tipoPaquete = "message"))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun rechazaUnJsonMalformado() = probarApi {
        val respuesta = enviar("esto no es json")

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun consultaLaReferenciaConSuPaquete() = probarApi {
        val id = idServidorDe(enviar(cuerpo()).bodyAsText())

        val respuesta = consultar("/api/referencias/$id")

        assertEquals(HttpStatusCode.OK, respuesta.status)
        val json = Json.parseToJsonElement(respuesta.bodyAsText()).jsonObject
        assertEquals("PAC-0001", json["referencia"]!!.jsonObject["codigoPaciente"]!!.jsonPrimitive.content)
        assertEquals("Bundle", json["paquete"]!!.jsonObject["resourceType"]!!.jsonPrimitive.content)
    }

    @Test
    fun unaReferenciaInexistenteResponde404() = probarApi {
        assertEquals(HttpStatusCode.NotFound, consultar("/api/referencias/999").status)
        assertEquals(HttpStatusCode.BadRequest, consultar("/api/referencias/abc").status)
    }

    @Test
    fun laListaIncluyeLasReferenciasRecibidas() = probarApi {
        enviar(cuerpo(id = 1))
        enviar(cuerpo(id = 2, especialidad = "Neurología"))

        val lista = Json.parseToJsonElement(consultar("/api/referencias").bodyAsText()).jsonArray

        assertEquals(2, lista.size)
    }

    @Test
    fun saludResponde200() = probarApi {
        val respuesta = client.get("/salud")

        assertEquals(HttpStatusCode.OK, respuesta.status)
        assertTrue(respuesta.bodyAsText().contains("OK"))
    }

    @Test
    fun recibeLaSolicitudRealGeneradaPorLaApp() = probarApi {
        val archivo = File("../contrato/solicitud-ejemplo.json")
        assertTrue(
            archivo.exists(),
            "Falta contrato/solicitud-ejemplo.json: ejecute primero las pruebas de la app"
        )

        val respuesta = enviar(archivo.readText(Charsets.UTF_8))

        assertEquals(HttpStatusCode.Created, respuesta.status)
    }

    @Test
    fun unaAutorizacionVencidaResponde403YNoGuardaNada() = probarApi {
        val respuesta = enviar(cuerpo(diasFin = -1))

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
        val lista = Json.parseToJsonElement(consultar("/api/referencias").bodyAsText()).jsonArray
        assertEquals(0, lista.size)
    }

    @Test
    fun unaAutorizacionRevocadaResponde403() = probarApi {
        val respuesta = enviar(cuerpo(estadoAutorizacion = "REVOCADA"))

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
    }

    @Test
    fun rechazaUnaAutorizacionConFechasInvalidasConUn400() = probarApi {
        val respuesta = enviar(cuerpo(finAutorizacion = "mañana"))

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun laRespuestaIncluyeLaAutorizacionQueRespaldaLaReferencia() = probarApi {
        val id = idServidorDe(enviar(cuerpo(idAutorizacion = 7)).bodyAsText())

        val detalle = Json.parseToJsonElement(consultar("/api/referencias/$id").bodyAsText())
            .jsonObject["referencia"]!!.jsonObject

        assertEquals(7, detalle["autorizacionId"]!!.jsonPrimitive.int)
        assertEquals("VIGENTE", detalle["autorizacionEstado"]!!.jsonPrimitive.content)
    }

    @Test
    fun unReintentoConUnaNuevaAutorizacionActualizaLaDelServidor() = probarApi {
        val primera = enviar(cuerpo(idAutorizacion = 1))
        val segunda = enviar(cuerpo(idAutorizacion = 2))

        assertEquals(HttpStatusCode.Created, primera.status)
        assertEquals(HttpStatusCode.OK, segunda.status)
        val id = idServidorDe(primera.bodyAsText())
        val detalle = Json.parseToJsonElement(consultar("/api/referencias/$id").bodyAsText())
            .jsonObject["referencia"]!!.jsonObject
        assertEquals(2, detalle["autorizacionId"]!!.jsonPrimitive.int)
    }

    @Test
    fun consultarConUnaAutorizacionVencidaResponde403SinEntregarElPaquete() = probarApi {
        val id = idServidorDe(enviar(cuerpo()).bodyAsText())
        // Se simula el paso del tiempo: la fecha de fin queda en el pasado
        transaction {
            ReferenciaRecibidaTabla.update({ ReferenciaRecibidaTabla.id eq id }) {
                it[ReferenciaRecibidaTabla.autorizacionFin] = fecha(-1)
            }
        }

        val respuesta = consultar("/api/referencias/$id")

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
        assertFalse(respuesta.bodyAsText().contains("resourceType"))
    }

    @Test
    fun laRevocacionCortaElAccesoDelHospital() = probarApi {
        val id = idServidorDe(enviar(cuerpo()).bodyAsText())
        assertEquals(HttpStatusCode.OK, consultar("/api/referencias/$id").status)

        val revocacion = revocar(id = 1)

        assertEquals(HttpStatusCode.OK, revocacion.status)
        assertEquals(HttpStatusCode.Forbidden, consultar("/api/referencias/$id").status)
    }

    @Test
    fun revocarDosVecesEsSeguro() = probarApi {
        enviar(cuerpo())

        assertEquals(HttpStatusCode.OK, revocar(id = 1).status)
        assertEquals(HttpStatusCode.OK, revocar(id = 1).status)
    }

    @Test
    fun revocarUnaAutorizacionSinReferenciasResponde200ConCero() = probarApi {
        val respuesta = revocar(id = 99)

        assertEquals(HttpStatusCode.OK, respuesta.status)
        val afectadas = Json.parseToJsonElement(respuesta.bodyAsText())
            .jsonObject["afectadas"]!!.jsonPrimitive.int
        assertEquals(0, afectadas)
    }

    @Test
    fun revocarConDatosInvalidosResponde400() = probarApi {
        val respuesta = client.post("/api/autorizaciones/revocar") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenDe("admin.cmi"))
            setBody("""{"origen":"CMI El Progreso","idAutorizacionOrigen":0}""")
        }

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun unReintentoConLaAutorizacionYaRevocadaSigueDenegado() = probarApi {
        enviar(cuerpo())
        revocar(id = 1)

        val reintento = enviar(cuerpo())

        assertEquals(HttpStatusCode.Forbidden, reintento.status)
    }

    @Test
    fun laListaMuestraElEstadoRevocadoDeLaAutorizacion() = probarApi {
        enviar(cuerpo())
        revocar(id = 1)

        val lista = Json.parseToJsonElement(consultar("/api/referencias").bodyAsText()).jsonArray

        assertEquals(
            "REVOCADA",
            lista[0].jsonObject["autorizacionEstado"]!!.jsonPrimitive.content
        )
    }
}
