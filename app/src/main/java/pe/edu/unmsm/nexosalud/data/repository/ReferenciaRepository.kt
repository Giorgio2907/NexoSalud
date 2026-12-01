package pe.edu.unmsm.nexosalud.data.repository

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import pe.edu.unmsm.nexosalud.data.fhir.PaqueteFhir
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.Especialidades
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.ReferenciaDao
import pe.edu.unmsm.nexosalud.data.local.ReferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoDao
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class ReferenciaVista(
    val referencia: ReferenciaEntity,
    val nombreDestino: String
)

class ReferenciaRepository @Inject constructor(
    private val referenciaDao: ReferenciaDao,
    private val resumenDao: ResumenClinicoDao,
    private val diagnosticoDao: DiagnosticoCie10Dao,
    private val pacienteDao: PacienteDao,
    private val establecimientoDao: EstablecimientoDao,
    private val auth: AuthRepository
) {
    val destinos: Flow<List<EstablecimientoEntity>> =
        establecimientoDao.listar().map { lista ->
            lista.filter { it.tipo == TipoEstablecimiento.HOSPITAL }
        }

    fun listarPorPaciente(idPaciente: Int): Flow<List<ReferenciaVista>> =
        combine(
            referenciaDao.listarPorPaciente(idPaciente),
            establecimientoDao.listar()
        ) { referencias, establecimientos ->
            referencias.map { r ->
                ReferenciaVista(
                    referencia = r,
                    nombreDestino = establecimientos
                        .firstOrNull { it.id == r.idEstablecimientoDestino }?.nombre
                        ?: "Establecimiento ${r.idEstablecimientoDestino}"
                )
            }
        }.catch { e ->
            Log.e("ROOM", "Error al listar referencias", e)
            emit(emptyList())
        }

    suspend fun registrar(
        idPaciente: Int,
        idDestino: Int?,
        especialidad: String?,
        mantenerConAlerta: Boolean
    ): Long {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "Solo el personal del CMI registra referencias" }

        require(pacienteDao.buscarPorId(idPaciente) != null) { "El paciente no existe" }

        require(idDestino != null) { "Seleccione el hospital de destino" }
        val destino = establecimientoDao.buscarPorId(idDestino)
            ?.takeIf { it.tipo == TipoEstablecimiento.HOSPITAL }
            ?: throw IllegalArgumentException("El destino no es un hospital válido")

        val nombreEspecialidad = especialidad?.trim().orEmpty()
        require(nombreEspecialidad in Especialidades.lista) {
            "Seleccione la especialidad solicitada"
        }

        val ultimo = resumenDao.ultimoConItems(idPaciente)
            ?: throw IllegalArgumentException(
                "Registre primero un resumen clínico para este paciente"
            )

        // Alerta de pertinencia del resumen que se enviará (RF04)
        val principal = ultimo.items.firstOrNull { it.tipo == TipoItem.DIAGNOSTICO }
        val diagnostico = principal?.codigoCie10?.let { diagnosticoDao.buscarPorCodigo(it) }
        val alerta = diagnostico?.let {
            Pertinencia.diagnosticoNoPertinente(ultimo.items, listOf(it))
        }
        require(alerta == null || mantenerConAlerta) {
            "El resumen tiene alerta de pertinencia: confirme que mantiene la referencia"
        }

        require(
            referenciaDao.contarActivas(
                idPaciente, destino.id, nombreEspecialidad, EstadoReferencia.CERRADA
            ) == 0
        ) { "Ya hay una referencia activa de este paciente a esa especialidad" }

        return referenciaDao.insertar(
            ReferenciaEntity(
                idPaciente = idPaciente,
                idEstablecimientoOrigen = sesion.idEstablecimiento,
                idEstablecimientoDestino = destino.id,
                especialidadSolicitada = nombreEspecialidad,
                fecha = LocalDateTime.now().withNano(0)
                    .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                estado = EstadoReferencia.REGISTRADA
            )
        )
    }

    // Arma el paquete FHIR que se enviará con la referencia (RF06)
    suspend fun paquetePara(idReferencia: Int): JsonObject {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "Solo el personal del CMI arma paquetes clínicos" }

        val referencia = referenciaDao.buscarPorId(idReferencia)
            ?: throw IllegalArgumentException("La referencia no existe")
        val paciente = pacienteDao.buscarPorId(referencia.idPaciente)
            ?: throw IllegalArgumentException("El paciente no existe")
        val origen = establecimientoDao.buscarPorId(referencia.idEstablecimientoOrigen)
            ?: throw IllegalArgumentException("El establecimiento de origen no existe")
        val resumen = resumenDao.ultimoConItems(referencia.idPaciente)
            ?: throw IllegalArgumentException("El paciente no tiene un resumen clínico")

        return PaqueteFhir.construir(paciente, origen, resumen)
    }
}