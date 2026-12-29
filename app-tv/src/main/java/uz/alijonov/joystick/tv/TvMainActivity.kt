package uz.alijonov.joystick.tv

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.alijonov.joystick.shared.DpadDirection
import uz.alijonov.joystick.shared.GamepadButton
import uz.alijonov.joystick.shared.GamepadState
import uz.alijonov.joystick.shared.JoystickProtocolConstants
import uz.alijonov.joystick.tv.service.TvInputBridgeState
import uz.alijonov.joystick.tv.service.TvReceiverStatus
import uz.alijonov.joystick.tv.service.UdpReceiverService
import java.net.Inet4Address
import java.net.NetworkInterface

private val ObsidianDeep = Color(0xFF05080D)
private val ObsidianSurface = Color(0xFF060B10)
private val GlassTop = Color(0x14FFFFFF)
private val GlassBottom = Color(0xC2080E14)
private val GlassSpecular = Color(0x3DFFFFFF)
private val GlassSideBorder = Color(0x1FFFFFFF)
private val OpticalCyan = Color(0xFF00F5D4)
private val EmeraldGlow = Color(0xFF10B981)
private val OpticalCyanDim = Color(0x3300F5D4)
private val PureWhite = Color(0xFFFFFFFF)
private val TextMuted = Color(0xFF94A3B8)

class TvMainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val serviceIntent = Intent(this, UdpReceiverService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)

        setContent {
            val gamepadState by TvInputBridgeState.gamepadState.collectAsState()
            val receiverStatus by TvInputBridgeState.receiverStatus.collectAsState()
            val accessibilityEnabled by TvInputBridgeState.accessibilityEnabled.collectAsState()
            var localIp by remember { mutableStateOf("Aniqlanmoqda...") }

            LaunchedEffect(Unit) {
                localIp = withContext(Dispatchers.IO) { resolveLocalIpv4Address() }
            }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = OpticalCyan,
                    secondary = EmeraldGlow,
                    background = ObsidianDeep,
                    surface = ObsidianSurface,
                    onBackground = PureWhite,
                    onSurface = PureWhite
                )
            ) {
                TvDashboardScreen(
                    localIp = localIp,
                    receiverStatus = receiverStatus,
                    gamepadState = gamepadState,
                    accessibilityEnabled = accessibilityEnabled,
                    onOpenAccessibilitySettings = ::openTvAccessibilitySettings
                )
            }
        }
    }

    private fun openTvAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveLocalIpv4Address(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: continue
                    }
                }
            }
            "Wi-Fi ulanmagan"
        } catch (_: Exception) {
            "Aniqlab bo'lmadi"
        }
    }
}

