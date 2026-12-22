package app.winkgram.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LegacyBlue = Color(0xFF3390EC)
private val LightColors = lightColorScheme(
    primary = LegacyBlue,
    onPrimary = Color.White,
    secondary = Color(0xFF5C789A),
    background = Color(0xFFF6F8FA),
    surface = Color(0xFFFFFFFF)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF65AEF5),
    secondary = Color(0xFF9BB8D5),
    background = Color(0xFF101418),
    surface = Color(0xFF171D23)
)

@Composable
fun WinkgramTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
