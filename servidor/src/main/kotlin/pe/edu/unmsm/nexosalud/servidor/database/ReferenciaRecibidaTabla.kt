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

    // La autorización que respalda el acceso del hospital a este resumen
    val idAutorizacionOrigen = integer("id_autorizacion_origen")
    val autorizacionInicio = varchar("autorizacion_inicio", 30)
    val autorizacionFin = varchar("autorizacion_fin", 30)
    val autorizacionEstado = varchar("autorizacion_estado", 20)

    override val primaryKey = PrimaryKey(id)

    init {
        uniqueIndex(origen, idReferenciaOrigen)
    }
}
