package uz.alijonov.joystick.shared

/**
 * PlayStation-style gamepad button mapping aligned with Android/Linux standard HID usage indices.
 */
enum class GamepadButton(val hidBitIndex: Int, val label: String) {
    CROSS(0, "×"),       // HID Button 1 -> BUTTON_A
    CIRCLE(1, "○"),      // HID Button 2 -> BUTTON_B
    SQUARE(3, "□"),      // HID Button 4 -> BUTTON_X
    TRIANGLE(4, "△"),    // HID Button 5 -> BUTTON_Y
    L1(6, "L1"),         // HID Button 7 -> BUTTON_L1
    R1(7, "R1"),         // HID Button 8 -> BUTTON_R1
    L2(8, "L2"),         // HID Button 9 -> BUTTON_L2
    R2(9, "R2"),         // HID Button 10 -> BUTTON_R2
    SELECT(10, "SELECT"),// HID Button 11 -> BUTTON_SELECT
    START(11, "START"),  // HID Button 12 -> BUTTON_START
    PS_HOME(12, "PS"),   // HID Button 13 -> BUTTON_MODE
    L3(13, "L3"),        // HID Button 14 -> BUTTON_THUMBL
    R3(14, "R3");        // HID Button 15 -> BUTTON_THUMBR

    val bitMask: Int get() = 1 shl hidBitIndex
}

/**
 * D-pad directional flags that convert to a standard 4-bit HID Hat Switch value (0..7, 8 = neutral).
 */
enum class DpadDirection(val bit: Int) {
    UP(1 shl 0),
    RIGHT(1 shl 1),
    DOWN(1 shl 2),
    LEFT(1 shl 3);

    companion object {
        const val HAT_NEUTRAL: Byte = 8

        /**
         * Converts a 4-bit D-pad mask (UP=1, RIGHT=2, DOWN=4, LEFT=8) into HID Hat Switch (0..7, 8=center).
         */
        fun toHidHat(dpadMask: Int): Byte {
            val up = (dpadMask and UP.bit) != 0
            val right = (dpadMask and RIGHT.bit) != 0
            val down = (dpadMask and DOWN.bit) != 0
            val left = (dpadMask and LEFT.bit) != 0

            // Cancel opposing directions
            val netUp = up && !down
            val netDown = down && !up
            val netRight = right && !left
            val netLeft = left && !right

            return when {
                netUp && netRight -> 1
                netUp && netLeft -> 7
                netDown && netRight -> 3
                netDown && netLeft -> 5
                netUp -> 0
                netRight -> 2
                netDown -> 4
                netLeft -> 6
                else -> HAT_NEUTRAL
            }
        }
    }
}
