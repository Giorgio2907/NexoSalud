package pe.edu.unmsm.nexosalud.servidor

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.sql.deleteAll
import org.jetbrains.exposed.sql.transactions.transaction
import pe.edu.unmsm.nexosalud.servidor.database.AuditoriaServidorTabla
import pe.edu.unmsm.nexosalud.servidor.database.ContrarreferenciaTabla
import pe.edu.unmsm.nexosalud.servidor.database.DatabaseFactory
import pe.edu.unmsm.nexosalud.servidor.database.ReferenciaRecibidaTabla
import pe.edu.unmsm.nexosalud.servidor.database.UsuarioServidorTabla
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio
import pe.edu.unmsm.nexosalud.servidor.seguridad.LimitadorIntentos
import pe.edu.unmsm.nexosalud.servidor.seguridad.ListaNegraTokens
import pe.edu.unmsm.nexosalud.servidor.seguridad.SembradorUsuarios
import pe.edu.unmsm.nexosalud.servidor.seguridad.ServicioToken
import java.io.File
import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import java.time.format.DateTimeFormatter

object Pruebas {
    const val CLAVE = "ClaveDePrueba1!"
    const val SECRETO = "secreto-de-prueba-de-al-menos-32-caracteres"

    // Pocas iteraciones: las pruebas no necesitan el costo real del hash
    const val ITERACIONES = 1_000

    // Una sola base temporal para toda la ejecución de pruebas. Exposed recuerda por hilo
    // la base con la que trabajó, así que conectar una base nueva en cada prueba hacía que
    // algunos hilos siguieran usando una anterior. Por eso se conecta una vez y se vacía.
    private val base by lazy {
        val archivo = File.createTempFile("nexo-servidor-", ".db")
        archivo.deleteOnExit()
        DatabaseFactory.init(archivo.absolutePath)
    }

    // Base vacía con las dos cuentas de demostración, y los contadores de id en cero
    fun prepararBase() {
        base
        transaction {
            ContrarreferenciaTabla.deleteAll()
            AuditoriaServidorTabla.deleteAll()
            ReferenciaRecibidaTabla.deleteAll()
            UsuarioServidorTabla.deleteAll()
            exec("DELETE FROM sqlite_sequence")
        }
        runBlocking { SembradorUsuarios.sembrarDemo(UsuarioRepositorio(), CLAVE, ITERACIONES) }
    }
}

// "environment { config = ... }" evita que la prueba cargue application.yaml
fun probarApi(bloque: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
    environment { config = MapApplicationConfig() }
    application {
        configurarSerializacion()
        instalarAutenticacion(ServicioToken(Pruebas.SECRETO), ListaNegraTokens(), LimitadorIntentos())
        configureRouting()
    }
    bloque()
}

suspend fun ApplicationTestBuilder.iniciarSesion(usuario: String, clave: String = Pruebas.CLAVE) =
    client.post("/api/auth/login") {
        contentType(ContentType.Application.Json)
        setBody("""{"usuario":"$usuario","clave":"$clave"}""")
    }

suspend fun ApplicationTestBuilder.tokenDe(usuario: String): String =
    Json.parseToJsonElement(iniciarSesion(usuario).bodyAsText())
        .jsonObject["token"]!!.jsonPrimitive.content

// Una solicitud completa y válida; cada prueba cambia solo lo que quiere probar
fun solicitudJson(
    id: Int = 1,
    codigo: String = "PAC-0001",
    especialidad: String = "Cardiología",
    diasFin: Long = 30,
    origen: String = "CMI El Progreso",
    idReferenciaTexto: String? = null
): String {
    val formato = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    val inicio = ReglasAutorizacion.ahora().minusDays(1).format(formato)
    val fin = ReglasAutorizacion.ahora().plusDays(diasFin).format(formato)
    return """
        {"idReferenciaOrigen":${idReferenciaTexto ?: id},"origen":"$origen","codigoPaciente":"$codigo",
         "especialidad":"$especialidad","fecha":"2026-11-27T10:00:00",
         "autorizacion":{"idAutorizacionOrigen":1,"fechaInicio":"$inicio","fechaFin":"$fin",
           "estado":"VIGENTE"},
         "paquete":${paqueteValido(codigo)}}
    """.trimIndent()
}