package pe.edu.unmsm.nexosalud.servidor.database

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File

object DatabaseFactory {

    // Conecta con la base SQLite del servidor y crea las tablas que falten
    fun init(ruta: String = "data/nexo_servidor.db") {
        // SQLite no crea carpetas: sin esto, falla si no existe "data/"
        File(ruta).absoluteFile.parentFile?.mkdirs()

        Database.connect(
            url = "jdbc:sqlite:$ruta",
            driver = "org.sqlite.JDBC"
        )

        transaction {
            // create solo agrega las tablas que faltan: una base existente conserva sus datos
            SchemaUtils.create(
                ReferenciaRecibidaTabla, UsuarioServidorTabla,
                AuditoriaServidorTabla, ContrarreferenciaTabla
            )
        }
    }
}
