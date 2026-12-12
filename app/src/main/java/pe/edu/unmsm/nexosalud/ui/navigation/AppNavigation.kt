package pe.edu.unmsm.nexosalud.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.repository.EstadoSesionServidor
import pe.edu.unmsm.nexosalud.model.DiagnosticoViewModel
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.screens.catalogo.CatalogoScreen
import pe.edu.unmsm.nexosalud.ui.screens.inicio.InicioScreen
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.DetallePacienteScreen
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.PacientesScreen
import pe.edu.unmsm.nexosalud.model.ResumenViewModel
import pe.edu.unmsm.nexosalud.ui.screens.resumen.NuevoResumenScreen
import pe.edu.unmsm.nexosalud.model.ReferenciaViewModel
import pe.edu.unmsm.nexosalud.ui.screens.referencia.NuevaReferenciaScreen
import pe.edu.unmsm.nexosalud.model.RecibidasViewModel
import pe.edu.unmsm.nexosalud.model.AutorizacionViewModel
import pe.edu.unmsm.nexosalud.ui.screens.autorizacion.NuevaAutorizacionScreen
import pe.edu.unmsm.nexosalud.ui.screens.recibidas.DetalleRecibidaScreen
import pe.edu.unmsm.nexosalud.ui.screens.recibidas.RecibidasScreen
import pe.edu.unmsm.nexosalud.model.AuditoriaViewModel
import pe.edu.unmsm.nexosalud.model.ContrarreferenciaViewModel
import pe.edu.unmsm.nexosalud.ui.screens.auditoria.AuditoriaScreen
import pe.edu.unmsm.nexosalud.model.PanelViewModel
import pe.edu.unmsm.nexosalud.model.ImportacionViewModel
import pe.edu.unmsm.nexosalud.model.SegundoPlanoViewModel
import pe.edu.unmsm.nexosalud.ui.screens.panel.PanelScreen
import androidx.compose.material.icons.filled.BarChart
// Define las pantallas de la app y la navegación entre ellas
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    sesion: Sesion,
    pacienteViewModel: PacienteViewModel,
    diagnosticoViewModel: DiagnosticoViewModel,
    resumenViewModel: ResumenViewModel,
    referenciaViewModel: ReferenciaViewModel,
    autorizacionViewModel: AutorizacionViewModel,
    recibidasViewModel: RecibidasViewModel,
    auditoriaViewModel: AuditoriaViewModel,
    contrarreferenciaViewModel: ContrarreferenciaViewModel,
    panelViewModel: PanelViewModel,
    importacionViewModel: ImportacionViewModel,
    segundoPlanoViewModel: SegundoPlanoViewModel,
    estadoServidor: EstadoSesionServidor,
    onCerrarSesion: () -> Unit
) {
    val navController = rememberNavController()
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route

    val titulo = when (rutaActual) {
        Routes.Pacientes.ruta -> Routes.Pacientes.titulo
        Routes.Catalogo.ruta -> Routes.Catalogo.titulo
        Routes.Detalle.ruta -> Routes.Detalle.titulo
        Routes.NuevoResumen.ruta -> Routes.NuevoResumen.titulo
        Routes.NuevaReferencia.ruta -> Routes.NuevaReferencia.titulo
        Routes.NuevaAutorizacion.ruta -> Routes.NuevaAutorizacion.titulo
        Routes.Recibidas.ruta -> Routes.Recibidas.titulo
        Routes.DetalleRecibida.ruta -> Routes.DetalleRecibida.titulo
        Routes.Auditoria.ruta -> Routes.Auditoria.titulo
        Routes.Panel.ruta -> Routes.Panel.titulo
        else -> Routes.Inicio.titulo
    }

    val esquema = MaterialTheme.colorScheme
    val (fondoSeccion, textoSeccion) = when (rutaActual) {
        Routes.Catalogo.ruta -> esquema.secondaryContainer to esquema.onSecondaryContainer
        else -> esquema.primaryContainer to esquema.onPrimaryContainer
    }

    // Las pestañas dependen del perfil: solo el CMI registra pacientes y ve el panel (RF15).
    // En el CMI el catálogo pasa a un botón de Inicio: con cinco pestañas su nombre no entra.
    val items = buildList {
        add(ItemBarra(Routes.Inicio, Icons.Default.Home))
        if (sesion.esCmi) add(ItemBarra(Routes.Pacientes, Icons.Default.People))
        if (sesion.esCmi) add(ItemBarra(Routes.Panel, Icons.Default.BarChart))
        if (sesion.esHospital) add(ItemBarra(Routes.Recibidas, Icons.Default.Inbox))
        if (sesion.esHospital) add(ItemBarra(Routes.Catalogo, Icons.Default.Description))
        add(ItemBarra(Routes.Auditoria, Icons.Default.History))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "NEXO SALUD",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Etiqueta(
                            texto = titulo,
                            fondo = fondoSeccion,
                            contenido = textoSeccion,
                            estilo = MaterialTheme.typography.titleMedium,
                            relleno = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = { BottomBar(navController, rutaActual, items) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.Inicio.ruta,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.Inicio.ruta) {
                InicioScreen(
                    sesion = sesion,
                    estadoServidor = estadoServidor,
                    referenciaViewModel = referenciaViewModel,
                    importacionViewModel = importacionViewModel,
                    segundoPlanoViewModel = segundoPlanoViewModel,
                    onAbrirCatalogo = { navController.navigate(Routes.Catalogo.ruta) },
                    onCerrarSesion = onCerrarSesion
                )
            }

            if (sesion.esCmi) {
                composable(Routes.Panel.ruta) { PanelScreen(panelViewModel) }
            }

            if (sesion.esHospital) {
                composable(Routes.Recibidas.ruta) {
                    RecibidasScreen(
                        viewModel = recibidasViewModel,
                        onAbrir = { id ->
                            navController.navigate(Routes.DetalleRecibida.crearRuta(id))
                        }
                    )
                }
                composable(
                    route = Routes.DetalleRecibida.ruta,
                    arguments = listOf(
                        navArgument("idServidor") { type = NavType.IntType }
                    )
                ) { backStackEntry ->
                    val idServidor = backStackEntry.arguments?.getInt("idServidor") ?: 0
                    DetalleRecibidaScreen(
                        idServidor = idServidor,
                        viewModel = recibidasViewModel,
                        onVolver = { navController.popBackStack() }
                    )
                }
            }

            if (sesion.esCmi) {
                composable(Routes.Pacientes.ruta) {
                    PacientesScreen(
                        viewModel = pacienteViewModel,
                        onAbrirDetalle = { id ->
                            navController.navigate(Routes.Detalle.crearRuta(id))
                        }
                    )
                }
                composable(
                    route = Routes.Detalle.ruta,
                    arguments = listOf(
                        navArgument("idPaciente") { type = NavType.IntType }
                    )
                ) { backStackEntry ->
                    val idPaciente = backStackEntry.arguments?.getInt("idPaciente") ?: 0
                    DetallePacienteScreen(
                        idPaciente = idPaciente,
                        viewModel = pacienteViewModel,
                        resumenViewModel = resumenViewModel,
                        referenciaViewModel = referenciaViewModel,
                        autorizacionViewModel = autorizacionViewModel,
                        contrarreferenciaViewModel = contrarreferenciaViewModel,
                        onNuevoResumen = {
                            resumenViewModel.reiniciar()
                            navController.navigate(Routes.NuevoResumen.crearRuta(idPaciente))
                        },
                        onNuevaAutorizacion = {
                            autorizacionViewModel.reiniciar()
                            navController.navigate(Routes.NuevaAutorizacion.crearRuta(idPaciente))
                        },
                        onNuevaReferencia = {
                            referenciaViewModel.reiniciar()
                            navController.navigate(Routes.NuevaReferencia.crearRuta(idPaciente))
                        },
                        onVolver = { navController.popBackStack() }
                    )
                }
            }
                composable(
                    route = Routes.NuevoResumen.ruta,
                    arguments = listOf(
                        navArgument("idPaciente") { type = NavType.IntType }
                    )
                ) { backStackEntry ->
                    val idPaciente = backStackEntry.arguments?.getInt("idPaciente") ?: 0
                    NuevoResumenScreen(
                        idPaciente = idPaciente,
                        resumenViewModel = resumenViewModel,
                        pacienteViewModel = pacienteViewModel,
                        onGuardado = { navController.popBackStack() },
                        onCancelar = {
                            resumenViewModel.reiniciar()
                            navController.popBackStack()
                        }
                    )
                }
            composable(
                route = Routes.NuevaReferencia.ruta,
                arguments = listOf(
                    navArgument("idPaciente") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val idPaciente = backStackEntry.arguments?.getInt("idPaciente") ?: 0
                NuevaReferenciaScreen(
                    idPaciente = idPaciente,
                    referenciaViewModel = referenciaViewModel,
                    resumenViewModel = resumenViewModel,
                    pacienteViewModel = pacienteViewModel,
                    onGuardado = { navController.popBackStack() },
                    onCancelar = {
                        referenciaViewModel.reiniciar()
                        navController.popBackStack()
                    }
                )
            }

            if (sesion.esCmi) {
                composable(
                    route = Routes.NuevaAutorizacion.ruta,
                    arguments = listOf(
                        navArgument("idPaciente") { type = NavType.IntType }
                    )
                ) { backStackEntry ->
                    val idPaciente = backStackEntry.arguments?.getInt("idPaciente") ?: 0
                    NuevaAutorizacionScreen(
                        idPaciente = idPaciente,
                        autorizacionViewModel = autorizacionViewModel,
                        pacienteViewModel = pacienteViewModel,
                        onGuardado = { navController.popBackStack() },
                        onCancelar = {
                            autorizacionViewModel.reiniciar()
                            navController.popBackStack()
                        }
                    )
                }
            }

            composable(Routes.Catalogo.ruta) { CatalogoScreen(diagnosticoViewModel) }
            composable(Routes.Auditoria.ruta) { AuditoriaScreen(sesion, auditoriaViewModel) }
        }
    }
}

private data class ItemBarra(val ruta: Routes, val icono: ImageVector)

// Barra inferior con las secciones principales
@Composable
private fun BottomBar(
    navController: NavController,
    rutaActual: String?,
    items: List<ItemBarra>
) {
    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                selected = rutaActual == item.ruta.ruta ||
                        (item.ruta == Routes.Pacientes &&
                                (rutaActual == Routes.Detalle.ruta ||
                                        rutaActual == Routes.NuevoResumen.ruta ||
                                        rutaActual == Routes.NuevaAutorizacion.ruta ||
                                        rutaActual == Routes.NuevaReferencia.ruta)) ||
                        (item.ruta == Routes.Recibidas && rutaActual == Routes.DetalleRecibida.ruta) ||
                        // En el CMI el catálogo se abre desde Inicio
                        (item.ruta == Routes.Inicio && rutaActual == Routes.Catalogo.ruta &&
                                items.none { it.ruta == Routes.Catalogo }),
                onClick = {
                    navController.navigate(item.ruta.ruta) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(item.icono, contentDescription = item.ruta.titulo) },
                label = { Text(item.ruta.titulo) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}