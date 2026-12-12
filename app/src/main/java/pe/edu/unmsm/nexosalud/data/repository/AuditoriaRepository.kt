package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDao
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaEntity
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

// RF11: deja rastro de cada acción del personal del CMI, permitida o denegada
@Singleton
class AuditoriaRepository @Inject constructor(
    private val dao: RegistroAuditoriaDao
) {
    // Guarda un registro en la bitácora de auditoría
    suspend fun registrar(
        idUsuario: Int?,
        idPaciente: Int?,
        accion: String,
        resultado: String,
        detalle: String? = null,
        ahora: LocalDateTime = LocalDateTime.now()
    ) {
        dao.insertar(
            RegistroAuditoriaEntity(
                idUsuario = idUsuario,
                idPaciente = idPaciente,
                fechaHora = ReglasAutorizacion.aIso(ahora),
                accion = accion,
                resultado = resultado,
                detalle = detalle?.take(200)
            )
        )
    }
}
