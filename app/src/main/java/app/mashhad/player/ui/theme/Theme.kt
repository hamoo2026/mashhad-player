package app.mashhad.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF0A0A0D)
val SurfaceOne = Color(0xFF121218)
val SurfaceTwo = Color(0xFF1B1B23)
val Amber = Color(0xFFF0B75A)
val TextPrimary = Color(0xFFF2F2F7)
val TextSecondary = Color(0xFF9C9CAC)

private val MashhadColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF1A1206),
    secondary = Color(0xFF8FB4FF),
    onSecondary = Color(0xFF08111F),
    background = Ink,
    onBackground = TextPrimary,
    surface = SurfaceOne,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceTwo,
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF2C2C38),
)

private val MashhadTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun MashhadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MashhadColors,
        typography = MashhadTypography,
        content = content,
    )
}
