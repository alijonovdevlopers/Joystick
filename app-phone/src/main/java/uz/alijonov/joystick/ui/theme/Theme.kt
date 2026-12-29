package uz.alijonov.joystick.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class JoystickSurfaceStyle(val key: String, val labelUz: String) {
    SMOKED_GLASS("smoked_glass", "Smoked Glass III"),
    AMOLED_BLACK("amoled_black", "AMOLED Qora");

    companion object {
        fun fromKey(key: String?): JoystickSurfaceStyle {
            return entries.firstOrNull { it.key == key } ?: SMOKED_GLASS
        }
    }
}

object JoystickColors {
    val ObsidianDeep = Color(0xFF05080D)
    val ObsidianSurface = Color(0xFF060B10)
    val AmoledBlack = Color(0xFF000000)

    val SurfaceDark = Color(0xFF0A0F16)
    val SurfaceElevated = Color(0xFF121A24)

    val GlassTopFill = Color(0x14FFFFFF)
    val GlassBottomFill = Color(0xC2080E14)
    val GlassSpecularTop = Color(0x3DFFFFFF)
    val GlassBorderSide = Color(0x1FFFFFFF)

    val OpticalCyan = Color(0xFF00F5D4)
    val OpticalCyanDim = Color(0x3300F5D4)
    val EmeraldGlow = Color(0xFF10B981)
    val EmeraldDim = Color(0x3310B981)
    val AmberPeak = Color(0xFFF59E0B)
    val CrimsonAlert = Color(0xFFFF3B5C)

    val PureWhite = Color(0xFFFFFFFF)
    val StrokeMuted = Color(0x44FFFFFF)
    val TextSecondary = Color(0xFF94A3B8)
    val ErrorRed = Color(0xFFFF3B5C)
}

private val OpticalGlassColorScheme = darkColorScheme(
    primary = JoystickColors.OpticalCyan,
    onPrimary = JoystickColors.ObsidianDeep,
    secondary = JoystickColors.EmeraldGlow,
    onSecondary = JoystickColors.ObsidianDeep,
    background = JoystickColors.ObsidianDeep,
    onBackground = JoystickColors.PureWhite,
    surface = JoystickColors.SurfaceDark,
    onSurface = JoystickColors.PureWhite,
    surfaceVariant = JoystickColors.SurfaceElevated,
    onSurfaceVariant = JoystickColors.TextSecondary,
    error = JoystickColors.CrimsonAlert
)

@Composable
fun JoystickTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OpticalGlassColorScheme,
        content = content
    )
}
