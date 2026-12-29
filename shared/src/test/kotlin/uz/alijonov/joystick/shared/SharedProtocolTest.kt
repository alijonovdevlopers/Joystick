package uz.alijonov.joystick.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedProtocolTest {

    @Test
    fun `hid descriptor starts with gamepad collection and ends with end collection`() {
        val desc = HidDescriptor.GAMEPAD_REPORT_DESCRIPTOR
        assertEquals(0x05.toByte(), desc[0])
        assertEquals(0x01.toByte(), desc[1])
        assertEquals(0x09.toByte(), desc[2])
        assertEquals(0x05.toByte(), desc[3])
        assertEquals(0xC0.toByte(), desc.last())
    }

    @Test
    fun `gamepad state serializes to 9 byte hid report`() {
        val state = GamepadState(
            buttonsMask = GamepadButton.CROSS.bitMask or GamepadButton.START.bitMask,
            dpadMask = DpadDirection.UP.bit or DpadDirection.RIGHT.bit,
            leftX = -100,
            leftY = 127,
            rightX = 45,
            rightY = -45,
            l2Analog = 200,
            r2Analog = 50
        )
        val report = state.toHidReport()
        assertEquals(JoystickProtocolConstants.HID_REPORT_BYTE_COUNT, report.size)
        assertEquals(1.toByte(), report[2])
        assertEquals((-100).toByte(), report[3])
        assertEquals(127.toByte(), report[4])
        assertEquals(45.toByte(), report[5])
        assertEquals((-45).toByte(), report[6])
        assertEquals(200.toByte(), report[7])
        assertEquals(50.toByte(), report[8])
        val buttons = (report[0].toInt() and 0xFF) or ((report[1].toInt() and 0xFF) shl 8)
        assertTrue((buttons and GamepadButton.CROSS.bitMask) != 0)
        assertTrue((buttons and GamepadButton.START.bitMask) != 0)
        assertTrue((buttons and GamepadButton.L2.bitMask) != 0)
    }

    @Test
    fun `keyboard and consumer hid reports encode accurately`() {
        val stroke = HidKeyboardMapper.mapChar('A')
        assertNotNull(stroke)
        assertEquals(HidKeyboardMapper.MOD_LEFT_SHIFT, stroke!!.modifier)
        assertEquals(0x04.toByte(), stroke.keyCode)

        val kbReport = HidKeyboardMapper.buildKeyboardReport(stroke.modifier, stroke.keyCode)
        assertEquals(JoystickProtocolConstants.HID_KEYBOARD_BYTE_COUNT, kbReport.size)
        assertEquals(0x02.toByte(), kbReport[0])
        assertEquals(0x04.toByte(), kbReport[2])

        val homeReport = HidKeyboardMapper.buildConsumerReport(HidKeyboardMapper.CONSUMER_HOME)
        assertEquals(JoystickProtocolConstants.HID_CONSUMER_BYTE_COUNT, homeReport.size)
        assertEquals(0x23.toByte(), homeReport[0])
        assertEquals(0x02.toByte(), homeReport[1])
    }

    @Test
    fun `udp packet round trip and checksum rejection`() {
        val original = GamepadState(
            buttonsMask = GamepadButton.TRIANGLE.bitMask or GamepadButton.R1.bitMask,
            dpadMask = DpadDirection.DOWN.bit,
            leftX = -127,
            leftY = 64,
            rightX = 0,
            rightY = -127,
            l2Analog = 0,
            r2Analog = 255
        )
        val packet = UdpPacketCodec.encode(
            type = JoystickProtocolConstants.PACKET_TYPE_INPUT,
            sequence = 123456,
            state = original
        )
        assertEquals(JoystickProtocolConstants.UDP_PACKET_SIZE, packet.size)

        val decoded = UdpPacketCodec.decode(packet)
        assertNotNull(decoded)
        assertEquals(JoystickProtocolConstants.PACKET_TYPE_INPUT, decoded!!.type)
        assertEquals(123456, decoded.sequence)
        assertEquals(original, decoded.state)

        packet[11] = (packet[11].toInt() xor 0xFF).toByte()
        assertNull(UdpPacketCodec.decode(packet))
    }
}
