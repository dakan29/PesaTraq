package ke.pesatrack.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F2E3),
    onPrimaryContainer = Color(0xFF052E20),
    secondary = Color(0xFF4C6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E8DF),
    onSecondaryContainer = Color(0xFF102019),
    tertiary = Color(0xFF3D6373),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC8E7F4),
    onTertiaryContainer = Color(0xFF0A2833),
    background = Color(0xFFF5F8F5),
    onBackground = Color(0xFF171D1A),
    surface = Color(0xFFF5F8F5),
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFE2EBE4),
    onSurfaceVariant = Color(0xFF414944),
    outline = Color(0xFF717974),
    outlineVariant = Color(0xFFC1C9C3),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF84D7B4),
    onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF135139),
    onPrimaryContainer = Color(0xFFA6F2CE),
    secondary = Color(0xFFB6CCBE),
    onSecondary = Color(0xFF22352B),
    secondaryContainer = Color(0xFF34483D),
    onSecondaryContainer = Color(0xFFD2E8DA),
    tertiary = Color(0xFFA6CCDB),
    onTertiary = Color(0xFF0B3442),
    tertiaryContainer = Color(0xFF264B5A),
    onTertiaryContainer = Color(0xFFC8E7F4),
    background = Color(0xFF0F1512),
    onBackground = Color(0xFFDFE4DF),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDFE4DF),
    surfaceVariant = Color(0xFF3F4943),
    onSurfaceVariant = Color(0xFFBFC9C2),
    outline = Color(0xFF89938C),
    outlineVariant = Color(0xFF3F4943),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun PesaTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
