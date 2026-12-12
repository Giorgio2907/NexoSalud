package pe.edu.unmsm.nexosalud.data.repository

import android.net.Uri
import pe.edu.unmsm.nexosalud.data.importacion.FilaRechazada
import pe.edu.unmsm.nexosalud.data.importacion.FilaValidacion
import pe.edu.unmsm.nexosalud.data.importacion.LectorArchivo
import pe.edu.unmsm.nexosalud.data.importacion.LectorCsvValidacion
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import javax.inject.Inject

data class ResumenImportacion(
    val leidas: Int,
    val cargadas: Int,
    val rechazadas: List<FilaRechazada>
)

// RF17: carga en el CMI los pacientes y resúmenes anonimizados que entrega la DIRIS
class ImportacionRepository @Inject constructor(
    private val lector: LectorArchivo,
    private val pacienteDao: PacienteDao,
    private val pacienteRepository: PacienteRepository,
    private val resumenRepository: ResumenRepository,
    private val diagnosticoDao: DiagnosticoCie10Dao,
    private val auth: AuthRepository,
    private val auditoria: AuditoriaRepository
) {
    // Importa el archivo CSV elegido por el usuario (solo CMI)
    suspend fun importar(uri: Uri): ResumenImportacion {
        sesionCmi()
        return importarTexto(lector.leer(uri))
    }

    // Lo que hace importar, a partir del texto: así se prueba sin Uri
    suspend fun importarTexto(texto: String): ResumenImportacion {
        val sesion = sesionCmi()

        val lectura = try {
            LectorCsvValidacion.leer(texto)
        } catch (e: IllegalArgumentException) {
            // RNF04: un archivo rechazado entero (por ejemplo, con columna DNI) queda registrado
            auditoria.registrar(
                sesion.idUsuario, null, AccionAuditoria.CARGA_VALIDACION,
                ResultadoAuditoria.DENEGADO, "Archivo rechazado: ${e.message}"
            )
            throw e
        }
        val leidas = lectura.filas.size + lectura.rechazadas.size
        require(leidas <= MAX_FILAS) { "El archivo supera las $MAX_FILAS filas: divídalo en partes" }

        val rechazadas = lectura.rechazadas.toMutableList()
        var cargadas = 0
        for (fila in lectura.filas) {
            try {
                cargar(fila)
                cargadas++
            } catch (e: IllegalArgumentException) {
                rechazadas += FilaRechazada(fila.linea, e.message ?: "Fila no válida")
            }
        }

        auditoria.registrar(
            sesion.idUsuario, null, AccionAuditoria.CARGA_VALIDACION, ResultadoAuditoria.PERMITIDO,
            "$cargadas filas cargadas, ${rechazadas.size} rechazadas"
        )
        return ResumenImportacion(leidas, cargadas, rechazadas.sortedBy { it.linea })
    }

    // Carga una fila del CSV: crea el paciente y su resumen
    private suspend fun cargar(fila: FilaValidacion) {
        // El CIE-10 se revisa antes de crear al paciente: una fila rechazada no deja pacientes sueltos
        require(fila.cie10.isNotEmpty()) { "El diagnóstico CIE-10 es obligatorio" }
        require(diagnosticoDao.buscarPorCodigo(fila.cie10) != null) {
            "El código CIE-10 no está en el catálogo"
        }

        // Volver a cargar el archivo no duplica pacientes: se busca por código
        val idPaciente = pacienteDao.buscarPorCodigo(fila.codigo)?.id
            ?: pacienteRepository.registrar(fila.codigo).toInt()

        // El mismo camino que el registro manual: valida el CIE-10 y cada texto
        val otros = fila.medicamentos.map { ItemNuevo(TipoItem.MEDICAMENTO, it) } +
            fila.alergias.map { ItemNuevo(TipoItem.ALERGIA, it) } +
            fila.resultados.map { ItemNuevo(TipoItem.RESULTADO, it) }
        resumenRepository.registrar(idPaciente, fila.cie10, otros)
    }

    // Devuelve la sesión actual si es del CMI; si no, lanza un error
    private fun sesionCmi() =
        (auth.sesion.value ?: throw IllegalArgumentException("Inicie sesión para continuar")).also {
            require(it.esCmi) { "Solo el personal del CMI carga datos de validación" }
        }

    companion object {
        const val MAX_FILAS = 5_000
    }
}
