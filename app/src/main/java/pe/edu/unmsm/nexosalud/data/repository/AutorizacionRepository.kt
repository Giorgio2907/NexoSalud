package pe.edu.unmsm.nexosalud.data.repository

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.AutorizacionDao
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.RevocacionRequest
import pe.edu.unmsm.nexosalud.data.remote.RevocacionResponse
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import java.time.LocalDateTime
import javax.inject.Inject

data class AutorizacionVista(
    val autorizacion: AutorizacionEntity,
    val nombreHospital: String,
    val estado: String,          // el estado real hoy, que puede diferir del guardado
    val diasRestantes: Long?     // solo si está vigente
)

sealed interface ResultadoRevocacion {
    // Revocada en el CMI y el hospital ya lo sabe
    data object Completa : ResultadoRevocacion

    // Revocada en el CMI, pero el aviso al hospital quedó pendiente
    data class SoloLocal(val motivo: String) : ResultadoRevocacion
}

class AutorizacionRepository @Inject constructor(
    private val autorizacionDao: AutorizacionDao,
    private val pacienteDao: PacienteDao,
    private val establecimientoDao: EstablecimientoDao,
    private val auth: AuthRepository,
    private val api: ServidorApi,
    private val auditoria: AuditoriaRepository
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
                    estado = ReglasAutorizacion.estadoEfectivo(a, momento),
                    diasRestantes = ReglasAutorizacion.diasRestantes(a, momento)
                )
            }
        }.catch { e ->
            Log.e("ROOM", "Error al listar autorizaciones", e)
            emit(emptyList())
        }

    // Vencimiento automático: guarda como VENCIDAS las vigentes que ya pasaron su fecha de fin
    suspend fun vencerCaducadas(ahora: LocalDateTime = LocalDateTime.now()): Int =
        autorizacionDao.vencerCaducadas(
            ReglasAutorizacion.aIso(ahora),
            EstadoAutorizacion.VIGENTE,
            EstadoAutorizacion.VENCIDA
        )

    // Revoca una autorización vigente y avisa al hospital
    suspend fun revocar(
        idAutorizacion: Int,
        ahora: LocalDateTime = LocalDateTime.now()
    ): ResultadoRevocacion {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "Solo el personal del CMI revoca autorizaciones" }

        val autorizacion = autorizacionDao.buscarPorId(idAutorizacion)
            ?: throw IllegalArgumentException("La autorización no existe")

        // Se decide con el estado real de hoy, no con lo guardado
        when (ReglasAutorizacion.estadoEfectivo(autorizacion, ahora)) {
            EstadoAutorizacion.REVOCADA ->
                throw IllegalArgumentException("La autorización ya fue revocada")
            EstadoAutorizacion.VENCIDA ->
                throw IllegalArgumentException("La autorización ya venció")
        }

        require(
            autorizacionDao.cambiarEstado(
                autorizacion.id, EstadoAutorizacion.VIGENTE, EstadoAutorizacion.REVOCADA
            ) == 1
        ) { "No se pudo revocar la autorización" }

        // RF11: el registro guarda cuándo se revocó (el ERD no tiene fecha_revocacion)
        auditoria.registrar(
            sesion.idUsuario, autorizacion.idPaciente, AccionAuditoria.REVOCACION_AUTORIZACION,
            ResultadoAuditoria.PERMITIDO, "Autorización ${autorizacion.id}", ahora
        )

        // El acceso del hospital se corta cuando él lo sabe: se le avisa de inmediato
        return when (val aviso = avisarAlHospital(autorizacion, sesion.nombreEstablecimiento)) {
            is Resultado.Exito -> ResultadoRevocacion.Completa
            is Resultado.Error -> ResultadoRevocacion.SoloLocal(aviso.mensaje)
        }
    }

    // Reintenta avisar las revocaciones cuyo acceso podría seguir abierto en el hospital.
    // Se detiene en el primer fallo para no esperar un tiempo de espera por cada una.
    suspend fun avisarRevocacionesPendientes(
        ahora: LocalDateTime = LocalDateTime.now()
    ): Int {
        val sesion = auth.sesion.value ?: return 0
        if (!sesion.esCmi) return 0

        var avisadas = 0
        val pendientes = autorizacionDao.listarRevocadasVigentes(
            EstadoAutorizacion.REVOCADA, ReglasAutorizacion.aIso(ahora)
        )
        for (autorizacion in pendientes) {
            if (avisarAlHospital(autorizacion, sesion.nombreEstablecimiento) !is Resultado.Exito) break
            avisadas++
        }
        return avisadas
    }

    // Envía al servidor del hospital el aviso de revocación
    private suspend fun avisarAlHospital(
        autorizacion: AutorizacionEntity,
        origen: String
    ): Resultado<RevocacionResponse> {
        val direccion = establecimientoDao
            .buscarPorId(autorizacion.idEstablecimientoAutorizado)?.urlApi.orEmpty()
        if (direccion.isBlank()) {
            return Resultado.Error("El hospital no tiene dirección configurada")
        }
        return api.revocarAutorizacion(direccion, RevocacionRequest(origen, autorizacion.id))
    }

    // Valida y registra una autorización nueva del paciente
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

        val id = autorizacionDao.insertar(
            AutorizacionEntity(
                idPaciente = idPaciente,
                idEstablecimientoAutorizado = hospital.id,
                idUsuarioRegistro = sesion.idUsuario,
                fechaInicio = inicio,
                fechaFin = ReglasAutorizacion.aIso(ReglasAutorizacion.fechaFin(ahora, dias)),
                estado = EstadoAutorizacion.VIGENTE
            )
        )
        auditoria.registrar(
            sesion.idUsuario, idPaciente, AccionAuditoria.REGISTRO_AUTORIZACION,
            ResultadoAuditoria.PERMITIDO, "Hospital ${hospital.nombre}, $dias días", ahora
        )
        return id
    }
}
