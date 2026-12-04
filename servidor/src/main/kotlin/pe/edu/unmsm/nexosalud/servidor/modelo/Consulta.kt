package pe.edu.unmsm.nexosalud.servidor.modelo

sealed class Consulta {
    data class Permitida(val detalle: ReferenciaDetalleResponse) : Consulta()
    data object NoExiste : Consulta()
    data object Denegada : Consulta()
}
