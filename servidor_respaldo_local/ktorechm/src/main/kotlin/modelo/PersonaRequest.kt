package com.echm.modelo

import kotlinx.serialization.Serializable

@Serializable
data class PersonaRequest(
    val id:Int=0,
    val nombre: String="",
    val apellido: String="",
    val direccion: String=""
)