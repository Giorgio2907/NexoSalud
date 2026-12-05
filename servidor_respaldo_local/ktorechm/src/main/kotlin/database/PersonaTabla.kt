package com.echm.database

import org.jetbrains.exposed.sql.Table

object PersonaTabla: Table("personas") {
    val id = integer("id").autoIncrement()

    val nombre = varchar(name = "nombre",length = 500)
    val apellido = varchar(name = "apellido", length = 500)
    val direccion = varchar(name = "direccion", length = 500)
    override val primaryKey = PrimaryKey(id)
}