package uz.alijonov.joystick.ui

import android.bluetooth.BluetoothDevice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import uz.alijonov.joystick.bluetooth.BluetoothHidStatus
import uz.alijonov.joystick.data.ControlId
import uz.alijonov.joystick.data.ControlPlacement
import uz.alijonov.joystick.network.DiscoveredTv
import uz.alijonov.joystick.network.UdpConnectionState
import uz.alijonov.joystick.shared.GamepadButton
import uz.alijonov.joystick.shared.GamepadState
import uz.alijonov.joystick.shared.JoystickProtocolConstants
import uz.alijonov.joystick.ui.components.AnalogStickControl
import uz.alijonov.joystick.ui.components.EditableControlWrapper
import uz.alijonov.joystick.ui.components.PlayStationDpad
import uz.alijonov.joystick.ui.components.PlayStationFaceButtons
import uz.alijonov.joystick.ui.components.ShoulderPillButton
import uz.alijonov.joystick.ui.components.SystemPillButton
import uz.alijonov.joystick.ui.theme.JoystickColors
import uz.alijonov.joystick.ui.theme.JoystickSurfaceStyle

@Composable
fun GamepadScreen(
    gamepadState: GamepadState,
    layout: Map<ControlId, ControlPlacement>,
    surfaceStyle: JoystickSurfaceStyle,
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    hapticEnabled: Boolean,
    onButtonChanged: (GamepadButton, Boolean) -> Unit,
    onDpadChanged: (Int) -> Unit,
    onLeftStickChanged: (Byte, Byte) -> Unit,
    onRightStickChanged: (Byte, Byte) -> Unit,
    onLayoutChanged: (Map<ControlId, ControlPlacement>) -> Unit,
    onSaveLayout: () -> Unit,
    onResetLayout: () -> Unit,
    onToggleHaptic: () -> Unit,
    onOpenHub: () -> Unit,
    onOpenConnection: () -> Unit
) {
    var isEditMode by remember { mutableStateOf(false) }
    var selectedControl by remember { mutableStateOf(ControlId.FACE_BUTTONS) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (surfaceStyle == JoystickSurfaceStyle.AMOLED_BLACK) {
                    JoystickColors.AmoledBlack
                } else {
                    JoystickColors.ObsidianDeep
                }
            )
    ) {
        if (surfaceStyle == JoystickSurfaceStyle.SMOKED_GLASS) {
            SmokedGlassAmbientBackdrop(modifier = Modifier.fillMaxSize())
        }

        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        fun moveControl(id: ControlId, dxFraction: Float, dyFraction: Float) {
            val current = layout[id] ?: return
            val updated = current.copy(
                xFraction = (current.xFraction + dxFraction).coerceIn(0.05f, 0.95f),
                yFraction = (current.yFraction + dyFraction).coerceIn(0.08f, 0.92f)
            )
            onLayoutChanged(layout + (id to updated))
        }

        ControlId.entries.forEach { id ->
            val placement = layout[id] ?: return@forEach
            if (!placement.isVisible) return@forEach

            val (baseW, baseH) = when (id) {
                ControlId.DPAD, ControlId.FACE_BUTTONS -> 160.dp to 160.dp
                ControlId.LEFT_STICK, ControlId.RIGHT_STICK -> 136.dp to 136.dp
                ControlId.L1, ControlId.L2, ControlId.R1, ControlId.R2 -> 86.dp to 44.dp
                ControlId.L3, ControlId.R3 -> 56.dp to 38.dp
                ControlId.PS_HOME -> 48.dp to 48.dp
                ControlId.SELECT, ControlId.START -> 68.dp to 32.dp
            }

            EditableControlWrapper(
                controlId = id,
                placement = placement,
                containerWidthPx = widthPx,
                containerHeightPx = heightPx,
                baseWidth = baseW,
                baseHeight = baseH,
                isEditMode = isEditMode,
                isSelected = selectedControl == id,
                onSelect = { selectedControl = it },
                onMove = ::moveControl
            ) {
                when (id) {
                    ControlId.L2 -> ShoulderPillButton(
                        label = "L2",
                        isPressed = gamepadState.isPressed(GamepadButton.L2),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.L2, it) }
                    )

                    ControlId.L1 -> ShoulderPillButton(
                        label = "L1",
                        isPressed = gamepadState.isPressed(GamepadButton.L1),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.L1, it) }
                    )

                    ControlId.R1 -> ShoulderPillButton(
                        label = "R1",
                        isPressed = gamepadState.isPressed(GamepadButton.R1),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.R1, it) }
                    )

                    ControlId.R2 -> ShoulderPillButton(
                        label = "R2",
                        isPressed = gamepadState.isPressed(GamepadButton.R2),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.R2, it) }
                    )

                    ControlId.L3 -> ShoulderPillButton(
                        label = "L3",
                        isPressed = gamepadState.isPressed(GamepadButton.L3),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.L3, it) }
                    )

                    ControlId.R3 -> ShoulderPillButton(
                        label = "R3",
                        isPressed = gamepadState.isPressed(GamepadButton.R3),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.R3, it) }
                    )

                    ControlId.SELECT -> SystemPillButton(
                        label = "SELECT",
                        isPressed = gamepadState.isPressed(GamepadButton.SELECT),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.SELECT, it) }
                    )

                    ControlId.PS_HOME -> SystemPillButton(
                        label = "PS",
                        isPsHome = true,
                        isPressed = gamepadState.isPressed(GamepadButton.PS_HOME),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.PS_HOME, it) }
                    )

                    ControlId.START -> SystemPillButton(
                        label = "START",
                        isPressed = gamepadState.isPressed(GamepadButton.START),
                        isEditMode = isEditMode,
                        onPressChanged = { onButtonChanged(GamepadButton.START, it) }
                    )

                    ControlId.DPAD -> PlayStationDpad(
                        dpadMask = gamepadState.dpadMask,
                        isEditMode = isEditMode,
                        onDpadChanged = onDpadChanged
                    )

                    ControlId.FACE_BUTTONS -> PlayStationFaceButtons(
                        pressedButtonsMask = gamepadState.buttonsMask,
                        isEditMode = isEditMode,
                        onButtonChanged = onButtonChanged
                    )

                    ControlId.LEFT_STICK -> AnalogStickControl(
                        label = "L",
                        isEditMode = isEditMode,
                        onAxisChanged = onLeftStickChanged
                    )

                    ControlId.RIGHT_STICK -> AnalogStickControl(
                        label = "R",
                        isEditMode = isEditMode,
                        onAxisChanged = onRightStickChanged
                    )
                }
            }
        }

        TopStatusBar(
            btStatus = btStatus,
            udpState = udpState,
            hapticEnabled = hapticEnabled,
            isEditMode = isEditMode,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp),
            onOpenHub = {
                if (isEditMode) {
                    onSaveLayout()
                    isEditMode = false
                }
                onOpenHub()
            },
            onOpenConnection = onOpenConnection,
            onToggleHaptic = onToggleHaptic,
            onToggleEditMode = {
                if (isEditMode) onSaveLayout()
                isEditMode = !isEditMode
            }
        )

        if (isEditMode) {
            val hiddenControls = ControlId.entries.filter { layout[it]?.isVisible == false }
            val activePlacement = layout[selectedControl]?.takeIf { it.isVisible }
                ?: ControlId.entries.firstOrNull { layout[it]?.isVisible == true }?.let {
                    selectedControl = it
                    layout[it]
                }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hiddenControls.isNotEmpty()) {
                    HiddenControlsRestoreBar(
                        hiddenControls = hiddenControls,
                        onRestoreControl = { id ->
                            val current = layout[id] ?: return@HiddenControlsRestoreBar
                            onLayoutChanged(layout + (id to current.copy(isVisible = true)))
                            selectedControl = id
                        },
                        onRestoreAll = {
                            val restored = layout.mapValues { (_, p) -> p.copy(isVisible = true) }
                            onLayoutChanged(restored)
                        }
                    )
                }

                if (activePlacement != null) {
                    LayoutEditorToolbar(
                        selectedControl = selectedControl,
                        placement = activePlacement,
                        onScaleChange = { newScale ->
                            onLayoutChanged(layout + (selectedControl to activePlacement.copy(scale = newScale)))
                        },
                        onAlphaChange = { newAlpha ->
                            onLayoutChanged(layout + (selectedControl to activePlacement.copy(alpha = newAlpha)))
                        },
                        onHideControl = {
                            val updated = layout + (selectedControl to activePlacement.copy(isVisible = false))
                            onLayoutChanged(updated)
                            val nextVisible = ControlId.entries.firstOrNull { updated[it]?.isVisible == true }
                            if (nextVisible != null) {
                                selectedControl = nextVisible
                            }
                        },
                        onReset = onResetLayout,
                        onDone = {
                            onSaveLayout()
                            isEditMode = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun SmokedGlassAmbientBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(JoystickColors.ObsidianDeep, JoystickColors.ObsidianSurface)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    JoystickColors.EmeraldGlow.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.18f, size.height * 0.22f),
                radius = size.maxDimension * 0.45f
            ),
            radius = size.maxDimension * 0.45f,
            center = Offset(size.width * 0.18f, size.height * 0.22f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    JoystickColors.OpticalCyan.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.82f, size.height * 0.78f),
                radius = size.maxDimension * 0.45f
            ),
            radius = size.maxDimension * 0.45f,
            center = Offset(size.width * 0.82f, size.height * 0.78f)
        )
    }
}

