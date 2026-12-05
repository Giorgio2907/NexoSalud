package com.echm.repositorio

import com.echm.database.PersonaTabla
import com.echm.modelo.Persona
import com.echm.modelo.PersonaRequest
import com.echm.modelo.PersonaResponse
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

class PersonaRepositorio {

    //-- Listar registros Persona
    fun listar(): List<Persona> {
        return transaction {
            PersonaTabla.selectAll().map {
                Persona(
                    id = it[PersonaTabla.id],
                    nombre = it[PersonaTabla.nombre],
                    apellido = it[PersonaTabla.apellido],
                    direccion=it[PersonaTabla.direccion]
                )
            }
        }
    }

    //-- row es un registro de la tabla
    private fun recToPersonaResponse(row: ResultRow) = PersonaResponse(
        id = row[PersonaTabla.id],
        nombre = row[PersonaTabla.nombre],
        apellido = row[PersonaTabla.apellido],
        direccion = row[PersonaTabla.direccion]
    )

    //-- Retorna los registro de la tabla en List<PersonaResponse>
    suspend fun listarTodosResponse(): List<PersonaResponse> = newSuspendedTransaction {
        PersonaTabla.selectAll().map { fila -> recToPersonaResponse(fila) }
    }

    //-- Obtener persona por id
    fun obtenerPorId(id: Int): Persona? {
        return transaction {
            PersonaTabla
                .selectAll()
                .where { PersonaTabla.id eq id }
                .map {

                    Persona(
                        id = it[PersonaTabla.id],
                        nombre = it[PersonaTabla.nombre],
                        apellido = it[PersonaTabla.apellido],
                        direccion = it[PersonaTabla.direccion]
                    )

                }
                .singleOrNull()
        }
    }

    //-- Adicionar registro Persona
    fun adicionar(nombre: String, apellido: String, direccion: String) {
        transaction {
            PersonaTabla.insert {
                it[PersonaTabla.nombre] = nombre
                it[PersonaTabla.apellido]=apellido
                it[PersonaTabla.direccion]=direccion
            }
        }
    }

    //-- Adicionar registro Persona, retorna el id
    fun adicionarConId(nombre: String, apellido: String, direccion: String):Int =
        transaction {
            val resultado = PersonaTabla.insert {
                it[PersonaTabla.nombre] = nombre
                it[PersonaTabla.apellido]=apellido
                it[PersonaTabla.direccion]=direccion
            }
            resultado[PersonaTabla.id]
        }

    //-- Actualizar registro Persona. Retorna true si numrec>0
    fun actualizar(id:Int, nombre: String, apellido: String, direccion: String):Boolean {
        return transaction {
            val numrec=PersonaTabla.update({ PersonaTabla.id eq id }) {
                    it[PersonaTabla.nombre] = nombre
                    it[PersonaTabla.apellido]=apellido
                    it[PersonaTabla.direccion]=direccion
            }
            numrec>0
        }
    }

    //-- Actualizacion en modo por id y objeto
    fun actualizarPersona(id: Int, objRequest: PersonaRequest): Boolean {
        val numrec = transaction {
            PersonaTabla.update(
                { PersonaTabla.id eq id }
            ) {

                it[nombre] = objRequest.nombre
                it[apellido] = objRequest.apellido
                it[direccion] = objRequest.direccion
            }
        }
        return numrec > 0
    }

    //-- Eliminar registro Persona, retorna true si numrec >0
    fun eliminar(id:Int): Boolean{
        return transaction {
            val numrec=PersonaTabla.deleteWhere { PersonaTabla.id eq id }
            numrec>0
        }
    }
}