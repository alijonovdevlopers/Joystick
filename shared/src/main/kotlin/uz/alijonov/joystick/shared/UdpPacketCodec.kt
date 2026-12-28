package uz.alijonov.joystick.shared

/**
 * Low-latency 18-byte binary UDP packet codec for local Wi-Fi communication.
 *
 * Layout:
 * [0..1]  Magic ("JS")
 * [2]     Protocol version (0x01)
 * [3]     Packet type (0x01 = INPUT, 0x02 = PING, 0x03 = PONG)
 * [4..7]  Sequence number (Int32 big-endian)
 * [8..9]  Buttons bitmask (UInt16 big-endian)
 * [10]    D-pad bitmask (4-bit flags: UP=1, RIGHT=2, DOWN=4, LEFT=8)
 * [11]    Left Stick X (-127..127)
 * [12]    Left Stick Y (-127..127)
 * [13]    Right Stick X (-127..127)
 * [14]    Right Stick Y (-127..127)
 * [15]    L2 analog (0..255)
 * [16]    R2 analog (0..255)
 * [17]    XOR checksum of bytes 0..16
 */
object UdpPacketCodec {

    data class DecodedPacket(
        val type: Byte,
        val sequence: Int,
        val state: GamepadState
    )

    fun encode(
        type: Byte,
        sequence: Int,
        state: GamepadState = GamepadState(),
        out: ByteArray = ByteArray(JoystickProtocolConstants.UDP_PACKET_SIZE)
    ): ByteArray {
        require(out.size >= JoystickProtocolConstants.UDP_PACKET_SIZE) {
            "UDP buffer must be at least ${JoystickProtocolConstants.UDP_PACKET_SIZE} bytes"
        }
        out[0] = JoystickProtocolConstants.UDP_MAGIC_0
        out[1] = JoystickProtocolConstants.UDP_MAGIC_1
        out[2] = JoystickProtocolConstants.UDP_PROTOCOL_VERSION
        out[3] = type

        out[4] = ((sequence ushr 24) and 0xFF).toByte()
        out[5] = ((sequence ushr 16) and 0xFF).toByte()
        out[6] = ((sequence ushr 8) and 0xFF).toByte()
        out[7] = (sequence and 0xFF).toByte()

        val buttons = state.buttonsMask and 0xFFFF
        out[8] = ((buttons ushr 8) and 0xFF).toByte()
        out[9] = (buttons and 0xFF).toByte()

        out[10] = (state.dpadMask and 0x0F).toByte()
        out[11] = state.leftX
        out[12] = state.leftY
        out[13] = state.rightX
        out[14] = state.rightY
        out[15] = state.l2Analog.coerceIn(0, 255).toByte()
        out[16] = state.r2Analog.coerceIn(0, 255).toByte()

        var checksum = 0
        for (i in 0 until 17) {
            checksum = checksum xor (out[i].toInt() and 0xFF)
        }
        out[17] = checksum.toByte()
        return out
    }

    fun decode(bytes: ByteArray, length: Int = bytes.size): DecodedPacket? {
        if (length < JoystickProtocolConstants.UDP_PACKET_SIZE) return null
        if (bytes[0] != JoystickProtocolConstants.UDP_MAGIC_0 ||
            bytes[1] != JoystickProtocolConstants.UDP_MAGIC_1 ||
            bytes[2] != JoystickProtocolConstants.UDP_PROTOCOL_VERSION
        ) {
            return null
        }

        var checksum = 0
        for (i in 0 until 17) {
            checksum = checksum xor (bytes[i].toInt() and 0xFF)
        }
        if ((checksum and 0xFF) != (bytes[17].toInt() and 0xFF)) {
            return null
        }

        val type = bytes[3]
        val sequence = ((bytes[4].toInt() and 0xFF) shl 24) or
            ((bytes[5].toInt() and 0xFF) shl 16) or
            ((bytes[6].toInt() and 0xFF) shl 8) or
            (bytes[7].toInt() and 0xFF)

        val buttonsMask = ((bytes[8].toInt() and 0xFF) shl 8) or
            (bytes[9].toInt() and 0xFF)

        val state = GamepadState(
            buttonsMask = buttonsMask,
            dpadMask = bytes[10].toInt() and 0x0F,
            leftX = bytes[11],
            leftY = bytes[12],
            rightX = bytes[13],
            rightY = bytes[14],
            l2Analog = bytes[15].toInt() and 0xFF,
            r2Analog = bytes[16].toInt() and 0xFF
        )
        return DecodedPacket(type = type, sequence = sequence, state = state)
    }
}
