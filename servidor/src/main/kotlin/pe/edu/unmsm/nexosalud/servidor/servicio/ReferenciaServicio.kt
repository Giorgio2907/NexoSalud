package pe.edu.unmsm.nexosalud.servidor.servicio

import pe.edu.unmsm.nexosalud.servidor.modelo.Consulta
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.Recepcion
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.ReglasAutorizacion
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import java.time.LocalDateTime

class ReferenciaServicio(private val repositorio: ReferenciaRepositorio) {

    // RF10: antes de guardar, la autorización debe regir según la hora de Lima
    suspend fun recibir(
        request: ReferenciaRequest,
        ahora: LocalDateTime = ReglasAutorizacion.ahora()
    ): Recepcion {
        val validada = validar(request)
        val autorizacion = validada.autorizacion
        val estado = ReglasAutorizacion.estadoEfectivo(
            autorizacion.estado, autorizacion.fechaFin, ahora
        )
        if (estado != ReglasAutorizacion.VIGENTE) return Recepcion.SinAutorizacion
        return repositorio.recibir(validada)
    }

    // RF10: el hospital solo recibe el resumen si la autorización rige HOY
    suspend fun abrir(id: Int): Consulta {
        val detalle = repositorio.obtenerPorId(id) ?: return Consulta.NoExiste
        return if (detalle.referencia.autorizacionEstado == ReglasAutorizacion.VIGENTE) {
            Consulta.Permitida(detalle)
        } else {
            Consulta.Denegada
        }
    }

    // El CMI avisa que revocó una autorización. Devuelve cuántas referencias afecta.
    suspend fun revocar(request: RevocacionRequest): Int {
        val origen = request.origen.trim()
        require(origen.length in 3..100) { "El establecimiento de origen es obligatorio" }
        require(request.idAutorizacionOrigen > 0) {
            "El identificador de la autorización no es válido"
        }
        return repositorio.revocarAutorizacion(origen, request.idAutorizacionOrigen)
    }

    // Valida y normaliza. Lanza IllegalArgumentException con un mensaje para el cliente.
    fun validar(request: ReferenciaRequest): ReferenciaRequest {
        require(request.idReferenciaOrigen > 0) {
            "El identificador de la referencia no es válido"
        }

        val origen = request.origen.trim()
        require(origen.length in 3..100) { "El establecimiento de origen es obligatorio" }

        val codigo = request.codigoPaciente.trim().uppercase()
        require(REGLA_CODIGO.matches(codigo)) { "El código del paciente no es válido" }

        val especialidad = request.especialidad.trim()
        require(especialidad.length in 3..60) { "La especialidad es obligatoria" }

        val fecha = request.fecha.trim()
        require(fechaIso(fecha) != null) { "La fecha debe estar en formato ISO 8601" }

        ValidadorPaqueteFhir.validar(request.paquete, codigo)

        val autorizacion = request.autorizacion
        require(autorizacion.idAutorizacionOrigen > 0) {
            "El identificador de la autorización no es válido"
        }
        val inicio = fechaIso(autorizacion.fechaInicio)
        val fin = fechaIso(autorizacion.fechaFin)
        require(inicio != null && fin != null && !fin.isBefore(inicio)) {
            "Las fechas de la autorización no son válidas"
        }
        val estado = autorizacion.estado.trim()
        require(estado in ESTADOS) { "El estado de la autorización no es válido" }

        return request.copy(
            origen = origen,
            codigoPaciente = codigo,
            especialidad = especialidad,
            fecha = fecha,
            autorizacion = autorizacion.copy(
                fechaInicio = autorizacion.fechaInicio.trim(),
                fechaFin = autorizacion.fechaFin.trim(),
                estado = estado
            )
        )
    }

    // Convierte un texto en fecha; si no es válido devuelve null
    private fun fechaIso(texto: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(texto.trim()) }.getOrNull()

    private companion object {
        // La misma regla que aplica la app al registrar un paciente
        val REGLA_CODIGO = Regex("^[A-Z0-9-]{4,20}$")
        val ESTADOS = setOf(
            ReglasAutorizacion.VIGENTE,
            ReglasAutorizacion.REVOCADA,
            ReglasAutorizacion.VENCIDA
        )
    }
}
