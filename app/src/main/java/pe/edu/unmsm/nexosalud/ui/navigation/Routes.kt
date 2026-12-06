package pe.edu.unmsm.nexosalud.ui.navigation

sealed class Routes(val ruta: String, val titulo: String) {

    object Inicio : Routes("inicio", "Inicio")
    object Pacientes : Routes("pacientes", "Pacientes")
    object Catalogo : Routes("catalogo", "Catálogo CIE-10")

    object Detalle : Routes("paciente/{idPaciente}", "Detalle") {
        fun crearRuta(id: Int) = "paciente/$id"
    }
    object NuevoResumen : Routes("paciente/{idPaciente}/resumen", "Resumen clínico") {
        fun crearRuta(id: Int) = "paciente/$id/resumen"
    }
    object NuevaReferencia : Routes("paciente/{idPaciente}/referencia", "Nueva referencia") {
        fun crearRuta(id: Int) = "paciente/$id/referencia"
    }
    object NuevaAutorizacion : Routes("paciente/{idPaciente}/autorizacion", "Autorización") {
        fun crearRuta(id: Int) = "paciente/$id/autorizacion"
    }
    object Recibidas : Routes("recibidas", "Recibidas")
    object Auditoria : Routes("auditoria", "Auditoría")
    object Panel : Routes("panel", "Panel")
    object DetalleRecibida : Routes("recibida/{idServidor}", "Resumen") {
        fun crearRuta(id: Int) = "recibida/$id"
    }
}