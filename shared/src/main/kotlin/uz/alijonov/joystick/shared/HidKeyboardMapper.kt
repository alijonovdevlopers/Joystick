package uz.alijonov.joystick.shared

/**
 * USB/Bluetooth HID Keyboard & Consumer Control (TV Remote) keycodes and ASCII mapper.
 */
object HidKeyboardMapper {
    const val MOD_LEFT_SHIFT: Byte = 0x02

    const val KEY_ENTER: Byte = 0x28
    const val KEY_ESC: Byte = 0x29
    const val KEY_BACKSPACE: Byte = 0x2A
    const val KEY_TAB: Byte = 0x2B
    const val KEY_SPACE: Byte = 0x2C
    const val KEY_RIGHT: Byte = 0x4F
    const val KEY_LEFT: Byte = 0x50
    const val KEY_DOWN: Byte = 0x51
    const val KEY_UP: Byte = 0x52

    // Consumer Control 16-bit Usages (Report ID 3)
    const val CONSUMER_MENU = 0x0040
    const val CONSUMER_PLAY_PAUSE = 0x00CD
    const val CONSUMER_MUTE = 0x00E2
    const val CONSUMER_VOLUME_UP = 0x00E9
    const val CONSUMER_VOLUME_DOWN = 0x00EA
    const val CONSUMER_SEARCH = 0x0221
    const val CONSUMER_HOME = 0x0223
    const val CONSUMER_BACK = 0x0224

    data class KeyStroke(val modifier: Byte, val keyCode: Byte)

    fun mapChar(ch: Char): KeyStroke? {
        return when (ch) {
            in 'a'..'z' -> KeyStroke(0, (0x04 + (ch - 'a')).toByte())
            in 'A'..'Z' -> KeyStroke(MOD_LEFT_SHIFT, (0x04 + (ch - 'A')).toByte())
            in '1'..'9' -> KeyStroke(0, (0x1E + (ch - '1')).toByte())
            '0' -> KeyStroke(0, 0x27)
            '\n' -> KeyStroke(0, KEY_ENTER)
            '\t' -> KeyStroke(0, KEY_TAB)
            ' ' -> KeyStroke(0, KEY_SPACE)
            '-' -> KeyStroke(0, 0x2D)
            '_' -> KeyStroke(MOD_LEFT_SHIFT, 0x2D)
            '=' -> KeyStroke(0, 0x2E)
            '+' -> KeyStroke(MOD_LEFT_SHIFT, 0x2E)
            '[' -> KeyStroke(0, 0x2F)
            '{' -> KeyStroke(MOD_LEFT_SHIFT, 0x2F)
            ']' -> KeyStroke(0, 0x30)
            '}' -> KeyStroke(MOD_LEFT_SHIFT, 0x30)
            '\\' -> KeyStroke(0, 0x31)
            '|' -> KeyStroke(MOD_LEFT_SHIFT, 0x31)
            ';' -> KeyStroke(0, 0x33)
            ':' -> KeyStroke(MOD_LEFT_SHIFT, 0x33)
            '\'' -> KeyStroke(0, 0x34)
            '"' -> KeyStroke(MOD_LEFT_SHIFT, 0x34)
            '`' -> KeyStroke(0, 0x35)
            '~' -> KeyStroke(MOD_LEFT_SHIFT, 0x35)
            ',' -> KeyStroke(0, 0x36)
            '<' -> KeyStroke(MOD_LEFT_SHIFT, 0x36)
            '.' -> KeyStroke(0, 0x37)
            '>' -> KeyStroke(MOD_LEFT_SHIFT, 0x37)
            '/' -> KeyStroke(0, 0x38)
            '?' -> KeyStroke(MOD_LEFT_SHIFT, 0x38)
            '!' -> KeyStroke(MOD_LEFT_SHIFT, 0x1E)
            '@' -> KeyStroke(MOD_LEFT_SHIFT, 0x1F)
            '#' -> KeyStroke(MOD_LEFT_SHIFT, 0x20)
            '$' -> KeyStroke(MOD_LEFT_SHIFT, 0x21)
            '%' -> KeyStroke(MOD_LEFT_SHIFT, 0x22)
            '^' -> KeyStroke(MOD_LEFT_SHIFT, 0x23)
            '&' -> KeyStroke(MOD_LEFT_SHIFT, 0x24)
            '*' -> KeyStroke(MOD_LEFT_SHIFT, 0x25)
            '(' -> KeyStroke(MOD_LEFT_SHIFT, 0x26)
            ')' -> KeyStroke(MOD_LEFT_SHIFT, 0x27)
            else -> null
        }
    }

    fun buildKeyboardReport(modifier: Byte = 0, keyCode: Byte = 0): ByteArray {
        return byteArrayOf(modifier, 0x00, keyCode, 0x00, 0x00, 0x00, 0x00, 0x00)
    }

    fun buildConsumerReport(usageId: Int): ByteArray {
        return byteArrayOf(
            (usageId and 0xFF).toByte(),
            ((usageId ushr 8) and 0xFF).toByte()
        )
    }
}
