package uz.alijonov.joystick.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.alijonov.joystick.bluetooth.BluetoothHidStatus
import uz.alijonov.joystick.network.UdpConnectionState
import uz.alijonov.joystick.shared.DpadDirection
import uz.alijonov.joystick.shared.HidKeyboardMapper
import uz.alijonov.joystick.ui.theme.JoystickColors
import uz.alijonov.joystick.ui.theme.JoystickSurfaceStyle

enum class AppMode(val titleUz: String) {
    HUB("Menyu"),
    JOYSTICK("Joystick"),
    REMOTE("Pult"),
    KEYBOARD("Klaviatura")
}

@Composable
fun StartHubScreen(
    surfaceStyle: JoystickSurfaceStyle,
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    onSelectMode: (AppMode) -> Unit,
    onOpenConnection: () -> Unit
) {
    Box(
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "JOYSTICK",
                        color = JoystickColors.PureWhite,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "by Alijonov  •  Joystick • Pult • Klaviatura",
                        color = JoystickColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }

                ConnectionStatusPill(
                    btStatus = btStatus,
                    udpState = udpState,
                    onClick = onOpenConnection
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HubModeCard(
                    title = "Joystick",
                    subtitle = "PlayStation geympad va o'yinlar",
                    icon = Icons.Rounded.SportsEsports,
                    accent = JoystickColors.OpticalCyan,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = { onSelectMode(AppMode.JOYSTICK) }
                )

                HubModeCard(
                    title = "Pult",
                    subtitle = "TV boshqaruvi, ovoz va media",
                    icon = Icons.Rounded.SettingsRemote,
                    accent = JoystickColors.EmeraldGlow,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = { onSelectMode(AppMode.REMOTE) }
                )

                HubModeCard(
                    title = "Klaviatura",
                    subtitle = "TV qidiruvi va havola yozish",
                    icon = Icons.Rounded.Keyboard,
                    accent = JoystickColors.OpticalCyan,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClick = { onSelectMode(AppMode.KEYBOARD) }
                )
            }
        }
    }
}

