package pe.edu.unmsm.nexosalud.servidor

import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import kotlinx.serialization.json.Json

fun Application.configurarSerializacion() {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
}
