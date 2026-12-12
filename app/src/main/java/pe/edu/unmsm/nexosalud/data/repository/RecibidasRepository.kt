package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.fhir.LectorPaqueteFhir
import pe.edu.unmsm.nexosalud.data.fhir.ResumenFhir
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaResponse
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaResponse
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import javax.inject.Inject

data class DetalleRecibido(
    val referencia: ReferenciaResponse,
    val resumen: ResumenFhir
)

class RecibidasRepository @Inject constructor(
    private val api: ServidorApi,
    private val establecimientoDao: EstablecimientoDao,
    private val auth: AuthRepository
) {

    // Lista las referencias recibidas desde el servidor
    suspend fun listar(): Resultado<List<ReferenciaResponse>> =
        api.listarReferencias(direccionDelServidor())

    // El hospital abre el resumen que llegó, sin volver a registrarlo (RF07)
    suspend fun abrir(id: Int): Resultado<DetalleRecibido> =
        when (val respuesta = api.obtenerReferencia(direccionDelServidor(), id)) {
            is Resultado.Error -> respuesta
            is Resultado.Exito -> try {
                Resultado.Exito(
                    DetalleRecibido(
                        referencia = respuesta.datos.referencia,
                        resumen = LectorPaqueteFhir.leer(respuesta.datos.paquete)
                    )
                )
            } catch (e: IllegalArgumentException) {
                Resultado.Error("El paquete recibido no se pudo leer")
            }
        }

    // RF13: el hospital devuelve al CMI sus indicaciones; la regla se repite en el servidor
    suspend fun enviarContrarreferencia(
        idServidor: Int,
        indicaciones: String
    ): Resultado<ContrarreferenciaResponse> {
        val texto = indicaciones.trim()
        require(texto.length in 10..1000) {
            "Las indicaciones deben tener entre 10 y 1000 caracteres"
        }
        return api.enviarContrarreferencia(
            direccionDelServidor(), idServidor, ContrarreferenciaRequest(texto)
        )
    }

    // Devuelve la dirección del servidor del hospital de la sesión
    private suspend fun direccionDelServidor(): String {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esHospital) {
            "Solo el personal del hospital consulta las referencias recibidas"
        }
        val propio = establecimientoDao.buscarPorId(sesion.idEstablecimiento)
        return propio?.urlApi?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Configure la dirección del servidor del hospital")
    }
}
