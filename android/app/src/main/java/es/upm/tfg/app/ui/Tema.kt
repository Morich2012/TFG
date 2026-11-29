package es.upm.tfg.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Verde de hucha como color principal y ámbar para las monedas. */
private val Claro = lightColorScheme(
    primary = Color(0xFF1B7F5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFE0),
    onPrimaryContainer = Color(0xFF00382A),
    secondary = Color(0xFFB7791F),
    secondaryContainer = Color(0xFFFFE7B8),
    onSecondaryContainer = Color(0xFF3D2700),
    background = Color(0xFFF7F9F7),
    surface = Color.White,
)

private val Oscuro = darkColorScheme(
    primary = Color(0xFF7DD8B2),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF00513B),
    onPrimaryContainer = Color(0xFFCDEFE0),
    secondary = Color(0xFFF4BF62),
    secondaryContainer = Color(0xFF5C4100),
    onSecondaryContainer = Color(0xFFFFE7B8),
)

@Composable
fun TemaApp(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro, content = contenido)
}