@Composable
private fun TopStatusBar(
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    hapticEnabled: Boolean,
    isEditMode: Boolean,
    modifier: Modifier = Modifier,
    onOpenHub: () -> Unit,
    onOpenConnection: () -> Unit,
    onToggleHaptic: () -> Unit,
    onToggleEditMode: () -> Unit
) {
    val btText = when (btStatus) {
        is BluetoothHidStatus.Connected -> "BT: ${btStatus.deviceName}"
        is BluetoothHidStatus.Connecting -> "BT: Ulanmoqda..."
        is BluetoothHidStatus.WaitingForHost -> "BT: Kutilmoqda"
        is BluetoothHidStatus.BluetoothDisabled -> "BT: O'chiq"
        is BluetoothHidStatus.MissingPermission -> "BT: Ruxsat yo'q"
        is BluetoothHidStatus.Registering -> "BT: Tayyor..."
        is BluetoothHidStatus.Error -> "BT: Xato"
        is BluetoothHidStatus.Idle -> "BT: Tayyor emas"
    }
    val isConnected = btStatus is BluetoothHidStatus.Connected || udpState is UdpConnectionState.Connected

    val wifiText = when (udpState) {
        is UdpConnectionState.Connected -> "Wi-Fi: ${udpState.rttMs}ms"
        is UdpConnectionState.Connecting -> "Wi-Fi: ..."
        is UdpConnectionState.Error -> "Wi-Fi: Xato"
        is UdpConnectionState.Idle -> null
    }

    val barShape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(barShape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(JoystickColors.GlassSpecularTop, JoystickColors.GlassBorderSide)),
                barShape
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onOpenHub,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = "Menyu",
                tint = JoystickColors.OpticalCyan,
                modifier = Modifier.size(17.dp)
            )
        }

        Row(
            modifier = Modifier
                .clip(barShape)
                .clickable(onClick = onOpenConnection)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (isConnected) JoystickColors.EmeraldGlow else JoystickColors.TextSecondary
                    )
            )
            Text(
                text = if (wifiText != null) "$btText  •  $wifiText" else btText,
                color = JoystickColors.PureWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Ulanish",
                tint = JoystickColors.OpticalCyan,
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(
            onClick = onToggleHaptic,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Vibration,
                contentDescription = "Vibratsiya",
                tint = if (hapticEnabled) JoystickColors.OpticalCyan else JoystickColors.TextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }

        IconButton(
            onClick = onToggleEditMode,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Tune,
                contentDescription = "Tuzilma",
                tint = if (isEditMode) JoystickColors.EmeraldGlow else JoystickColors.PureWhite,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun HiddenControlsRestoreBar(
    hiddenControls: List<ControlId>,
    onRestoreControl: (ControlId) -> Unit,
    onRestoreAll: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(1.dp, JoystickColors.EmeraldGlow.copy(alpha = 0.45f), shape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Yashirilgan (${hiddenControls.size}):",
            color = JoystickColors.TextSecondary,
            fontSize = 11.sp
        )
        hiddenControls.forEach { id ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(JoystickColors.EmeraldGlow.copy(alpha = 0.18f))
                    .border(1.dp, JoystickColors.EmeraldGlow.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .clickable { onRestoreControl(id) }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Qaytarish",
                    tint = JoystickColors.EmeraldGlow,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = id.titleUz,
                    color = JoystickColors.PureWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        if (hiddenControls.size > 1) {
            Text(
                text = "Hammasini qaytarish",
                color = JoystickColors.OpticalCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onRestoreAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun LayoutEditorToolbar(
    selectedControl: ControlId,
    placement: ControlPlacement,
    modifier: Modifier = Modifier,
    onScaleChange: (Float) -> Unit,
    onAlphaChange: (Float) -> Unit,
    onHideControl: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(1.dp, JoystickColors.OpticalCyan.copy(alpha = 0.55f), shape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = selectedControl.titleUz,
            color = JoystickColors.OpticalCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("O'lcham", color = JoystickColors.TextSecondary, fontSize = 11.sp)
            Slider(
                value = placement.scale,
                onValueChange = onScaleChange,
                valueRange = 0.6f..1.6f,
                modifier = Modifier.width(86.dp),
                colors = SliderDefaults.colors(
                    thumbColor = JoystickColors.OpticalCyan,
                    activeTrackColor = JoystickColors.OpticalCyan
                )
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Shaffoflik", color = JoystickColors.TextSecondary, fontSize = 11.sp)
            Slider(
                value = placement.alpha,
                onValueChange = onAlphaChange,
                valueRange = 0.25f..1.0f,
                modifier = Modifier.width(86.dp),
                colors = SliderDefaults.colors(
                    thumbColor = JoystickColors.OpticalCyan,
                    activeTrackColor = JoystickColors.OpticalCyan
                )
            )
        }

        OutlinedButton(
            onClick = onHideControl,
            border = BorderStroke(1.dp, JoystickColors.CrimsonAlert.copy(alpha = 0.65f))
        ) {
            Icon(
                imageVector = Icons.Rounded.VisibilityOff,
                contentDescription = "Olib tashlash",
                tint = JoystickColors.CrimsonAlert,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Olib tashlash", color = JoystickColors.CrimsonAlert, fontSize = 11.sp)
        }

        OutlinedButton(
            onClick = onReset,
            border = BorderStroke(1.dp, JoystickColors.GlassSpecularTop)
        ) {
            Text("Qaytarish", color = JoystickColors.PureWhite, fontSize = 11.sp)
        }

        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(
                containerColor = JoystickColors.OpticalCyan,
                contentColor = JoystickColors.ObsidianDeep
            )
        ) {
            Text("Saqlash", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ConnectionDialog(
    surfaceStyle: JoystickSurfaceStyle,
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    discoveredTvs: List<DiscoveredTv>,
    isMdnsScanning: Boolean,
    initialManualIp: String,
    bondedDevices: List<BluetoothDevice>,
    onDismiss: () -> Unit,
    onSelectSurfaceStyle: (JoystickSurfaceStyle) -> Unit,
    onRequestBtPermissions: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onConnectBtDevice: (BluetoothDevice) -> Unit,
    onDisconnectBt: () -> Unit,
    onStartMdnsScan: () -> Unit,
    onConnectUdp: (String, Int) -> Unit,
    onDisconnectUdp: () -> Unit
) {
    var manualIp by remember { mutableStateOf(initialManualIp) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(22.dp),
            color = JoystickColors.SurfaceDark,
            border = BorderStroke(1.dp, JoystickColors.GlassSpecularTop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(JoystickColors.ObsidianSurface, JoystickColors.ObsidianDeep)
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Joystick sozlamalari",
                            color = JoystickColors.PureWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "by Alijonov  •  Smoked Optical Glass III",
                            color = JoystickColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JoystickSurfaceStyle.entries.forEach { style ->
                            val selected = style == surfaceStyle
                            val pillShape = RoundedCornerShape(50)
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(
                                        if (selected) {
                                            Brush.horizontalGradient(
                                                listOf(
                                                    JoystickColors.EmeraldGlow.copy(alpha = 0.30f),
                                                    JoystickColors.OpticalCyan.copy(alpha = 0.28f)
                                                )
                                            )
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                                            )
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) JoystickColors.OpticalCyan else JoystickColors.GlassBorderSide,
                                        pillShape
                                    )
                                    .clickable { onSelectSurfaceStyle(style) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = style.labelUz,
                                    color = if (selected) JoystickColors.OpticalCyan else JoystickColors.PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Yopish",
                                tint = JoystickColors.PureWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                                )
                            )
                            .border(1.dp, JoystickColors.GlassBorderSide, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = JoystickColors.OpticalCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Bluetooth HID (Asosiy)",
                                color = JoystickColors.PureWhite,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }

                        Text(
                            text = "Joystick, Pult va Klaviatura sifatida TV'ga ilovasiz ulanadi.",
                            color = JoystickColors.TextSecondary,
                            fontSize = 11.sp
                        )

                        if (btStatus is BluetoothHidStatus.MissingPermission) {
                            Button(
                                onClick = onRequestBtPermissions,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = JoystickColors.OpticalCyan,
                                    contentColor = JoystickColors.ObsidianDeep
                                )
                            ) {
                                Text("Bluetooth ruxsatini berish", fontSize = 12.sp)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onMakeDiscoverable,
                                    border = BorderStroke(1.dp, JoystickColors.OpticalCyan.copy(alpha = 0.6f))
                                ) {
                                    Text("Ko'rinadigan qilish", color = JoystickColors.OpticalCyan, fontSize = 11.sp)
                                }
                                if (btStatus is BluetoothHidStatus.Connected) {
                                    OutlinedButton(
                                        onClick = onDisconnectBt,
                                        border = BorderStroke(1.dp, JoystickColors.CrimsonAlert.copy(alpha = 0.6f))
                                    ) {
                                        Text("Uzish", color = JoystickColors.CrimsonAlert, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Saqlangan qurilmalar:",
                            color = JoystickColors.TextSecondary,
                            fontSize = 11.sp
                        )

                        if (bondedDevices.isEmpty()) {
                            Text(
                                text = "Ulangan qurilmalar topilmadi",
                                color = JoystickColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        } else {
                            bondedDevices.forEach { device ->
                                val name = try {
                                    device.name ?: device.address
                                } catch (_: SecurityException) {
                                    device.address
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(JoystickColors.SurfaceElevated.copy(alpha = 0.85f))
                                        .border(1.dp, JoystickColors.GlassBorderSide, RoundedCornerShape(10.dp))
                                        .clickable { onConnectBtDevice(device) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(name, color = JoystickColors.PureWhite, fontSize = 12.sp)
                                    Text("Ulash", color = JoystickColors.OpticalCyan, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                                )
                            )
                            .border(1.dp, JoystickColors.GlassBorderSide, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = JoystickColors.EmeraldGlow
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Wi-Fi UDP (Tezkor)",
                                    color = JoystickColors.PureWhite,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                            IconButton(onClick = onStartMdnsScan, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Qidirish",
                                    tint = JoystickColors.OpticalCyan
                                )
                            }
                        }

                        Text(
                            text = if (isMdnsScanning) "Tarmoqdan Joystick TV qidirilmoqda..." else "Joystick TV avtomatik qidiruvi:",
                            color = JoystickColors.TextSecondary,
                            fontSize = 11.sp
                        )

                        discoveredTvs.forEach { tv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JoystickColors.SurfaceElevated.copy(alpha = 0.85f))
                                    .border(1.dp, JoystickColors.GlassBorderSide, RoundedCornerShape(10.dp))
                                    .clickable {
                                        manualIp = tv.hostAddress
                                        onConnectUdp(tv.hostAddress, tv.port)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(tv.serviceName, color = JoystickColors.PureWhite, fontSize = 12.sp)
                                    Text("${tv.hostAddress}:${tv.port}", color = JoystickColors.TextSecondary, fontSize = 10.sp)
                                }
                                Text("Ulash", color = JoystickColors.EmeraldGlow, fontSize = 11.sp)
                            }
                        }

                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            label = { Text("TV IP manzili (masalan: 10.24.91.244)", fontSize = 11.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JoystickColors.OpticalCyan,
                                unfocusedBorderColor = JoystickColors.GlassBorderSide,
                                focusedTextColor = JoystickColors.PureWhite,
                                unfocusedTextColor = JoystickColors.PureWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onConnectUdp(manualIp, JoystickProtocolConstants.UDP_PORT)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = JoystickColors.OpticalCyan,
                                    contentColor = JoystickColors.ObsidianDeep
                                )
                            ) {
                                Text("Wi-Fi orqali ulash", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            if (udpState !is UdpConnectionState.Idle) {
                                OutlinedButton(
                                    onClick = onDisconnectUdp,
                                    border = BorderStroke(1.dp, JoystickColors.CrimsonAlert.copy(alpha = 0.6f))
                                ) {
                                    Text("Uzish", color = JoystickColors.CrimsonAlert, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
