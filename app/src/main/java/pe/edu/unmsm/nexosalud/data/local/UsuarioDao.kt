package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface UsuarioDao {

    @Insert
    suspend fun insertar(usuario: UsuarioEntity): Long

    @Query("SELECT * FROM usuario WHERE nombre_usuario = :nombre")
    suspend fun buscarPorNombre(nombre: String): UsuarioEntity?

    @Query("SELECT COUNT(*) FROM usuario")
    suspend fun contar(): Int
}