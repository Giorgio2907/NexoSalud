package pe.edu.unmsm.nexosalud.servidor.database

import org.jetbrains.exposed.sql.Table

object ReferenciaRecibidaTabla : Table("referencia_recibida") {
    val id = integer("id").autoIncrement()
    val idReferenciaOrigen = integer("id_referencia_origen")
    val origen = varchar("origen", 100)
    val codigoPaciente = varchar("codigo_paciente", 20)
    val especialidad = varchar("especialidad", 60)
    val fecha = varchar("fecha", 30)
    val estado = varchar("estado", 20)
    val fechaRecepcion = varchar("fecha_recepcion", 30)
    val paquete = text("paquete")

    override val primaryKey = PrimaryKey(id)

    // La base misma impide recibir dos veces la misma referencia
    init {
        uniqueIndex(origen, idReferenciaOrigen)
    }
}
