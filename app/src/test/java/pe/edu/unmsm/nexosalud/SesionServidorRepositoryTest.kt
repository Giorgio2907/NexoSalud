package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.remote.AlmacenToken
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.EstadoSesionServidor
import pe.edu.unmsm.nexosalud.data.repository.SesionServidorRepository

class SesionServidorRepositoryTest {

    private lateinit var establecimientos: FakeEstablecimientoDao
    private lateinit var api: FakeServidorApi
    private lateinit var almacen: AlmacenToken
    private lateinit var repository: SesionServidorRepository

    private val cmi = Sesion(1, "admin.cmi", 1, "CMI El Progreso", TipoEstablecimiento.CMI)
    private val hospital = Sesion(2, "admin.hospital", 2, "Hospital Bernales", TipoEstablecimiento.HOSPITAL)

    @Before
    fun preparar() {
        runBlocking {
            establecimientos = FakeEstablecimientoDao()
            establecimientos.insertar(
                EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)
            )
            establecimientos.insertar(
                EstablecimientoEntity(
                    nombre = "Hospital Bernales",
                    tipo = TipoEstablecimiento.HOSPITAL,
                    urlApi = "http://10.0.2.2:8080"
                )
            )
            api = FakeServidorApi()
            almacen = AlmacenToken()
            repository = SesionServidorRepository(api, almacen, establecimientos)
        }
    }

    @Test
    fun unUsuarioDelCmiAbreSesionConLaDireccionDelHospital() = runBlocking {
        repository.abrir(cmi, "admin.cmi", "Nexo2026!")

        assertEquals(
            Triple("http://10.0.2.2:8080", "admin.cmi", "Nexo2026!"),
            api.iniciosDeSesion.single()
        )
        assertEquals("token-de-prueba", almacen.actual()?.valor)
        assertTrue(repository.estado.value is EstadoSesionServidor.Activa)
    }

    @Test
    fun unUsuarioDelHospitalUsaLaDireccionDeSuPropioEstablecimiento() = runBlocking {
        establecimientos.actualizarUrlApi(2, "http://192.168.1.5:8080")

        repository.abrir(hospital, "admin.hospital", "Nexo2026!")

        assertEquals("http://192.168.1.5:8080", api.iniciosDeSesion.single().first)
    }

    @Test
    fun siElServidorRechazaLasCredencialesNoQuedaTokenYSeInformaElMotivo() = runBlocking {
        api.respuestaLogin = Resultado.Error("Usuario o clave incorrectos")

        repository.abrir(cmi, "admin.cmi", "mala")

        assertNull(almacen.actual())
        assertEquals(
            EstadoSesionServidor.Fallida("Usuario o clave incorrectos"),
            repository.estado.value
        )
    }

    @Test
    fun sinDireccionDelHospitalNoIntentaLaConexion() = runBlocking {
        establecimientos.actualizarUrlApi(2, "")

        repository.abrir(cmi, "admin.cmi", "Nexo2026!")

        assertTrue(api.iniciosDeSesion.isEmpty())
        assertEquals(
            EstadoSesionServidor.Fallida("El hospital no tiene dirección configurada"),
            repository.estado.value
        )
    }

    @Test
    fun cerrarLimpiaElTokenYLoRevocaEnElServidor() = runBlocking {
        repository.abrir(cmi, "admin.cmi", "Nexo2026!")

        repository.cerrar(cmi)

        assertNull(almacen.actual())
        assertEquals(EstadoSesionServidor.Ninguna, repository.estado.value)
        assertEquals("http://10.0.2.2:8080" to "token-de-prueba", api.cierres.single())
    }

    @Test
    fun cerrarSinTokenNoLlamaAlServidor() = runBlocking {
        repository.cerrar(cmi)

        assertTrue(api.cierres.isEmpty())
    }
}
