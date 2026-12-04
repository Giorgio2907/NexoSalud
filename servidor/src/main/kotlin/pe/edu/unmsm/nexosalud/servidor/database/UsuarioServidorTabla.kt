package pe.edu.unmsm.nexosalud.servidor.database

import org.jetbrains.exposed.sql.Table

object UsuarioServidorTabla : Table("usuario_servidor") {
    val id = integer("id").autoIncrement()
    val nombreUsuario = varchar("nombre_usuario", 50).uniqueIndex()
    val claveHash = text("clave_hash")
    val rol = varchar("rol", 10)
    val establecimiento = varchar("establecimiento", 100)

    override val primaryKey = PrimaryKey(id)
}
