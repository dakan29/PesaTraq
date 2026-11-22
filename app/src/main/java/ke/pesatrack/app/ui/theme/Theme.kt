package ke.pesatrack.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF176B53)
private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    secondary = Color(0xFF52645C),
    background = Color(0xFFF7F9F7),
    surface = Color(0xFFF7F9F7)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DD5B7),
    secondary = Color(0xFFB5CCBF)
)

@Composable
fun PesaTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