@Composable
private fun HubModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(
                1.2.dp,
                Brush.verticalGradient(listOf(JoystickColors.GlassSpecularTop, JoystickColors.GlassBorderSide)),
                shape
            )
            .clickable(onClick = onClick)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.28f), JoystickColors.ObsidianSurface)
                        )
                    )
                    .border(1.2.dp, accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                color = JoystickColors.PureWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = JoystickColors.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun TvRemoteScreen(
    surfaceStyle: JoystickSurfaceStyle,
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    onSelectMode: (AppMode) -> Unit,
    onOpenConnection: () -> Unit,
    onRemoteDpadTap: (DpadDirection) -> Unit,
    onRemoteOk: () -> Unit,
    onRemoteBack: () -> Unit,
    onRemoteHome: () -> Unit,
    onConsumerKey: (Int) -> Unit
) {
    Box(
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            ModeHeaderBar(
                activeMode = AppMode.REMOTE,
                btStatus = btStatus,
                udpState = udpState,
                onSelectMode = onSelectMode,
                onOpenConnection = onOpenConnection
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Domed TV D-Pad + OK Wheel
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                            )
                        )
                        .border(
                            1.4.dp,
                            Brush.verticalGradient(listOf(JoystickColors.GlassSpecularTop, JoystickColors.GlassBorderSide)),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteCircleButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Yuqoriga",
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                        onClick = { onRemoteDpadTap(DpadDirection.UP) }
                    )
                    RemoteCircleButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Pastga",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                        onClick = { onRemoteDpadTap(DpadDirection.DOWN) }
                    )
                    RemoteCircleButton(
                        icon = Icons.Rounded.KeyboardArrowLeft,
                        contentDescription = "Chapga",
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp),
                        onClick = { onRemoteDpadTap(DpadDirection.LEFT) }
                    )
                    RemoteCircleButton(
                        icon = Icons.Rounded.KeyboardArrowRight,
                        contentDescription = "O'ngga",
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp),
                        onClick = { onRemoteDpadTap(DpadDirection.RIGHT) }
                    )

                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        JoystickColors.OpticalCyan.copy(alpha = 0.34f),
                                        JoystickColors.EmeraldGlow.copy(alpha = 0.16f)
                                    )
                                )
                            )
                            .border(1.5.dp, JoystickColors.OpticalCyan, CircleShape)
                            .clickable(onClick = onRemoteOk),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "OK",
                            color = JoystickColors.OpticalCyan,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Right: Navigation, Volume & Media controls
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RemoteActionTile(
                            label = "Orqaga",
                            icon = Icons.Rounded.ArrowBack,
                            onClick = onRemoteBack
                        )
                        RemoteActionTile(
                            label = "Uy",
                            icon = Icons.Rounded.Home,
                            accent = JoystickColors.OpticalCyan,
                            onClick = onRemoteHome
                        )
                        RemoteActionTile(
                            label = "Qidiruv",
                            icon = Icons.Rounded.Search,
                            onClick = { onConsumerKey(HidKeyboardMapper.CONSUMER_SEARCH) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RemoteActionTile(
                            label = "Ovoz −",
                            icon = Icons.Rounded.VolumeDown,
                            onClick = { onConsumerKey(HidKeyboardMapper.CONSUMER_VOLUME_DOWN) }
                        )
                        RemoteActionTile(
                            label = "Ovozsiz",
                            icon = Icons.Rounded.VolumeOff,
                            onClick = { onConsumerKey(HidKeyboardMapper.CONSUMER_MUTE) }
                        )
                        RemoteActionTile(
                            label = "Ovoz +",
                            icon = Icons.Rounded.VolumeUp,
                            accent = JoystickColors.EmeraldGlow,
                            onClick = { onConsumerKey(HidKeyboardMapper.CONSUMER_VOLUME_UP) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RemoteActionTile(
                            label = "Play/Pause",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { onConsumerKey(HidKeyboardMapper.CONSUMER_PLAY_PAUSE) }
                        )
                        RemoteActionTile(
                            label = "Menyu",
                            icon = Icons.Rounded.Menu,
                            onClick = { onConsumerKey(HidKeyboardMapper.CONSUMER_MENU) }
                        )
                        RemoteActionTile(
                            label = "Klaviatura",
                            icon = Icons.Rounded.Keyboard,
                            accent = JoystickColors.OpticalCyan,
                            onClick = { onSelectMode(AppMode.KEYBOARD) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteCircleButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(50.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = JoystickColors.PureWhite,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun RemoteActionTile(
    label: String,
    icon: ImageVector,
    accent: Color = JoystickColors.PureWhite,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(102.dp)
            .height(64.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(1.dp, JoystickColors.GlassBorderSide, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = JoystickColors.PureWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun TvKeyboardScreen(
    surfaceStyle: JoystickSurfaceStyle,
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    onSelectMode: (AppMode) -> Unit,
    onOpenConnection: () -> Unit,
    onSendText: (String, Boolean) -> Unit,
    onSendKey: (Byte) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val isBtConnected = btStatus is BluetoothHidStatus.Connected

    Box(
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModeHeaderBar(
                activeMode = AppMode.KEYBOARD,
                btStatus = btStatus,
                udpState = udpState,
                onSelectMode = onSelectMode,
                onOpenConnection = onOpenConnection
            )

            if (!isBtConnected) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(JoystickColors.AmberPeak.copy(alpha = 0.14f))
                        .border(1.dp, JoystickColors.AmberPeak.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenConnection)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Klaviatura Bluetooth HID orqali ishlaydi. TV'ga ulash uchun shu yerni bosing.",
                        color = JoystickColors.AmberPeak,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "TV qidiruvi yoki havolani shu yerga yozing...",
                            color = JoystickColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JoystickColors.OpticalCyan,
                        unfocusedBorderColor = JoystickColors.GlassSpecularTop,
                        focusedTextColor = JoystickColors.PureWhite,
                        unfocusedTextColor = JoystickColors.PureWhite
                    ),
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = {
                        if (inputText.isNotEmpty()) {
                            onSendText(inputText, false)
                            inputText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JoystickColors.OpticalCyan,
                        contentColor = JoystickColors.ObsidianDeep
                    )
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yuborish", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        if (inputText.isNotEmpty()) {
                            onSendText(inputText, true)
                            inputText = ""
                        } else {
                            onSendKey(HidKeyboardMapper.KEY_ENTER)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JoystickColors.EmeraldGlow,
                        contentColor = JoystickColors.ObsidianDeep
                    )
                ) {
                    Icon(Icons.Rounded.KeyboardReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Qidirish", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Quick URL / text snippets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("http://", "https://", ".com", ".uz", ":8080").forEach { snippet ->
                    OutlinedButton(
                        onClick = { inputText += snippet },
                        border = BorderStroke(1.dp, JoystickColors.GlassBorderSide)
                    ) {
                        Text(snippet, color = JoystickColors.OpticalCyan, fontSize = 11.sp)
                    }
                }
            }

            // Direct TV special keys
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickKeyPill("O'chirish", Icons.Rounded.Backspace) {
                    onSendKey(HidKeyboardMapper.KEY_BACKSPACE)
                }
                QuickKeyPill("Bo'sh joy", null) {
                    onSendKey(HidKeyboardMapper.KEY_SPACE)
                }
                QuickKeyPill("Enter", Icons.Rounded.KeyboardReturn) {
                    onSendKey(HidKeyboardMapper.KEY_ENTER)
                }
                QuickKeyPill("←", null) { onSendKey(HidKeyboardMapper.KEY_LEFT) }
                QuickKeyPill("↑", null) { onSendKey(HidKeyboardMapper.KEY_UP) }
                QuickKeyPill("↓", null) { onSendKey(HidKeyboardMapper.KEY_DOWN) }
                QuickKeyPill("→", null) { onSendKey(HidKeyboardMapper.KEY_RIGHT) }
                QuickKeyPill("Esc", null) { onSendKey(HidKeyboardMapper.KEY_ESC) }
            }
        }
    }
}

@Composable
private fun QuickKeyPill(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(1.dp, JoystickColors.GlassBorderSide, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = JoystickColors.OpticalCyan,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            color = JoystickColors.PureWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ModeHeaderBar(
    activeMode: AppMode,
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    onSelectMode: (AppMode) -> Unit,
    onOpenConnection: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val menuShape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .clip(menuShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                        )
                    )
                    .border(1.dp, JoystickColors.GlassSpecularTop, menuShape)
                    .clickable { onSelectMode(AppMode.HUB) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = "Menyu",
                    tint = JoystickColors.OpticalCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text("Menyu", color = JoystickColors.PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }

            listOf(AppMode.JOYSTICK, AppMode.REMOTE, AppMode.KEYBOARD).forEach { mode ->
                val selected = mode == activeMode
                Box(
                    modifier = Modifier
                        .clip(menuShape)
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(
                                    listOf(
                                        JoystickColors.EmeraldGlow.copy(alpha = 0.28f),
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
                            menuShape
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mode.titleUz,
                        color = if (selected) JoystickColors.OpticalCyan else JoystickColors.PureWhite,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        ConnectionStatusPill(
            btStatus = btStatus,
            udpState = udpState,
            onClick = onOpenConnection
        )
    }
}

@Composable
fun ConnectionStatusPill(
    btStatus: BluetoothHidStatus,
    udpState: UdpConnectionState,
    onClick: () -> Unit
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
    val wifiText = when (udpState) {
        is UdpConnectionState.Connected -> "Wi-Fi: ${udpState.rttMs}ms"
        is UdpConnectionState.Connecting -> "Wi-Fi: ..."
        is UdpConnectionState.Error -> "Wi-Fi: Xato"
        is UdpConnectionState.Idle -> null
    }
    val isConnected = btStatus is BluetoothHidStatus.Connected || udpState is UdpConnectionState.Connected
    val shape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(JoystickColors.GlassTopFill, JoystickColors.GlassBottomFill)
                )
            )
            .border(1.dp, JoystickColors.GlassSpecularTop, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (isConnected) JoystickColors.EmeraldGlow else JoystickColors.TextSecondary)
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
            modifier = Modifier.size(15.dp)
        )
    }
}
