package pe.edu.unmsm.nexosalud.servidor.modelo

sealed class Recepcion {
    data class Nueva(val idServidor: Int) : Recepcion()
    data class Repetida(val idServidor: Int) : Recepcion()
    data object Conflicto : Recepcion()
    data object SinAutorizacion : Recepcion()

    // Ya hay una referencia activa del mismo origen, paciente y especialidad
    data object Duplicada : Recepcion()
}

// RF13: resultado de registrar la contrarreferencia de una referencia recibida
sealed class RegistroContrarreferencia {
    data class Registrada(val id: Int, val codigoPaciente: String, val fechaEnvio: String) :
        RegistroContrarreferencia()
    data object NoExiste : RegistroContrarreferencia()
    data object YaRegistrada : RegistroContrarreferencia()
}

// RF14: resultado de confirmar la recepción en el CMI
sealed class ConfirmacionContrarreferencia {
    data class Confirmada(val codigoPaciente: String) : ConfirmacionContrarreferencia()
    data object SinReferencia : ConfirmacionContrarreferencia()
    data object SinContrarreferencia : ConfirmacionContrarreferencia()
}
