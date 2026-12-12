package pe.edu.unmsm.nexosalud.data.repository

import kotlinx.coroutines.flow.Flow
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import javax.inject.Inject

class DiagnosticoRepository @Inject constructor(private val dao: DiagnosticoCie10Dao) {

    // Lista el catálogo CIE-10
    fun listar(): Flow<List<DiagnosticoCie10Entity>> = dao.listar()

    // Busca un diagnóstico por su código CIE-10
    suspend fun buscarPorCodigo(codigo: String): DiagnosticoCie10Entity? =
        dao.buscarPorCodigo(codigo.trim().uppercase())

    // Cuenta los diagnósticos del catálogo
    suspend fun contar(): Int = dao.contar()

    // Guarda una lista de diagnósticos en el catálogo
    suspend fun cargar(diagnosticos: List<DiagnosticoCie10Entity>) =
        dao.insertarTodos(diagnosticos)
}