@Composable
private fun TvDashboardScreen(
    localIp: String,
    receiverStatus: TvReceiverStatus,
    gamepadState: GamepadState,
    accessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(ObsidianDeep)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(ObsidianDeep, ObsidianSurface)))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(EmeraldGlow.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.2f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.15f, size.height * 0.2f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(OpticalCyan.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.8f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.85f, size.height * 0.8f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(36.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "JOYSTICK TV",
                        color = PureWhite,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "by Alijonov  •  Past kechikishli Wi-Fi Gamepad qabul qiluvchi",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusBadge(
                        label = if (receiverStatus.isMdnsRegistered) "mDNS: Faol" else "mDNS: O'chiq",
                        active = receiverStatus.isMdnsRegistered
                    )
                    StatusBadge(
                        label = if (receiverStatus.connectedClientIp != null) {
                            "Ulandi: ${receiverStatus.connectedClientIp}"
                        } else {
                            "Ulanish kutilmoqda"
                        },
                        active = receiverStatus.connectedClientIp != null
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cardShape = RoundedCornerShape(20.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cardShape)
                        .background(Brush.verticalGradient(listOf(GlassTop, GlassBottom)))
                        .border(1.dp, Brush.verticalGradient(listOf(GlassSpecular, GlassSideBorder)), cardShape)
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Tarmoq ma'lumotlari",
                        color = OpticalCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    InfoRow("TV IP manzili", "$localIp : ${JoystickProtocolConstants.UDP_PORT}")
                    InfoRow("Qabul qilingan paketlar", "${receiverStatus.packetsReceived}")
                    InfoRow(
                        "Tizim ko'prigi",
                        if (accessibilityEnabled) "Yoqilgan (Faol)" else "O'chirilgan"
                    )

                    if (!accessibilityEnabled) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onOpenAccessibilitySettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OpticalCyan,
                                contentColor = ObsidianDeep
                            )
                        ) {
                            Text(
                                text = "Maxsus imkoniyatni yoqish",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1.3f)
                        .clip(cardShape)
                        .background(Brush.verticalGradient(listOf(GlassTop, GlassBottom)))
                        .border(1.dp, Brush.verticalGradient(listOf(GlassSpecular, GlassSideBorder)), cardShape)
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Jonli tugma indikatori",
                        color = OpticalCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            IndicatorChip("↑", gamepadState.isDpadPressed(DpadDirection.UP))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IndicatorChip("←", gamepadState.isDpadPressed(DpadDirection.LEFT))
                                IndicatorChip("→", gamepadState.isDpadPressed(DpadDirection.RIGHT))
                            }
                            IndicatorChip("↓", gamepadState.isDpadPressed(DpadDirection.DOWN))
                        }

                        StickIndicator("L", gamepadState.leftX, gamepadState.leftY)
                        StickIndicator("R", gamepadState.rightX, gamepadState.rightY)

                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            IndicatorChip("△", gamepadState.isPressed(GamepadButton.TRIANGLE))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IndicatorChip("□", gamepadState.isPressed(GamepadButton.SQUARE))
                                IndicatorChip("○", gamepadState.isPressed(GamepadButton.CIRCLE))
                            }
                            IndicatorChip("×", gamepadState.isPressed(GamepadButton.CROSS))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IndicatorChip("L2", gamepadState.isPressed(GamepadButton.L2))
                        IndicatorChip("L1", gamepadState.isPressed(GamepadButton.L1))
                        IndicatorChip("SELECT", gamepadState.isPressed(GamepadButton.SELECT))
                        IndicatorChip("PS", gamepadState.isPressed(GamepadButton.PS_HOME))
                        IndicatorChip("START", gamepadState.isPressed(GamepadButton.START))
                        IndicatorChip("R1", gamepadState.isPressed(GamepadButton.R1))
                        IndicatorChip("R2", gamepadState.isPressed(GamepadButton.R2))
                    }
                }
            }

            Text(
                text = "Maslahat: Telefondagi Joystick ilovasidan Bluetooth orqali o'yinlarda, Wi-Fi orqali esa TV menyusida foydalaning.",
                color = TextMuted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun StatusBadge(label: String, active: Boolean) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (active) Brush.horizontalGradient(listOf(EmeraldGlow.copy(alpha = 0.24f), OpticalCyanDim))
                else Brush.verticalGradient(listOf(GlassTop, GlassBottom))
            )
            .border(1.dp, if (active) OpticalCyan else GlassSideBorder, shape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (active) EmeraldGlow else TextMuted)
        )
        Text(text = label, color = PureWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, color = TextMuted, fontSize = 13.sp)
        Text(text = value, color = PureWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun IndicatorChip(label: String, active: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (active) OpticalCyanDim else ObsidianDeep.copy(alpha = 0.75f))
            .border(1.dp, if (active) OpticalCyan else GlassSideBorder, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) OpticalCyan else PureWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StickIndicator(label: String, x: Byte, y: Byte) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val radius = size.minDimension * 0.44f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = GlassSpecular,
                radius = radius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            val dx = (x / 127f) * (radius * 0.65f)
            val dy = (y / 127f) * (radius * 0.65f)
            val isMoved = x.toInt() != 0 || y.toInt() != 0
            drawCircle(
                color = if (isMoved) OpticalCyan else PureWhite,
                radius = 7.dp.toPx(),
                center = Offset(center.x + dx, center.y + dy)
            )
        }
        Text(text = label, color = TextMuted, fontSize = 11.sp)
    }
}
