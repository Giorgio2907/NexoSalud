package pe.edu.unmsm.nexosalud.servidor.modelo

sealed class Recepcion {
    data class Nueva(val idServidor: Int) : Recepcion()
    data class Repetida(val idServidor: Int) : Recepcion()
    data object Conflicto : Recepcion()
    data object SinAutorizacion : Recepcion()
}
