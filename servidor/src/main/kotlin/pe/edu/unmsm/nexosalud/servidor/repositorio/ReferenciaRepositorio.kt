package pe.edu.unmsm.nexosalud.servidor.repositorio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.update
import pe.edu.unmsm.nexosalud.servidor.database.ContrarreferenciaTabla
import pe.edu.unmsm.nexosalud.servidor.database.ReferenciaRecibidaTabla
import pe.edu.unmsm.nexosalud.servidor.modelo.RegistroContrarreferencia
import pe.edu.unmsm.nexosalud.servidor.modelo.ConfirmacionContrarreferencia
import pe.edu.unmsm.nexosalud.servidor.modelo.ContrarreferenciaPendienteResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Recepcion
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaDetalleResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class ReferenciaRepositorio {

    // Recibe una referencia ya validada. Un candado ordena las peticiones simultáneas.
    suspend fun recibir(datos: ReferenciaRequest): Recepcion = candado.withLock {
        newSuspendedTransaction(Dispatchers.IO) {
            // Una revocación no se deshace: si esta autorización ya fue revocada aquí, se deniega
            val revocada = ReferenciaRecibidaTabla.selectAll()
                .where {
                    (ReferenciaRecibidaTabla.origen eq datos.origen) and
                        (ReferenciaRecibidaTabla.idAutorizacionOrigen eq
                            datos.autorizacion.idAutorizacionOrigen) and
                        (ReferenciaRecibidaTabla.autorizacionEstado eq ReglasAutorizacion.REVOCADA)
                }
                .limit(1)
                .any()

            val existente = ReferenciaRecibidaTabla.selectAll()
                .where {
                    (ReferenciaRecibidaTabla.origen eq datos.origen) and
                        (ReferenciaRecibidaTabla.idReferenciaOrigen eq datos.idReferenciaOrigen)
                }
                .singleOrNull()

            val resultado: Recepcion = when {
                revocada -> Recepcion.SinAutorizacion

                existente != null -> {
                    val mismosDatos =
                        existente[ReferenciaRecibidaTabla.codigoPaciente] == datos.codigoPaciente &&
                            existente[ReferenciaRecibidaTabla.especialidad] == datos.especialidad &&
                            existente[ReferenciaRecibidaTabla.fecha] == datos.fecha
                    if (mismosDatos) {
                        // El reintento puede traer una autorización más reciente: la vigente manda
                        ReferenciaRecibidaTabla.update(
                            { ReferenciaRecibidaTabla.id eq existente[ReferenciaRecibidaTabla.id] }
                        ) {
                            it[ReferenciaRecibidaTabla.idAutorizacionOrigen] =
                                datos.autorizacion.idAutorizacionOrigen
                            it[ReferenciaRecibidaTabla.autorizacionInicio] =
                                datos.autorizacion.fechaInicio
                            it[ReferenciaRecibidaTabla.autorizacionFin] = datos.autorizacion.fechaFin
                            it[ReferenciaRecibidaTabla.autorizacionEstado] =
                                datos.autorizacion.estado
                        }
                        Recepcion.Repetida(existente[ReferenciaRecibidaTabla.id])
                    } else {
                        Recepcion.Conflicto
                    }
                }

                // El servidor no confía en que la app filtró los duplicados
                hayOtraActiva(datos) -> Recepcion.Duplicada

                else -> {
                    val nuevo = ReferenciaRecibidaTabla.insert {
                        it[ReferenciaRecibidaTabla.idReferenciaOrigen] = datos.idReferenciaOrigen
                        it[ReferenciaRecibidaTabla.origen] = datos.origen
                        it[ReferenciaRecibidaTabla.codigoPaciente] = datos.codigoPaciente
                        it[ReferenciaRecibidaTabla.especialidad] = datos.especialidad
                        it[ReferenciaRecibidaTabla.fecha] = datos.fecha
                        it[ReferenciaRecibidaTabla.estado] = ESTADO_RECIBIDA
                        it[ReferenciaRecibidaTabla.fechaRecepcion] = ahoraIso()
                        it[ReferenciaRecibidaTabla.paquete] = datos.paquete.toString()
                        it[ReferenciaRecibidaTabla.idAutorizacionOrigen] =
                            datos.autorizacion.idAutorizacionOrigen
                        it[ReferenciaRecibidaTabla.autorizacionInicio] = datos.autorizacion.fechaInicio
                        it[ReferenciaRecibidaTabla.autorizacionFin] = datos.autorizacion.fechaFin
                        it[ReferenciaRecibidaTabla.autorizacionEstado] = datos.autorizacion.estado
                    }
                    Recepcion.Nueva(nuevo[ReferenciaRecibidaTabla.id])
                }
            }
            resultado
        }
    }

    // Marca como REVOCADA la autorización en todas las referencias que la usan.
    // Es idempotente: avisar dos veces deja el mismo resultado.
    suspend fun revocarAutorizacion(origen: String, idAutorizacionOrigen: Int): Int =
        candado.withLock {
            newSuspendedTransaction(Dispatchers.IO) {
                ReferenciaRecibidaTabla.update(
                    {
                        (ReferenciaRecibidaTabla.origen eq origen) and
                            (ReferenciaRecibidaTabla.idAutorizacionOrigen eq idAutorizacionOrigen)
                    }
                ) {
                    it[ReferenciaRecibidaTabla.autorizacionEstado] = ReglasAutorizacion.REVOCADA
                }
            }
        }

    // Lista las referencias recibidas por el hospital
    suspend fun listar(): List<ReferenciaResponse> =
        newSuspendedTransaction(Dispatchers.IO) {
            val ahora = ReglasAutorizacion.ahora()
            ReferenciaRecibidaTabla.selectAll()
                .orderBy(ReferenciaRecibidaTabla.id to SortOrder.DESC)
                .map { it.aResponse(ahora) }
        }

    // Busca una referencia recibida con su paquete clínico
    suspend fun obtenerPorId(id: Int): ReferenciaDetalleResponse? =
        newSuspendedTransaction(Dispatchers.IO) {
            val ahora = ReglasAutorizacion.ahora()
            ReferenciaRecibidaTabla.selectAll()
                .where { ReferenciaRecibidaTabla.id eq id }
                .map { fila ->
                    ReferenciaDetalleResponse(
                        referencia = fila.aResponse(ahora),
                        paquete = Json.parseToJsonElement(fila[ReferenciaRecibidaTabla.paquete]).jsonObject
                    )
                }
                .singleOrNull()
        }

    // Convierte una fila de la tabla en la respuesta de la API
    private fun ResultRow.aResponse(ahora: LocalDateTime) = ReferenciaResponse(
        id = this[ReferenciaRecibidaTabla.id],
        idReferenciaOrigen = this[ReferenciaRecibidaTabla.idReferenciaOrigen],
        origen = this[ReferenciaRecibidaTabla.origen],
        codigoPaciente = this[ReferenciaRecibidaTabla.codigoPaciente],
        especialidad = this[ReferenciaRecibidaTabla.especialidad],
        fecha = this[ReferenciaRecibidaTabla.fecha],
        estado = this[ReferenciaRecibidaTabla.estado],
        fechaRecepcion = this[ReferenciaRecibidaTabla.fechaRecepcion],
        autorizacionId = this[ReferenciaRecibidaTabla.idAutorizacionOrigen],
        autorizacionHasta = this[ReferenciaRecibidaTabla.autorizacionFin],
        // El estado real hoy: una autorización guardada como vigente puede haber vencido
        autorizacionEstado = ReglasAutorizacion.estadoEfectivo(
            this[ReferenciaRecibidaTabla.autorizacionEstado],
            this[ReferenciaRecibidaTabla.autorizacionFin],
            ahora
        )
    ).let { respuesta ->
        val contra = ContrarreferenciaTabla.selectAll()
            .where { ContrarreferenciaTabla.idReferenciaRecibida eq respuesta.id }
            .singleOrNull()
        respuesta.copy(
            contrarreferenciaIndicaciones = contra?.get(ContrarreferenciaTabla.indicaciones),
            contrarreferenciaFecha = contra?.get(ContrarreferenciaTabla.fechaEnvio)
        )
    }

    // Otra referencia del mismo origen, paciente y especialidad que todavía no se cerró
    private fun hayOtraActiva(datos: ReferenciaRequest): Boolean =
        ReferenciaRecibidaTabla.selectAll()
            .where {
                (ReferenciaRecibidaTabla.origen eq datos.origen) and
                    (ReferenciaRecibidaTabla.codigoPaciente eq datos.codigoPaciente) and
                    (ReferenciaRecibidaTabla.especialidad eq datos.especialidad) and
                    (ReferenciaRecibidaTabla.estado neq ESTADO_CERRADA)
            }
            .limit(1)
            .any()

    // Fecha y hora actual en formato ISO
    private fun ahoraIso(): String =
        // Hora de Lima, como la auditoría: en la nube el sistema corre en UTC
        ReglasAutorizacion.ahora().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    private companion object {
        const val ESTADO_RECIBIDA = "RECIBIDA"
        const val ESTADO_CONTRARREFERIDA = "CONTRARREFERIDA"
        const val ESTADO_CERRADA = "CERRADA"
        val candado = Mutex()
    }

    // Para la auditoría: a qué paciente se refería un acceso denegado
    suspend fun codigoPacienteDe(id: Int): String? =
        newSuspendedTransaction(Dispatchers.IO) {
            ReferenciaRecibidaTabla.selectAll()
                .where { ReferenciaRecibidaTabla.id eq id }
                .singleOrNull()
                ?.get(ReferenciaRecibidaTabla.codigoPaciente)
        }

    // RF13: una sola contrarreferencia por referencia; la referencia pasa a CONTRARREFERIDA
    suspend fun registrarContrarreferencia(id: Int, indicaciones: String): RegistroContrarreferencia =
        candado.withLock {
            newSuspendedTransaction(Dispatchers.IO) {
                val fila = ReferenciaRecibidaTabla.selectAll()
                    .where { ReferenciaRecibidaTabla.id eq id }
                    .singleOrNull()
                    ?: return@newSuspendedTransaction RegistroContrarreferencia.NoExiste

                val yaTiene = ContrarreferenciaTabla.selectAll()
                    .where { ContrarreferenciaTabla.idReferenciaRecibida eq id }
                    .any()
                if (yaTiene || fila[ReferenciaRecibidaTabla.estado] != ESTADO_RECIBIDA) {
                    return@newSuspendedTransaction RegistroContrarreferencia.YaRegistrada
                }

                val fecha = ahoraIso()
                val nueva = ContrarreferenciaTabla.insert {
                    it[ContrarreferenciaTabla.idReferenciaRecibida] = id
                    it[ContrarreferenciaTabla.indicaciones] = indicaciones
                    it[ContrarreferenciaTabla.fechaEnvio] = fecha
                }
                ReferenciaRecibidaTabla.update({ ReferenciaRecibidaTabla.id eq id }) {
                    it[ReferenciaRecibidaTabla.estado] = ESTADO_CONTRARREFERIDA
                }
                RegistroContrarreferencia.Registrada(
                    nueva[ContrarreferenciaTabla.id],
                    fila[ReferenciaRecibidaTabla.codigoPaciente],
                    fecha
                )
            }
        }

    // RF14: las contrarreferencias de un CMI que todavía no confirma
    suspend fun pendientesDe(origen: String): List<ContrarreferenciaPendienteResponse> =
        newSuspendedTransaction(Dispatchers.IO) {
            ContrarreferenciaTabla.selectAll()
                .where { ContrarreferenciaTabla.fechaConfirmacion.isNull() }
                .orderBy(ContrarreferenciaTabla.id to SortOrder.ASC)
                .mapNotNull { contra ->
                    val referencia = ReferenciaRecibidaTabla.selectAll()
                        .where { ReferenciaRecibidaTabla.id eq contra[ContrarreferenciaTabla.idReferenciaRecibida] }
                        .singleOrNull()
                    // Cada CMI solo ve las de sus propias referencias
                    referencia?.takeIf { it[ReferenciaRecibidaTabla.origen] == origen }?.let {
                        ContrarreferenciaPendienteResponse(
                            idReferenciaOrigen = it[ReferenciaRecibidaTabla.idReferenciaOrigen],
                            codigoPaciente = it[ReferenciaRecibidaTabla.codigoPaciente],
                            especialidad = it[ReferenciaRecibidaTabla.especialidad],
                            indicaciones = contra[ContrarreferenciaTabla.indicaciones],
                            fechaEnvio = contra[ContrarreferenciaTabla.fechaEnvio]
                        )
                    }
                }
        }

    // RF14: el CMI confirma; la referencia queda CERRADA. Confirmar dos veces no cambia nada.
    suspend fun confirmarContrarreferencia(
        origen: String,
        idReferenciaOrigen: Int
    ): ConfirmacionContrarreferencia = candado.withLock {
        newSuspendedTransaction(Dispatchers.IO) {
            val referencia = ReferenciaRecibidaTabla.selectAll()
                .where {
                    (ReferenciaRecibidaTabla.origen eq origen) and
                        (ReferenciaRecibidaTabla.idReferenciaOrigen eq idReferenciaOrigen)
                }
                .singleOrNull()
                ?: return@newSuspendedTransaction ConfirmacionContrarreferencia.SinReferencia
            val id = referencia[ReferenciaRecibidaTabla.id]
            val contra = ContrarreferenciaTabla.selectAll()
                .where { ContrarreferenciaTabla.idReferenciaRecibida eq id }
                .singleOrNull()
                ?: return@newSuspendedTransaction ConfirmacionContrarreferencia.SinContrarreferencia

            if (contra[ContrarreferenciaTabla.fechaConfirmacion] == null) {
                ContrarreferenciaTabla.update({ ContrarreferenciaTabla.id eq contra[ContrarreferenciaTabla.id] }) {
                    it[ContrarreferenciaTabla.fechaConfirmacion] = ahoraIso()
                }
                ReferenciaRecibidaTabla.update({ ReferenciaRecibidaTabla.id eq id }) {
                    it[ReferenciaRecibidaTabla.estado] = ESTADO_CERRADA
                }
            }
            ConfirmacionContrarreferencia.Confirmada(referencia[ReferenciaRecibidaTabla.codigoPaciente])
        }
    }
}
