package uz.alijonov.joystick.shared

/**
 * Byte-exact Bluetooth HID Gamepad Report Descriptor.
 *
 * Report ID 1 (9 bytes payload):
 * - Bytes 0..1: 16 Buttons (1 bit each)
 * - Byte 2: 4-bit Hat Switch (0..7, 8..15 = null/center) + 4-bit constant padding
 * - Bytes 3..6: Left Stick (X, Y) and Right Stick (Z, Rz), signed -127..127
 * - Bytes 7..8: L2 (Rx) and R2 (Ry) analog triggers, unsigned 0..255
 */
object HidDescriptor {
    val GAMEPAD_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop Ctrls)
        0x09.toByte(), 0x05.toByte(), // Usage (Game Pad)
        0xA1.toByte(), 0x01.toByte(), // Collection (Application)
        0x85.toByte(), 0x01.toByte(), //   Report ID (1)

        // 16 Buttons (2 bytes)
        0x05.toByte(), 0x09.toByte(), //   Usage Page (Button)
        0x19.toByte(), 0x01.toByte(), //   Usage Minimum (0x01)
        0x29.toByte(), 0x10.toByte(), //   Usage Maximum (0x10)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(), //   Report Size (1)
        0x95.toByte(), 0x10.toByte(), //   Report Count (16)
        0x81.toByte(), 0x02.toByte(), //   Input (Data,Var,Abs,No Wrap,Linear,Preferred State,No Null Position)

        // 4-bit Hat Switch (D-Pad)
        0x05.toByte(), 0x01.toByte(), //   Usage Page (Generic Desktop Ctrls)
        0x09.toByte(), 0x39.toByte(), //   Usage (Hat switch)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x07.toByte(), //   Logical Maximum (7)
        0x35.toByte(), 0x00.toByte(), //   Physical Minimum (0)
        0x46.toByte(), 0x3B.toByte(), 0x01.toByte(), // Physical Maximum (315)
        0x65.toByte(), 0x14.toByte(), //   Unit (System: English Rotation, Length: Centimeter -> Degrees)
        0x75.toByte(), 0x04.toByte(), //   Report Size (4)
        0x95.toByte(), 0x01.toByte(), //   Report Count (1)
        0x81.toByte(), 0x42.toByte(), //   Input (Data,Var,Abs,No Wrap,Linear,Preferred State,Null State)

        // 4-bit Padding
        0x65.toByte(), 0x00.toByte(), //   Unit (None)
        0x75.toByte(), 0x04.toByte(), //   Report Size (4)
        0x95.toByte(), 0x01.toByte(), //   Report Count (1)
        0x81.toByte(), 0x01.toByte(), //   Input (Const,Array,Abs)

        // 4 Analog Axes: Left X, Left Y, Right X (Z), Right Y (Rz) (-127..127)
        0x09.toByte(), 0x30.toByte(), //   Usage (X)
        0x09.toByte(), 0x31.toByte(), //   Usage (Y)
        0x09.toByte(), 0x32.toByte(), //   Usage (Z)
        0x09.toByte(), 0x35.toByte(), //   Usage (Rz)
        0x15.toByte(), 0x81.toByte(), //   Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(), //   Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(), //   Report Size (8)
        0x95.toByte(), 0x04.toByte(), //   Report Count (4)
        0x81.toByte(), 0x02.toByte(), //   Input (Data,Var,Abs)

        // 2 Analog Triggers: L2 (Rx), R2 (Ry) (0..255)
        0x09.toByte(), 0x33.toByte(), //   Usage (Rx)
        0x09.toByte(), 0x34.toByte(), //   Usage (Ry)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // Logical Maximum (255)
        0x75.toByte(), 0x08.toByte(), //   Report Size (8)
        0x95.toByte(), 0x02.toByte(), //   Report Count (2)
        0x81.toByte(), 0x02.toByte(), //   Input (Data,Var,Abs)

        0xC0.toByte()                 // End Collection
    )
}
