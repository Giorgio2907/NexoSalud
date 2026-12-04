package pe.edu.unmsm.nexosalud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.seed.Sembrador
import pe.edu.unmsm.nexosalud.model.AuthViewModel
import pe.edu.unmsm.nexosalud.model.DiagnosticoViewModel
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.ui.navigation.AppNavigation
import pe.edu.unmsm.nexosalud.ui.screens.login.LoginScreen
import pe.edu.unmsm.nexosalud.ui.theme.NexoSaludTheme
import javax.inject.Inject
import pe.edu.unmsm.nexosalud.model.ResumenViewModel
import pe.edu.unmsm.nexosalud.model.ReferenciaViewModel
import pe.edu.unmsm.nexosalud.model.RecibidasViewModel
import pe.edu.unmsm.nexosalud.model.AutorizacionViewModel
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var sembrador: Sembrador

    private val authViewModel: AuthViewModel by viewModels()
    private val pacienteViewModel: PacienteViewModel by viewModels()
    private val diagnosticoViewModel: DiagnosticoViewModel by viewModels()
    private val resumenViewModel: ResumenViewModel by viewModels()
    private val referenciaViewModel: ReferenciaViewModel by viewModels()
    private val recibidasViewModel: RecibidasViewModel by viewModels()
    private val autorizacionViewModel: AutorizacionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch { sembrador.sembrarSiHaceFalta() }
        autorizacionViewModel.actualizarVencimientos()

        enableEdgeToEdge()
        setContent {
            NexoSaludTheme {
                val sesion by authViewModel.sesion.collectAsState()
                val actual = sesion
                if (actual == null) {
                    LoginScreen(authViewModel)
                } else {
                    // Al iniciar sesión, se reintenta avisar las revocaciones que quedaron pendientes
                    LaunchedEffect(actual.idUsuario) {
                        autorizacionViewModel.sincronizarRevocaciones()
                    }
                    AppNavigation(
                        sesion = actual,
                        pacienteViewModel = pacienteViewModel,
                        diagnosticoViewModel = diagnosticoViewModel,
                        resumenViewModel = resumenViewModel,
                        referenciaViewModel = referenciaViewModel,
                        autorizacionViewModel = autorizacionViewModel,
                        recibidasViewModel = recibidasViewModel,
                        onCerrarSesion = {
                            pacienteViewModel.mensajeMostrado()
                            resumenViewModel.reiniciar()
                            referenciaViewModel.reiniciar()
                            autorizacionViewModel.reiniciar()
                            recibidasViewModel.limpiar()
                            authViewModel.cerrarSesion()
                        }
                    )
                }
            }
        }
    }
}