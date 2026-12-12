package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticoCie10Dao {

    // Inserta diagnósticos; ignora los que ya existen
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarTodos(diagnosticos: List<DiagnosticoCie10Entity>)

    // Lista el catálogo CIE-10 ordenado por código
    @Query("SELECT * FROM diagnostico_cie10 ORDER BY codigo")
    fun listar(): Flow<List<DiagnosticoCie10Entity>>

    // Busca un diagnóstico por su código
    @Query("SELECT * FROM diagnostico_cie10 WHERE codigo = :codigo")
    suspend fun buscarPorCodigo(codigo: String): DiagnosticoCie10Entity?

    // Cuenta los diagnósticos del catálogo
    @Query("SELECT COUNT(*) FROM diagnostico_cie10")
    suspend fun contar(): Int
}