package pe.edu.unmsm.nexosalud.data.auth

import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento

data class Sesion(
    val idUsuario: Int,
    val nombreUsuario: String,
    val idEstablecimiento: Int,
    val nombreEstablecimiento: String,
    val tipoEstablecimiento: String
) {
    val esCmi: Boolean get() = tipoEstablecimiento == TipoEstablecimiento.CMI
    val esHospital: Boolean get() = tipoEstablecimiento == TipoEstablecimiento.HOSPITAL
}