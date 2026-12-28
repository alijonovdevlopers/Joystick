package uz.alijonov.joystick.shared

/**
 * Immutable snapshot of the full PlayStation-style gamepad state.
 */
data class GamepadState(
    val buttonsMask: Int = 0,
    val dpadMask: Int = 0,
    val leftX: Byte = 0,
    val leftY: Byte = 0,
    val rightX: Byte = 0,
    val rightY: Byte = 0,
    val l2Analog: Int = 0,
    val r2Analog: Int = 0
) {
    fun isPressed(button: GamepadButton): Boolean = (buttonsMask and button.bitMask) != 0

    fun isDpadPressed(direction: DpadDirection): Boolean = (dpadMask and direction.bit) != 0

    val hidHat: Byte get() = DpadDirection.toHidHat(dpadMask)

    /**
     * Serializes this state into a 9-byte Bluetooth HID input report (excluding Report ID).
     */
    fun toHidReport(out: ByteArray = ByteArray(JoystickProtocolConstants.HID_REPORT_BYTE_COUNT)): ByteArray {
        require(out.size >= JoystickProtocolConstants.HID_REPORT_BYTE_COUNT) {
            "HID report buffer must be at least ${JoystickProtocolConstants.HID_REPORT_BYTE_COUNT} bytes"
        }
        val effectiveButtons = buttonsMask or
            (if (l2Analog > 128) GamepadButton.L2.bitMask else 0) or
            (if (r2Analog > 128) GamepadButton.R2.bitMask else 0)

        out[0] = (effectiveButtons and 0xFF).toByte()
        out[1] = ((effectiveButtons ushr 8) and 0xFF).toByte()
        out[2] = (hidHat.toInt() and 0x0F).toByte()
        out[3] = leftX
        out[4] = leftY
        out[5] = rightX
        out[6] = rightY
        out[7] = l2Analog.coerceIn(0, 255).toByte()
        out[8] = r2Analog.coerceIn(0, 255).toByte()
        return out
    }
}
