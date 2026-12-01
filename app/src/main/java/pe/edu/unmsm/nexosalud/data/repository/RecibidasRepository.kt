package pe.edu.unmsm.nexosalud.data.repository

import pe.edu.unmsm.nexosalud.data.fhir.LectorPaqueteFhir
import pe.edu.unmsm.nexosalud.data.fhir.ResumenFhir
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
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
