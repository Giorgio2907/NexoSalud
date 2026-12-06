package pe.edu.unmsm.nexosalud.servidor.repositorio

import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greaterEq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.lessEq
import org.jetbrains.exposed.sql.andWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import pe.edu.unmsm.nexosalud.servidor.database.AuditoriaServidorTabla
import pe.edu.unmsm.nexosalud.servidor.modelo.AuditoriaResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class AuditoriaRepositorio {

    // RF11: una fila por acceso. Los textos se recortan al tamaño de la columna.
    suspend fun registrar(
        usuario: String,
        rol: String?,
        establecimiento: String?,
        codigoPaciente: String?,
        accion: String,
        resultado: String,
        detalle: String? = null,
        ahora: LocalDateTime = ReglasAutorizacion.ahora()
    ) {
        newSuspendedTransaction(Dispatchers.IO) {
            AuditoriaServidorTabla.insert {
                it[AuditoriaServidorTabla.usuario] = usuario.trim().ifEmpty { "(vacío)" }.take(60)
                it[AuditoriaServidorTabla.rol] = rol?.take(20)
                it[AuditoriaServidorTabla.establecimiento] = establecimiento?.take(100)
                it[AuditoriaServidorTabla.codigoPaciente] = codigoPaciente?.trim()?.uppercase()?.take(20)
                it[AuditoriaServidorTabla.fechaHora] = ahora.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                it[AuditoriaServidorTabla.accion] = accion
                it[AuditoriaServidorTabla.resultado] = resultado
                it[AuditoriaServidorTabla.detalle] = detalle?.take(200)
            }
        }
    }

    // RF12: cada filtro es opcional; los valores van enlazados, nunca pegados al SQL
    suspend fun listar(
        desde: String? = null,
        hasta: String? = null,
        usuario: String? = null,
        codigoPaciente: String? = null,
        resultado: String? = null
    ): List<AuditoriaResponse> = newSuspendedTransaction(Dispatchers.IO) {
        val consulta = AuditoriaServidorTabla.selectAll()
        desde?.let { consulta.andWhere { AuditoriaServidorTabla.fechaHora greaterEq it } }
        hasta?.let { consulta.andWhere { AuditoriaServidorTabla.fechaHora lessEq it } }
        usuario?.let { consulta.andWhere { AuditoriaServidorTabla.usuario eq it } }
        codigoPaciente?.let { consulta.andWhere { AuditoriaServidorTabla.codigoPaciente eq it } }
        resultado?.let { consulta.andWhere { AuditoriaServidorTabla.resultado eq it } }
        consulta
            .orderBy(
                AuditoriaServidorTabla.fechaHora to SortOrder.DESC,
                AuditoriaServidorTabla.id to SortOrder.DESC
            )
            .limit(500)
            .map {
                AuditoriaResponse(
                    id = it[AuditoriaServidorTabla.id],
                    usuario = it[AuditoriaServidorTabla.usuario],
                    rol = it[AuditoriaServidorTabla.rol],
                    establecimiento = it[AuditoriaServidorTabla.establecimiento],
                    codigoPaciente = it[AuditoriaServidorTabla.codigoPaciente],
                    fechaHora = it[AuditoriaServidorTabla.fechaHora],
                    accion = it[AuditoriaServidorTabla.accion],
                    resultado = it[AuditoriaServidorTabla.resultado],
                    detalle = it[AuditoriaServidorTabla.detalle]
                )
            }
    }
}
