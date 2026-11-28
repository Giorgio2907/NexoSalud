package pe.edu.unmsm.nexosalud.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ===== Modo claro =====
val PrimarioClaro = Color(0xFF0B6E79)
val PrimarioContClaro = Color(0xFFCDEDF1)
val SobrePrimarioContClaro = Color(0xFF00363C)
val SecundarioClaro = Color(0xFF2F5D8A)
val SecundarioContClaro = Color(0xFFD6E6F7)
val SobreSecundarioContClaro = Color(0xFF0F2D4A)
val TerciarioClaro = Color(0xFFB3470F)
val TerciarioContClaro = Color(0xFFFFE0D2)
val SobreTerciarioContClaro = Color(0xFF4A1B05)
val ErrorClaro = Color(0xFFB3261E)
val ErrorContClaro = Color(0xFFF9DEDC)
val SobreErrorContClaro = Color(0xFF410E0B)
val FondoClaro = Color(0xFFF5FAFB)
val TextoClaro = Color(0xFF162224)
val TextoVarianteClaro = Color(0xFF3F5154)
val SuperficieVarianteClaro = Color(0xFFDCE8EA)
val BordeClaro = Color(0xFF6F8386)
val BordeSuaveClaro = Color(0xFFBFD0D3)
val ExitoClaro = Color(0xFF1B7F4B)
val ExitoContClaro = Color(0xFFD7F3E3)
val SobreExitoContClaro = Color(0xFF0A3D22)

// ===== Modo oscuro =====
val PrimarioOscuro = Color(0xFF7FD3DE)
val SobrePrimarioOscuro = Color(0xFF00363C)
val PrimarioContOscuro = Color(0xFF00505A)
val SobrePrimarioContOscuro = Color(0xFFCDEDF1)
val SecundarioOscuro = Color(0xFFA9C8EA)
val SobreSecundarioOscuro = Color(0xFF0F2D4A)
val SecundarioContOscuro = Color(0xFF2A4A6B)
val SobreSecundarioContOscuro = Color(0xFFD6E6F7)
val TerciarioOscuro = Color(0xFFFFB59A)
val SobreTerciarioOscuro = Color(0xFF4A1B05)
val TerciarioContOscuro = Color(0xFF6B2A0B)
val SobreTerciarioContOscuro = Color(0xFFFFDBCB)
val ErrorOscuro = Color(0xFFF2B8B5)
val SobreErrorOscuro = Color(0xFF601410)
val ErrorContOscuro = Color(0xFF8C1D18)
val SobreErrorContOscuro = Color(0xFFF9DEDC)
val FondoOscuro = Color(0xFF0F1A1C)
val TextoOscuro = Color(0xFFE1EDEF)
val TextoVarianteOscuro = Color(0xFFBCCDD0)
val SuperficieVarianteOscuro = Color(0xFF2A3A3D)
val BordeOscuro = Color(0xFF859A9D)
val BordeSuaveOscuro = Color(0xFF3F5154)
val ExitoOscuro = Color(0xFF7FD6A4)
val ExitoContOscuro = Color(0xFF0F5132)
val SobreExitoContOscuro = Color(0xFFBDF0D3)

// ===== Colores propios (Material no trae "éxito") =====
@Immutable
data class ColoresNexo(
    val exito: Color,
    val exitoContenedor: Color,
    val sobreExitoContenedor: Color
)

val ColoresNexoClaro = ColoresNexo(ExitoClaro, ExitoContClaro, SobreExitoContClaro)
val ColoresNexoOscuro = ColoresNexo(ExitoOscuro, ExitoContOscuro, SobreExitoContOscuro)

val LocalColoresNexo = staticCompositionLocalOf { ColoresNexoClaro }

// Permite escribir MaterialTheme.nexo.exito en cualquier pantalla.
val MaterialTheme.nexo: ColoresNexo
    @Composable
    @ReadOnlyComposable
    get() = LocalColoresNexo.current