package pe.edu.unmsm.nexosalud.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.remote.AlmacenToken
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import pe.edu.unmsm.nexosalud.data.remote.TokenServidor
import javax.inject.Inject
import javax.inject.Singleton

sealed interface EstadoSesionServidor {
    data object Ninguna : EstadoSesionServidor
    data object Abriendo : EstadoSesionServidor
    data class Activa(val hastaEpoch: Long) : EstadoSesionServidor
    data class Fallida(val motivo: String) : EstadoSesionServidor
}

@Singleton
class SesionServidorRepository @Inject constructor(
    private val api: ServidorApi,
    private val almacen: AlmacenToken,
    private val establecimientoDao: EstablecimientoDao
) {
    private val _estado = MutableStateFlow<EstadoSesionServidor>(EstadoSesionServidor.Ninguna)
    val estado: StateFlow<EstadoSesionServidor> = _estado.asStateFlow()

    // La clave se usa una sola vez para abrir la sesión y no se guarda en ningún lado
    suspend fun abrir(sesion: Sesion, usuario: String, clave: String) {
        _estado.value = EstadoSesionServidor.Abriendo
        val direccion = direccionDe(sesion)
        if (direccion.isNullOrBlank()) {
            _estado.value = EstadoSesionServidor.Fallida("El hospital no tiene dirección configurada")
            return
        }
        when (val resultado = api.iniciarSesion(direccion, usuario, clave)) {
            is Resultado.Exito -> {
                val login = resultado.datos
                almacen.guardar(
                    TokenServidor(login.token, login.expiraEnEpoch, login.usuario, login.rol)
                )
                _estado.value = EstadoSesionServidor.Activa(login.expiraEnEpoch)
            }
            is Resultado.Error -> {
                almacen.limpiar()
                _estado.value = EstadoSesionServidor.Fallida(resultado.mensaje)
            }
        }
    }

    // Olvida el token de inmediato y, con el mejor esfuerzo, lo revoca también en el servidor
    suspend fun cerrar(sesion: Sesion?) {
        val token = almacen.actual()
        almacen.limpiar()
        _estado.value = EstadoSesionServidor.Ninguna
        if (token == null || sesion == null) return
        val direccion = direccionDe(sesion)
        if (direccion.isNullOrBlank()) return
        api.cerrarSesion(direccion, token.valor)
    }

    // El hospital usa su propia dirección; el CMI, la del hospital destino
    private suspend fun direccionDe(sesion: Sesion): String? =
        if (sesion.esHospital) establecimientoDao.buscarPorId(sesion.idEstablecimiento)?.urlApi
        else establecimientoDao.buscarPorTipo(TipoEstablecimiento.HOSPITAL)?.urlApi
}
