package pe.edu.unmsm.nexosalud.servidor

import io.ktor.server.application.*
import kotlinx.coroutines.runBlocking
import pe.edu.unmsm.nexosalud.servidor.database.DatabaseFactory
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio
import pe.edu.unmsm.nexosalud.servidor.seguridad.SembradorUsuarios

// Prepara la base de datos y carga las cuentas de demostración al arrancar
fun Application.configuracionInicial() {
    DatabaseFactory.init()
    // Se bloquea solo al arrancar, para tener las cuentas de demostración antes de atender
    runBlocking { SembradorUsuarios.sembrarDemo(UsuarioRepositorio()) }
}
