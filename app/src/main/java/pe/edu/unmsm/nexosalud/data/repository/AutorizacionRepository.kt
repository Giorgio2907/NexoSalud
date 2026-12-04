package pe.edu.unmsm.nexosalud.data.repository

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pe.edu.unmsm.nexosalud.data.local.AutorizacionDao
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import java.time.LocalDateTime
import javax.inject.Inject

data class AutorizacionVista(
    val autorizacion: AutorizacionEntity,
    val nombreHospital: String,
    val estado: String          // el estado real hoy, que puede diferir del guardado
)

class AutorizacionRepository @Inject constructor(
    private val autorizacionDao: AutorizacionDao,
    private val pacienteDao: PacienteDao,
    private val establecimientoDao: EstablecimientoDao,
    private val auth: AuthRepository
) {
    val hospitales: Flow<List<EstablecimientoEntity>> =
        establecimientoDao.listar().map { lista ->
            lista.filter { it.tipo == TipoEstablecimiento.HOSPITAL }
        }

    // "ahora" es una función para que las pruebas fijen la fecha
    fun listarPorPaciente(
        idPaciente: Int,
        ahora: () -> LocalDateTime = { LocalDateTime.now() }
    ): Flow<List<AutorizacionVista>> =
        combine(
            autorizacionDao.listarPorPaciente(idPaciente),
            establecimientoDao.listar()
        ) { autorizaciones, establecimientos ->
            val momento = ahora()
            autorizaciones.map { a ->
                AutorizacionVista(
                    autorizacion = a,
                    nombreHospital = establecimientos
                        .firstOrNull { it.id == a.idEstablecimientoAutorizado }?.nombre
                        ?: "Establecimiento ${a.idEstablecimientoAutorizado}",
                    estado = ReglasAutorizacion.estadoEfectivo(a, momento)
                )
            }
        }.catch { e ->
            Log.e("ROOM", "Error al listar autorizaciones", e)
            emit(emptyList())
        }

    suspend fun registrar(
        idPaciente: Int,
        idHospital: Int?,
        dias: Int?,
        consentimiento: Boolean,
        ahora: LocalDateTime = LocalDateTime.now()
    ): Long {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "Solo el personal del CMI registra autorizaciones" }
        require(consentimiento) { "Confirme que el paciente otorgó su autorización" }

        require(pacienteDao.buscarPorId(idPaciente) != null) { "El paciente no existe" }

        require(idHospital != null) { "Seleccione el hospital autorizado" }
        val hospital = establecimientoDao.buscarPorId(idHospital)
            ?.takeIf { it.tipo == TipoEstablecimiento.HOSPITAL }
            ?: throw IllegalArgumentException("El establecimiento autorizado no es un hospital")

        require(dias != null && ReglasAutorizacion.esDuracionValida(dias)) {
            "Seleccione una duración válida"
        }

        val inicio = ReglasAutorizacion.aIso(ahora)
        // Una vigente por paciente y hospital. Cuenta la fecha real, no solo la columna.
        require(
            autorizacionDao.buscarVigente(
                idPaciente, hospital.id, EstadoAutorizacion.VIGENTE, inicio
            ) == null
        ) { "Ya existe una autorización vigente para este hospital; revóquela antes de registrar otra" }

        return autorizacionDao.insertar(
            AutorizacionEntity(
                idPaciente = idPaciente,
                idEstablecimientoAutorizado = hospital.id,
                idUsuarioRegistro = sesion.idUsuario,
                fechaInicio = inicio,
                fechaFin = ReglasAutorizacion.aIso(ReglasAutorizacion.fechaFin(ahora, dias)),
                estado = EstadoAutorizacion.VIGENTE
            )
        )
    }
}
