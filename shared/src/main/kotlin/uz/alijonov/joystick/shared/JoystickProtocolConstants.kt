package uz.alijonov.joystick.shared

/**
 * Shared network and HID constants for Joystick and Joystick TV.
 */
object JoystickProtocolConstants {
    const val UDP_PORT = 41955
    const val MDNS_SERVICE_TYPE = "_joystick._udp."
    const val MDNS_SERVICE_NAME = "JoystickTV"

    const val HID_REPORT_ID = 1
    const val HID_REPORT_BYTE_COUNT = 9

    const val HID_KEYBOARD_REPORT_ID = 2
    const val HID_KEYBOARD_BYTE_COUNT = 8

    const val HID_CONSUMER_REPORT_ID = 3
    const val HID_CONSUMER_BYTE_COUNT = 2

    const val UDP_PACKET_SIZE = 18
    const val UDP_MAGIC_0: Byte = 0x4A // 'J'
    const val UDP_MAGIC_1: Byte = 0x53 // 'S'
    const val UDP_PROTOCOL_VERSION: Byte = 0x01

    const val PACKET_TYPE_INPUT: Byte = 0x01
    const val PACKET_TYPE_PING: Byte = 0x02
    const val PACKET_TYPE_PONG: Byte = 0x03
}
