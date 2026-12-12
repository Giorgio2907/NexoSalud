package pe.edu.unmsm.nexosalud.data.repository

import android.util.Log
import pe.edu.unmsm.nexosalud.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.fhir.PaqueteFhir
import pe.edu.unmsm.nexosalud.data.remote.AutorizacionRequest
import pe.edu.unmsm.nexosalud.data.remote.ConfirmacionResponse
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.AutorizacionDao
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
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
    private val auth: AuthRepository,
    private val api: ServidorApi,
    private val autorizacionDao: AutorizacionDao,
    private val auditoria: AuditoriaRepository
) {
    val destinos: Flow<List<EstablecimientoEntity>> =
        establecimientoDao.listar().map { lista ->
            lista.filter { it.tipo == TipoEstablecimiento.HOSPITAL }
        }

    // Lista las referencias del paciente con el nombre del destino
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

    // Valida y registra una referencia nueva del paciente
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

        val id = referenciaDao.insertar(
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
        // RF11: queda registrado que se mantuvo la referencia pese a la alerta (RF04)
        if (alerta != null) {
            auditoria.registrar(
                sesion.idUsuario, idPaciente, AccionAuditoria.DECISION_PERTINENCIA,
                ResultadoAuditoria.PERMITIDO,
                "Se mantuvo la referencia con el diagnóstico ${principal?.codigoCie10}"
            )
        }
        return id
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

    // Envía la referencia con su paquete FHIR y la autorización que la respalda.
    // Cambia a ENVIADA solo si el servidor confirma.
    suspend fun enviar(
        idReferencia: Int,
        ahora: LocalDateTime = LocalDateTime.now()
    ): Resultado<ConfirmacionResponse> {
        val sesion = sesionCmi("Solo el personal del CMI envía referencias")

        val referencia = referenciaDao.buscarPorId(idReferencia)
            ?: throw IllegalArgumentException("La referencia no existe")
        require(referencia.idEstablecimientoOrigen == sesion.idEstablecimiento) {
            "La referencia pertenece a otro establecimiento"
        }
        require(referencia.estado == EstadoReferencia.REGISTRADA) {
            "La referencia ya fue enviada"
        }

        val destino = establecimientoDao.buscarPorId(referencia.idEstablecimientoDestino)
            ?: throw IllegalArgumentException("El hospital de destino no existe")

        // RF10: sin una autorización vigente para ESTE hospital no se envía nada.
        // Se usa la hora real, no lo que muestre la pantalla.
        val autorizacion = autorizacionDao.buscarVigente(
            referencia.idPaciente,
            destino.id,
            EstadoAutorizacion.VIGENTE,
            ReglasAutorizacion.aIso(ahora)
        )
        if (autorizacion == null || !ReglasAutorizacion.estaVigente(autorizacion, ahora)) {
            // RF11: el envío denegado deja rastro
            auditoria.registrar(
                sesion.idUsuario, referencia.idPaciente, AccionAuditoria.ENVIO_REFERENCIA,
                ResultadoAuditoria.DENEGADO, "Sin autorización vigente para ${destino.nombre}", ahora
            )
            throw IllegalArgumentException(SIN_AUTORIZACION)
        }

        require(destino.urlApi.isNotBlank()) {
            "Configure la dirección del hospital antes de enviar"
        }

        val paciente = pacienteDao.buscarPorId(referencia.idPaciente)
            ?: throw IllegalArgumentException("El paciente no existe")

        val request = ReferenciaRequest(
            idReferenciaOrigen = referencia.id,
            origen = sesion.nombreEstablecimiento,
            codigoPaciente = paciente.codigoAnonimo,
            especialidad = referencia.especialidadSolicitada,
            fecha = referencia.fecha,
            autorizacion = AutorizacionRequest(
                idAutorizacionOrigen = autorizacion.id,
                fechaInicio = autorizacion.fechaInicio,
                fechaFin = autorizacion.fechaFin,
                estado = EstadoAutorizacion.VIGENTE
            ),
            paquete = paquetePara(idReferencia)
        )

        val resultado = api.enviarReferencia(destino.urlApi, request)
        // RF11: un fallo de conexión no es una decisión de acceso, por eso no se registra
        when (resultado) {
            is Resultado.Exito -> auditoria.registrar(
                sesion.idUsuario, referencia.idPaciente, AccionAuditoria.ENVIO_REFERENCIA,
                ResultadoAuditoria.PERMITIDO, "Referencia ${referencia.id} a ${destino.nombre}", ahora
            )
            is Resultado.Error -> if (resultado.denegado) {
                auditoria.registrar(
                    sesion.idUsuario, referencia.idPaciente, AccionAuditoria.ENVIO_REFERENCIA,
                    ResultadoAuditoria.DENEGADO, resultado.mensaje, ahora
                )
            }
        }
        if (resultado is Resultado.Exito) {
            referenciaDao.cambiarEstado(
                referencia.id, EstadoReferencia.REGISTRADA, EstadoReferencia.ENVIADA
            )
        }
        return resultado
    }

    // Guarda la dirección del servidor del hospital (solo CMI)
    suspend fun guardarDireccion(idHospital: Int, direccion: String) {
        sesionCmi("Solo el personal del CMI configura el hospital")
        val hospital = establecimientoDao.buscarPorId(idHospital)
            ?.takeIf { it.tipo == TipoEstablecimiento.HOSPITAL }
            ?: throw IllegalArgumentException("El hospital no existe")
        establecimientoDao.actualizarUrlApi(hospital.id, normalizarDireccion(direccion))
    }

    // Prueba la conexión con el servidor (solo CMI)
    suspend fun probarConexion(direccion: String): Resultado<String> {
        sesionCmi("Solo el personal del CMI prueba la conexión")
        return api.probarConexion(normalizarDireccion(direccion))
    }

    // Devuelve la sesión actual si es del CMI; si no, lanza un error
    private fun sesionCmi(mensaje: String): Sesion {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { mensaje }
        return sesion
    }

    companion object {
        const val SIN_AUTORIZACION =
            "El paciente no tiene una autorización vigente para este hospital"
        const val SOLO_HTTPS = "Use una dirección https://"

        // M5: en release solo HTTPS; en debug también HTTP, para el servidor local.
        // El indicador llega como parámetro para probarlo sin depender de BuildConfig.
        fun normalizarDireccion(direccion: String, permitirHttp: Boolean = BuildConfig.DEBUG): String {
            val limpia = direccion.trim().trimEnd('/')
            require(
                (limpia.startsWith("http://") || limpia.startsWith("https://")) &&
                    limpia.length in 9..200
            ) { "La dirección debe comenzar con http:// o https://" }
            require(permitirHttp || limpia.startsWith("https://")) { SOLO_HTTPS }
            return limpia
        }
    }
}
