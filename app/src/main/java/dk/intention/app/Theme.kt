package dk.intention.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF1A3CFF)
val BrandDeep = Color(0xFF0B1670)
val BrandViolet = Color(0xFF7B2CFF)
val Flame = Color(0xFFFF7A1A)
val Good = Color(0xFF17B26A)

val HeroGradient: Brush get() = Brush.linearGradient(listOf(BrandDeep, Brand, BrandViolet))

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF00105C),
    secondary = Flame,
    secondaryContainer = Color(0xFFFFE6D4),
    onSecondaryContainer = Color(0xFF3A1600),
    tertiary = BrandViolet,
    tertiaryContainer = Color(0xFFEDE0FF),
    onTertiaryContainer = Color(0xFF2A0066),
    background = Color(0xFFF4F5FA),
    surface = Color(0xFFF4F5FA),
    surfaceVariant = Color(0xFFE5E7F0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DAEFF),
    onPrimary = Color(0xFF00218A),
    primaryContainer = Color(0xFF26389F),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = Color(0xFFFFB27A),
    secondaryContainer = Color(0xFF5A2A00),
    onSecondaryContainer = Color(0xFFFFE6D4),
    tertiary = Color(0xFFCDB4FF),
    tertiaryContainer = Color(0xFF4A1E99),
    onTertiaryContainer = Color(0xFFEDE0FF),
    background = Color(0xFF0D0F17),
    surface = Color(0xFF0D0F17),
    surfaceVariant = Color(0xFF262A38),
)

@Composable
fun IntentionTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}

/** Card background: white on light, raised dark on dark. */
@Composable
fun cardColor(): Color = if (isSystemInDarkTheme()) Color(0xFF171A25) else Color.White

/** Solid strip behind the status bar, so scrolled content never runs under the clock. */
@Composable
fun StatusBarScrim() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(BrandDeep),
    )
}
