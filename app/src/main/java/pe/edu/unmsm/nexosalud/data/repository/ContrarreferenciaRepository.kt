package pe.edu.unmsm.nexosalud.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.supervisorScope
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaDao
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.ReferenciaDao
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.remote.ConfirmacionContrarreferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaPendienteDto
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import java.time.LocalDateTime
import javax.inject.Inject

// Cuántas llegaron y qué hospitales no respondieron
data class ResumenSincronizacion(val nuevas: Int, val hospitalesConError: List<String>)

class ContrarreferenciaRepository @Inject constructor(
    private val referenciaDao: ReferenciaDao,
    private val contrarreferenciaDao: ContrarreferenciaDao,
    private val establecimientoDao: EstablecimientoDao,
    private val auth: AuthRepository,
    private val api: ServidorApi,
    private val auditoria: AuditoriaRepository
) {
    val todas: Flow<List<ContrarreferenciaEntity>> = contrarreferenciaDao.listar()

    // RF14: descarga las contrarreferencias de cada hospital EN PARALELO (async).
    // supervisorScope: si un hospital falla, los demás siguen (Procedimientos asíncronos, semana 13).
    suspend fun sincronizar(): ResumenSincronizacion {
        val sesion = auth.sesion.value ?: return ResumenSincronizacion(0, emptyList())
        if (!sesion.esCmi) return ResumenSincronizacion(0, emptyList())

        val hospitales = establecimientoDao.listar().first()
            .filter { it.tipo == TipoEstablecimiento.HOSPITAL && it.urlApi.isNotBlank() }

        return supervisorScope {
            val tareas = hospitales.map { hospital ->
                hospital to async(Dispatchers.IO) { descargarDe(hospital) }
            }
            var nuevas = 0
            val conError = mutableListOf<String>()
            for ((hospital, tarea) in tareas) {
                try {
                    nuevas += tarea.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    conError += hospital.nombre
                }
            }
            ResumenSincronizacion(nuevas, conError)
        }
    }

    // Descarga las contrarreferencias pendientes de un hospital
    private suspend fun descargarDe(hospital: EstablecimientoEntity): Int =
        when (val r = api.listarContrarreferencias(hospital.urlApi)) {
            is Resultado.Error -> throw IllegalStateException(r.mensaje)
            is Resultado.Exito -> r.datos.count { guardar(it, hospital) }
        }

    // Guarda una contrarreferencia nueva y pasa la referencia a CONTRARREFERIDA
    private suspend fun guardar(dto: ContrarreferenciaPendienteDto, hospital: EstablecimientoEntity): Boolean {
        val referencia = referenciaDao.buscarPorId(dto.idReferenciaOrigen) ?: return false
        // Solo se acepta del hospital al que se envió esa referencia
        if (referencia.idEstablecimientoDestino != hospital.id) return false
        if (contrarreferenciaDao.buscarPorReferencia(referencia.id) != null) return false

        contrarreferenciaDao.insertar(
            ContrarreferenciaEntity(
                idReferencia = referencia.id,
                indicaciones = dto.indicaciones,
                fechaEnvio = dto.fechaEnvio
            )
        )
        for (anterior in listOf(EstadoReferencia.ENVIADA, EstadoReferencia.RECIBIDA)) {
            referenciaDao.cambiarEstado(referencia.id, anterior, EstadoReferencia.CONTRARREFERIDA)
        }
        return true
    }

    // RF14: el CMI confirma la recepción. Primero el servidor; si responde, se cierra aquí.
    suspend fun confirmar(
        idReferencia: Int,
        ahora: LocalDateTime = LocalDateTime.now()
    ): Resultado<Unit> {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "Solo el personal del CMI confirma contrarreferencias" }

        val referencia = referenciaDao.buscarPorId(idReferencia)
            ?: throw IllegalArgumentException("La referencia no existe")
        require(referencia.idEstablecimientoOrigen == sesion.idEstablecimiento) {
            "La referencia pertenece a otro establecimiento"
        }
        val contra = contrarreferenciaDao.buscarPorReferencia(idReferencia)
            ?: throw IllegalArgumentException("La referencia todavía no tiene contrarreferencia")
        require(contra.fechaConfirmacion == null) { "La recepción ya fue confirmada" }

        val direccion = establecimientoDao.buscarPorId(referencia.idEstablecimientoDestino)
            ?.urlApi?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Configure la dirección del hospital")

        val respuesta = api.confirmarContrarreferencia(
            direccion, ConfirmacionContrarreferenciaRequest(referencia.id)
        )
        if (respuesta is Resultado.Exito) {
            contrarreferenciaDao.actualizar(contra.copy(fechaConfirmacion = ReglasAutorizacion.aIso(ahora)))
            referenciaDao.cambiarEstado(
                referencia.id, EstadoReferencia.CONTRARREFERIDA, EstadoReferencia.CERRADA
            )
            auditoria.registrar(
                sesion.idUsuario, referencia.idPaciente, AccionAuditoria.CONFIRMACION_CONTRARREFERENCIA,
                ResultadoAuditoria.PERMITIDO, "Referencia ${referencia.id}", ahora
            )
        }
        return respuesta
    }
}
