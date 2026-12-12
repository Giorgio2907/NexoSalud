package pe.edu.unmsm.nexosalud.servidor.repositorio

import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import pe.edu.unmsm.nexosalud.servidor.database.UsuarioServidorTabla
import pe.edu.unmsm.nexosalud.servidor.modelo.UsuarioServidor

class UsuarioRepositorio {

    // Busca un usuario del servidor por su nombre
    suspend fun buscarPorNombre(nombre: String): UsuarioServidor? =
        newSuspendedTransaction(Dispatchers.IO) {
            UsuarioServidorTabla.selectAll()
                .where { UsuarioServidorTabla.nombreUsuario eq nombre }
                .map {
                    UsuarioServidor(
                        nombre = it[UsuarioServidorTabla.nombreUsuario],
                        claveHash = it[UsuarioServidorTabla.claveHash],
                        rol = it[UsuarioServidorTabla.rol],
                        establecimiento = it[UsuarioServidorTabla.establecimiento]
                    )
                }
                .singleOrNull()
        }

    // Indica si ya existe un usuario con ese nombre
    suspend fun existe(nombre: String): Boolean = buscarPorNombre(nombre) != null

    // Inserta un usuario con su hash de clave, rol y establecimiento
    suspend fun insertar(nombre: String, claveHash: String, rol: String, establecimiento: String) {
        newSuspendedTransaction(Dispatchers.IO) {
            UsuarioServidorTabla.insert {
                it[UsuarioServidorTabla.nombreUsuario] = nombre
                it[UsuarioServidorTabla.claveHash] = claveHash
                it[UsuarioServidorTabla.rol] = rol
                it[UsuarioServidorTabla.establecimiento] = establecimiento
            }
        }
    }
}
