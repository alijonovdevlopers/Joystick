package uz.alijonov.joystick.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object JoystickColors {
    val AmoledBlack = Color(0xFF000000)
    val SurfaceDark = Color(0xFF0A0D10)
    val SurfaceElevated = Color(0xFF12171D)
    val OpticalCyan = Color(0xFF00F5D4)
    val OpticalCyanDim = Color(0x3300F5D4)
    val PureWhite = Color(0xFFFFFFFF)
    val StrokeMuted = Color(0x55FFFFFF)
    val TextSecondary = Color(0xFF8A949E)
    val ErrorRed = Color(0xFFFF4D6D)
}

private val AmoledColorScheme = darkColorScheme(
    primary = JoystickColors.OpticalCyan,
    onPrimary = JoystickColors.AmoledBlack,
    secondary = JoystickColors.PureWhite,
    onSecondary = JoystickColors.AmoledBlack,
    background = JoystickColors.AmoledBlack,
    onBackground = JoystickColors.PureWhite,
    surface = JoystickColors.SurfaceDark,
    onSurface = JoystickColors.PureWhite,
    surfaceVariant = JoystickColors.SurfaceElevated,
    onSurfaceVariant = JoystickColors.TextSecondary,
    error = JoystickColors.ErrorRed
)

@Composable
fun JoystickTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmoledColorScheme,
        content = content
    )
}
