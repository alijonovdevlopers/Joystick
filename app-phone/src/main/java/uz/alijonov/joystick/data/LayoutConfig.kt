package uz.alijonov.joystick.data

import android.content.Context
import android.content.SharedPreferences
import uz.alijonov.joystick.ui.theme.JoystickSurfaceStyle

enum class ControlId(
    val key: String,
    val titleUz: String,
    val defaultX: Float,
    val defaultY: Float,
    val defaultScale: Float = 1.0f,
    val defaultAlpha: Float = 0.94f
) {
    L2("l2", "L2", 0.09f, 0.13f, 1.0f, 0.94f),
    L1("l1", "L1", 0.21f, 0.13f, 1.0f, 0.94f),
    R1("r1", "R1", 0.79f, 0.13f, 1.0f, 0.94f),
    R2("r2", "R2", 0.91f, 0.13f, 1.0f, 0.94f),

    DPAD("dpad", "D-Pad", 0.15f, 0.46f, 1.0f, 0.96f),
    FACE_BUTTONS("face", "△ ○ × □", 0.85f, 0.46f, 1.0f, 0.96f),

    LEFT_STICK("lstick", "Chap stik", 0.30f, 0.76f, 1.0f, 0.96f),
    RIGHT_STICK("rstick", "O'ng stik", 0.70f, 0.76f, 1.0f, 0.96f),

    SELECT("select", "Select", 0.42f, 0.33f, 0.95f, 0.92f),
    PS_HOME("ps", "PS", 0.50f, 0.33f, 1.0f, 0.96f),
    START("start", "Start", 0.58f, 0.33f, 0.95f, 0.92f),

    L3("l3", "L3", 0.11f, 0.82f, 0.90f, 0.88f),
    R3("r3", "R3", 0.89f, 0.82f, 0.90f, 0.88f)
}

data class ControlPlacement(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float,
    val alpha: Float,
    val isVisible: Boolean = true
)

class LayoutPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("joystick_layout_prefs", Context.MODE_PRIVATE)

    fun loadAll(): Map<ControlId, ControlPlacement> {
        return ControlId.entries.associateWith { id ->
            ControlPlacement(
                xFraction = prefs.getFloat("${id.key}_x", id.defaultX).coerceIn(0.05f, 0.95f),
                yFraction = prefs.getFloat("${id.key}_y", id.defaultY).coerceIn(0.08f, 0.92f),
                scale = prefs.getFloat("${id.key}_scale", id.defaultScale).coerceIn(0.6f, 1.6f),
                alpha = prefs.getFloat("${id.key}_alpha", id.defaultAlpha).coerceIn(0.25f, 1.0f),
                isVisible = prefs.getBoolean("${id.key}_visible", true)
            )
        }
    }

    fun saveAll(layout: Map<ControlId, ControlPlacement>) {
        val editor = prefs.edit()
        layout.forEach { (id, placement) ->
            editor.putFloat("${id.key}_x", placement.xFraction.coerceIn(0.05f, 0.95f))
            editor.putFloat("${id.key}_y", placement.yFraction.coerceIn(0.08f, 0.92f))
            editor.putFloat("${id.key}_scale", placement.scale.coerceIn(0.6f, 1.6f))
            editor.putFloat("${id.key}_alpha", placement.alpha.coerceIn(0.25f, 1.0f))
            editor.putBoolean("${id.key}_visible", placement.isVisible)
        }
        editor.apply()
    }

    fun resetToDefaults(): Map<ControlId, ControlPlacement> {
        val defaults = defaultLayout()
        saveAll(defaults)
        return defaults
    }

    fun isHapticEnabled(): Boolean = prefs.getBoolean("haptic_enabled", true)

    fun setHapticEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("haptic_enabled", enabled).apply()
    }

    fun getSurfaceStyle(): JoystickSurfaceStyle {
        return JoystickSurfaceStyle.fromKey(prefs.getString("surface_style", null))
    }

    fun setSurfaceStyle(style: JoystickSurfaceStyle) {
        prefs.edit().putString("surface_style", style.key).apply()
    }

    fun getLastManualIp(): String = prefs.getString("last_manual_ip", "") ?: ""

    fun setLastManualIp(ip: String) {
        prefs.edit().putString("last_manual_ip", ip).apply()
    }

    companion object {
        fun defaultLayout(): Map<ControlId, ControlPlacement> {
            return ControlId.entries.associateWith { id ->
                ControlPlacement(
                    xFraction = id.defaultX,
                    yFraction = id.defaultY,
                    scale = id.defaultScale,
                    alpha = id.defaultAlpha,
                    isVisible = true
                )
            }
        }
    }
}
