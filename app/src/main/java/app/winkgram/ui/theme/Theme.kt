package app.winkgram.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.winkgram.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private val LightBase = lightColorScheme(
    primary = Color(0xFF3390EC), onPrimary = Color.White,
    secondary = Color(0xFF5C789A), background = Color(0xFFF6F8FA),
    surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE8EEF4)
)
private val DarkBase = darkColorScheme(
    primary = Color(0xFF65AEF5), secondary = Color(0xFF9BB8D5),
    background = Color(0xFF101418), surface = Color(0xFF171D23),
    surfaceVariant = Color(0xFF252D36)
)

@Composable
fun WinkgramTheme(content: @Composable () -> Unit) {
    val dark = when (WinkgramPreferences.theme.value) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val accent = when (WinkgramPreferences.accent.value) {
        "purple" -> Color(0xFF9B75E8)
        "green" -> Color(0xFF2EAA78)
        "orange" -> Color(0xFFE58A38)
        else -> if (dark) Color(0xFF65AEF5) else Color(0xFF3390EC)
    }
    val base = if (dark) DarkBase else LightBase
    val container = if (dark) accent.copy(red = accent.red * 0.42f, green = accent.green * 0.42f, blue = accent.blue * 0.42f) else accent.copy(alpha = 0.16f)
    val colors = base.copy(
        primary = accent,
        onPrimary = if (dark) Color(0xFF101418) else Color.White,
        primaryContainer = container,
        onPrimaryContainer = if (dark) Color.White else Color(0xFF17212B),
        secondary = accent,
        onSecondary = if (dark) Color(0xFF101418) else Color.White
    )
    val scale = WinkgramPreferences.fontScale.value
    val minecraft = FontFamily(Font(R.font.minecraft_regular, FontWeight.Normal))
    val typography = Typography().let { t ->
        Typography(
            defaultFontFamily = minecraft,
            displayLarge = t.displayLarge.copy(fontFamily = minecraft, fontSize = t.displayLarge.fontSize * scale),
            displayMedium = t.displayMedium.copy(fontFamily = minecraft, fontSize = t.displayMedium.fontSize * scale),
            displaySmall = t.displaySmall.copy(fontFamily = minecraft, fontSize = t.displaySmall.fontSize * scale),
            headlineLarge = t.headlineLarge.copy(fontFamily = minecraft, fontSize = t.headlineLarge.fontSize * scale),
            headlineMedium = t.headlineMedium.copy(fontFamily = minecraft, fontSize = t.headlineMedium.fontSize * scale),
            headlineSmall = t.headlineSmall.copy(fontFamily = minecraft, fontSize = t.headlineSmall.fontSize * scale),
            titleLarge = t.titleLarge.copy(fontFamily = minecraft, fontSize = t.titleLarge.fontSize * scale),
            titleMedium = t.titleMedium.copy(fontFamily = minecraft, fontSize = t.titleMedium.fontSize * scale),
            titleSmall = t.titleSmall.copy(fontFamily = minecraft, fontSize = t.titleSmall.fontSize * scale),
            bodyLarge = t.bodyLarge.copy(fontFamily = minecraft, fontSize = t.bodyLarge.fontSize * scale),
            bodyMedium = t.bodyMedium.copy(fontFamily = minecraft, fontSize = t.bodyMedium.fontSize * scale),
            bodySmall = t.bodySmall.copy(fontFamily = minecraft, fontSize = t.bodySmall.fontSize * scale),
            labelLarge = t.labelLarge.copy(fontFamily = minecraft, fontSize = t.labelLarge.fontSize * scale),
            labelMedium = t.labelMedium.copy(fontFamily = minecraft, fontSize = t.labelMedium.fontSize * scale),
            labelSmall = t.labelSmall.copy(fontFamily = minecraft, fontSize = t.labelSmall.fontSize * scale)
        )
    }
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
