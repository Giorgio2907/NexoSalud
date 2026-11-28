package pe.edu.unmsm.nexosalud.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.ui.screens.catalogo.CatalogoScreen
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.PacientesScreen
import pe.edu.unmsm.nexosalud.model.DiagnosticoViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import pe.edu.unmsm.nexosalud.ui.screens.pacientes.DetallePacienteScreen
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import androidx.compose.foundation.layout.PaddingValues

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    pacienteViewModel: PacienteViewModel,
    diagnosticoViewModel: DiagnosticoViewModel
) {
    val navController = rememberNavController()
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route

    val titulo = when (rutaActual) {
        Routes.Catalogo.ruta -> Routes.Catalogo.titulo
        Routes.Detalle.ruta -> Routes.Detalle.titulo
        else -> Routes.Pacientes.titulo
    }
    val esquema = MaterialTheme.colorScheme
    val (fondoSeccion, textoSeccion) = when (rutaActual) {
        Routes.Catalogo.ruta -> esquema.secondaryContainer to esquema.onSecondaryContainer
        else -> esquema.primaryContainer to esquema.onPrimaryContainer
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
        bottomBar = { BottomBar(navController, rutaActual) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.Pacientes.ruta,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.Pacientes.ruta) {
                PacientesScreen(
                    viewModel = pacienteViewModel,
                    onAbrirDetalle = { id ->
                        navController.navigate(Routes.Detalle.crearRuta(id))
                    }
                )
            }
            composable(Routes.Catalogo.ruta) { CatalogoScreen(diagnosticoViewModel) }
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
                    onVolver = { navController.popBackStack() }
                )
            }
        }
    }
}

private data class ItemBarra(val ruta: Routes, val icono: ImageVector)

@Composable
private fun BottomBar(navController: NavController, rutaActual: String?) {
    val items = listOf(
        ItemBarra(Routes.Pacientes, Icons.Default.People),
        ItemBarra(Routes.Catalogo, Icons.Default.Description)
    )

    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                selected = rutaActual == item.ruta.ruta ||
                        (item.ruta == Routes.Pacientes && rutaActual == Routes.Detalle.ruta),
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