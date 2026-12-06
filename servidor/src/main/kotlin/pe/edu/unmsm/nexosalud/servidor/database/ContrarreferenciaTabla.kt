package pe.edu.unmsm.nexosalud.servidor.database

import org.jetbrains.exposed.sql.Table

// RF13: la contrarreferencia que el hospital registra para una referencia recibida
object ContrarreferenciaTabla : Table("contrarreferencia") {
    val id = integer("id").autoIncrement()
    val idReferenciaRecibida = integer("id_referencia_recibida")
        .references(ReferenciaRecibidaTabla.id)
        .uniqueIndex()
    val indicaciones = text("indicaciones")
    val fechaEnvio = varchar("fecha_envio", 30)
    val fechaConfirmacion = varchar("fecha_confirmacion", 30).nullable()

    override val primaryKey = PrimaryKey(id)
}
