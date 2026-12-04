package pe.edu.unmsm.nexosalud.servidor.database

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import java.io.File

object DatabaseFactory {

    fun init(ruta: String = "data/nexo_servidor.db") {
        // SQLite no crea carpetas: sin esto, falla si no existe "data/"
        File(ruta).absoluteFile.parentFile?.mkdirs()

        Database.connect(
            url = "jdbc:sqlite:$ruta",
            driver = "org.sqlite.JDBC"
        )

        transaction {
            SchemaUtils.create(ReferenciaRecibidaTabla, UsuarioServidorTabla)
        }
    }
}
