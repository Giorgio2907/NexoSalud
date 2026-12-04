package pe.edu.unmsm.nexosalud.data.remote

// Igual que la clase Resultado del profesor, con "out T" para que Error sirva con cualquier tipo
sealed class Resultado<out T> {
    data class Exito<out T>(val datos: T) : Resultado<T>()
    data class Error(
        val mensaje: String,
        val denegado: Boolean = false,
        val sesionVencida: Boolean = false
    ) : Resultado<Nothing>()
}
