package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import java.time.LocalDateTime
import javax.inject.Inject

// RF09 en segundo plano: lo que hace VencimientoWorker cada vez que WorkManager lo ejecuta.
// Está aparte del worker para probarlo sin Android.
class VencimientoAutomatico @Inject constructor(
    private val autorizaciones: AutorizacionRepository,
    private val auditoria: AuditoriaRepository
) {
    // Devuelve cuántas autorizaciones pasaron a VENCIDA. Solo se audita si venció alguna,
    // para no llenar la auditoría con una fila cada 15 minutos.
    suspend fun ejecutar(origen: String, ahora: LocalDateTime = LocalDateTime.now()): Int {
        val vencidas = autorizaciones.vencerCaducadas(ahora)
        if (vencidas > 0) {
            auditoria.registrar(
                idUsuario = null,
                idPaciente = null,
                accion = AccionAuditoria.VENCIMIENTO_AUTOMATICO,
                resultado = ResultadoAuditoria.PERMITIDO,
                detalle = "$vencidas ${if (vencidas == 1) "autorización vencida" else "autorizaciones vencidas"} ($origen)",
                ahora = ahora
            )
        }
        return vencidas
    }
}
