package pe.edu.unmsm.nexosalud.model

// El estado de una pantalla que carga datos: cargando, lista o con error
sealed interface Carga<out T> {
    data object Cargando : Carga<Nothing>
    data class Listo<out T>(val datos: T) : Carga<T>
    data class Fallo(
        val mensaje: String,
        val denegado: Boolean = false,
        val sesionVencida: Boolean = false
    ) : Carga<Nothing>
}
