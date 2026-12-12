package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import kotlinx.coroutines.flow.first
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDao
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import java.time.LocalDate
import javax.inject.Inject

// Lo que escribe el usuario en los filtros. Vacío significa "sin filtro".
data class FiltroAuditoria(
    val dia: String = "",
    val usuario: String = "",
    val paciente: String = "",
    val resultado: String? = null
)

// Una fila lista para mostrar, venga de la base local o del servidor
data class AuditoriaVista(
    val clave: String,
    val fechaHora: String,
    val usuario: String,
    val paciente: String?,
    val accion: String,
    val resultado: String,
    val detalle: String?
)

// RF12: el CMI consulta su registro local; el hospital, el del servidor
class AuditoriaConsultaRepository @Inject constructor(
    private val dao: RegistroAuditoriaDao,
    private val api: ServidorApi,
    private val establecimientoDao: EstablecimientoDao,
    private val auth: AuthRepository
) {
    // Consulta la auditoría local o del servidor según el rol
    suspend fun consultar(filtro: FiltroAuditoria): Resultado<List<AuditoriaVista>> {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        val (desde, hasta) = rangoDelDia(filtro.dia)
        val usuario = filtro.usuario.trim().lowercase().ifEmpty { null }
        val paciente = filtro.paciente.trim().uppercase().ifEmpty { null }

        if (sesion.esCmi) {
            val filas = dao.filtrarDetalle(desde, hasta, usuario, paciente, filtro.resultado).first()
            return Resultado.Exito(
                filas.map {
                    AuditoriaVista(
                        clave = "local-${it.id}",
                        fechaHora = it.fechaHora,
                        // Sin usuario: lo hizo la app sola (WorkManager) o el login de un usuario inexistente
                        usuario = it.nombreUsuario
                            ?: if (it.accion == AccionAuditoria.VENCIMIENTO_AUTOMATICO) "Sistema" else "(desconocido)",
                        paciente = it.codigoPaciente,
                        accion = it.accion,
                        resultado = it.resultado,
                        detalle = it.detalle
                    )
                }
            )
        }

        val direccion = establecimientoDao.buscarPorId(sesion.idEstablecimiento)
            ?.urlApi?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Configure la dirección del servidor del hospital")
        return when (
            val respuesta = api.listarAuditoria(
                direccion, desde, hasta, usuario, paciente, filtro.resultado
            )
        ) {
            is Resultado.Error -> respuesta
            is Resultado.Exito -> Resultado.Exito(
                respuesta.datos.map {
                    AuditoriaVista(
                        clave = "servidor-${it.id}",
                        fechaHora = it.fechaHora,
                        usuario = it.usuario,
                        paciente = it.codigoPaciente,
                        accion = it.accion,
                        resultado = it.resultado,
                        detalle = it.detalle
                    )
                }
            )
        }
    }

    companion object {
        // "2026-12-05" se convierte en el día completo; vacío es sin filtro de fecha
        fun rangoDelDia(dia: String): Pair<String?, String?> {
            val texto = dia.trim()
            if (texto.isEmpty()) return null to null
            val fecha = runCatching { LocalDate.parse(texto) }.getOrNull()
                ?: throw IllegalArgumentException("La fecha debe tener el formato AAAA-MM-DD")
            return "${fecha}T00:00:00" to "${fecha}T23:59:59"
        }
    }
}
