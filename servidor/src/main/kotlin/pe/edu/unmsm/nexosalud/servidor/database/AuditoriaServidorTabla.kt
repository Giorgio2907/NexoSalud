package pe.edu.unmsm.nexosalud.servidor.database

import org.jetbrains.exposed.sql.Table

// RF11 en el servidor: cada acceso a sus datos, permitido o denegado.
// El servidor no tiene tabla de pacientes, por eso guarda el código anonimizado.
object AuditoriaServidorTabla : Table("auditoria_servidor") {
    val id = integer("id").autoIncrement()
    val usuario = varchar("usuario", 60)
    val rol = varchar("rol", 20).nullable()
    val establecimiento = varchar("establecimiento", 100).nullable()
    val codigoPaciente = varchar("codigo_paciente", 20).nullable()
    val fechaHora = varchar("fecha_hora", 30)
    val accion = varchar("accion", 40)
    val resultado = varchar("resultado", 12)
    val detalle = varchar("detalle", 200).nullable()

    override val primaryKey = PrimaryKey(id)
}
