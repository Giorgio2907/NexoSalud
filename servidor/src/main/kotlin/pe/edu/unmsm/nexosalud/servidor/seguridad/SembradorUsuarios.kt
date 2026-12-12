package pe.edu.unmsm.nexosalud.servidor.seguridad

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.edu.unmsm.nexosalud.servidor.modelo.Roles
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio

// SOLO DEMOSTRACIÓN. En el piloto real las cuentas las crearía la DIRIS o la jefatura.
object SembradorUsuarios {

    private data class Demo(val nombre: String, val rol: String, val establecimiento: String)

    private val DEMO = listOf(
        Demo("admin.cmi", Roles.CMI, "CMI El Progreso"),
        Demo("admin.hospital", Roles.HOSPITAL, "Hospital Nacional Sergio E. Bernales")
    )

    // Crea las cuentas de demostración que todavía no existan
    suspend fun sembrarDemo(
        repositorio: UsuarioRepositorio,
        clave: String = claveDemo(),
        iteraciones: Int = HashClave.ITERACIONES
    ) {
        for (demo in DEMO) {
            if (repositorio.buscarPorNombre(demo.nombre) != null) continue
            val hash = withContext(Dispatchers.Default) { HashClave.crear(clave, iteraciones) }
            repositorio.insertar(demo.nombre, hash, demo.rol, demo.establecimiento)
        }
    }

    // La clave puede sobrescribirse con NEXO_CLAVE_DEMO para no usar la del código
    private fun claveDemo(): String =
        System.getenv("NEXO_CLAVE_DEMO")?.takeIf { it.length >= 8 } ?: "Nexo2026!"
}
