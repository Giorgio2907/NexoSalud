package pe.edu.unmsm.nexosalud.servidor

import io.ktor.server.application.*
import pe.edu.unmsm.nexosalud.servidor.database.DatabaseFactory

fun Application.configuracionInicial() {
    DatabaseFactory.init()
}
