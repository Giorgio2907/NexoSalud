package pe.edu.unmsm.nexosalud

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import pe.edu.unmsm.nexosalud.worker.SegundoPlano

@HiltAndroidApp
class NexoSaludApp : Application() {
    // Al iniciar la app programa la revisión en segundo plano
    override fun onCreate() {
        super.onCreate()
        // RF09: el vencimiento de autorizaciones sigue corriendo con la app cerrada
        SegundoPlano.programar(this)
    }
}
