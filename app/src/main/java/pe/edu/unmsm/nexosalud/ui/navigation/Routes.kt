package pe.edu.unmsm.nexosalud.ui.navigation

sealed class Routes(val ruta: String, val titulo: String) {

    object Inicio : Routes("inicio", "Inicio")
    object Pacientes : Routes("pacientes", "Pacientes")
    object Catalogo : Routes("catalogo", "Catálogo CIE-10")

    object Detalle : Routes("paciente/{idPaciente}", "Detalle") {
        // Arma la ruta del detalle de un paciente
        fun crearRuta(id: Int) = "paciente/$id"
    }
    object NuevoResumen : Routes("paciente/{idPaciente}/resumen", "Resumen clínico") {
        // Arma la ruta para registrar un resumen del paciente
        fun crearRuta(id: Int) = "paciente/$id/resumen"
    }
    object NuevaReferencia : Routes("paciente/{idPaciente}/referencia", "Nueva referencia") {
        // Arma la ruta para registrar una referencia del paciente
        fun crearRuta(id: Int) = "paciente/$id/referencia"
    }
    object NuevaAutorizacion : Routes("paciente/{idPaciente}/autorizacion", "Autorización") {
        // Arma la ruta para registrar una autorización del paciente
        fun crearRuta(id: Int) = "paciente/$id/autorizacion"
    }
    object Recibidas : Routes("recibidas", "Recibidas")
    object Auditoria : Routes("auditoria", "Auditoría")
    object Panel : Routes("panel", "Panel")
    object DetalleRecibida : Routes("recibida/{idServidor}", "Resumen") {
        // Arma la ruta del detalle de una referencia recibida
        fun crearRuta(id: Int) = "recibida/$id"
    }
}