package uz.alijonov.joystick

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import uz.alijonov.joystick.bluetooth.BluetoothHidService
import uz.alijonov.joystick.bluetooth.BluetoothHidStatus
import uz.alijonov.joystick.data.ControlId
import uz.alijonov.joystick.data.ControlPlacement
import uz.alijonov.joystick.data.HapticManager
import uz.alijonov.joystick.data.LayoutPreferences
import uz.alijonov.joystick.network.MdnsDiscoveryManager
import uz.alijonov.joystick.network.UdpTransportClient
import uz.alijonov.joystick.shared.GamepadButton
import uz.alijonov.joystick.shared.GamepadState
import uz.alijonov.joystick.ui.GamepadScreen
import uz.alijonov.joystick.ui.theme.JoystickSurfaceStyle
import uz.alijonov.joystick.ui.theme.JoystickTheme

class MainActivity : ComponentActivity() {

    private lateinit var layoutPrefs: LayoutPreferences
    private lateinit var hapticManager: HapticManager
    private lateinit var mdnsDiscovery: MdnsDiscoveryManager
    private lateinit var udpClient: UdpTransportClient

    private val gamepadStateFlow = MutableStateFlow(GamepadState())
    private val layoutFlow = MutableStateFlow<Map<ControlId, ControlPlacement>>(emptyMap())
    private val surfaceStyleFlow = MutableStateFlow(JoystickSurfaceStyle.SMOKED_GLASS)
    private val hapticEnabledFlow = MutableStateFlow(true)
    private val btStatusFlow = MutableStateFlow<BluetoothHidStatus>(BluetoothHidStatus.Idle)

    private var hidService: BluetoothHidService? = null
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? BluetoothHidService.LocalBinder ?: return
            val boundService = binder.getService()
            hidService = boundService
            isBound = true
            btStatusFlow.value = boundService.status.value
            lifecycleScopeCollectStatus(boundService)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            hidService = null
            isBound = false
            btStatusFlow.value = BluetoothHidStatus.Idle
        }
    }

    private var statusCollectJob: kotlinx.coroutines.Job? = null

    private fun lifecycleScopeCollectStatus(service: BluetoothHidService) {
        statusCollectJob?.cancel()
        statusCollectJob = lifecycleScope.launch {
            service.status.collect { status ->
                btStatusFlow.value = status
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            startAndBindHidService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        layoutPrefs = LayoutPreferences(applicationContext)
        hapticManager = HapticManager(applicationContext)
        mdnsDiscovery = MdnsDiscoveryManager(applicationContext)
        udpClient = UdpTransportClient()

        layoutFlow.value = layoutPrefs.loadAll()
        surfaceStyleFlow.value = layoutPrefs.getSurfaceStyle()
        val hapticInit = layoutPrefs.isHapticEnabled()
        hapticEnabledFlow.value = hapticInit
        hapticManager.isEnabled = hapticInit

        if (hasRequiredPermissions()) {
            startAndBindHidService()
        } else {
            requestRequiredPermissions()
        }

        setContent {
            val gamepadState by gamepadStateFlow.collectAsState()
            val layout by layoutFlow.collectAsState()
            val surfaceStyle by surfaceStyleFlow.collectAsState()
            val btStatus by btStatusFlow.collectAsState()
            val udpState by udpClient.state.collectAsState()
            val discoveredTvs by mdnsDiscovery.discoveredTvs.collectAsState()
            val isMdnsScanning by mdnsDiscovery.isScanning.collectAsState()
            val hapticEnabled by hapticEnabledFlow.collectAsState()

            JoystickTheme {
                GamepadScreen(
                    gamepadState = gamepadState,
                    layout = layout,
                    surfaceStyle = surfaceStyle,
                    btStatus = btStatus,
                    udpState = udpState,
                    discoveredTvs = discoveredTvs,
                    isMdnsScanning = isMdnsScanning,
                    hapticEnabled = hapticEnabled,
                    initialManualIp = layoutPrefs.getLastManualIp(),
                    bondedDevicesProvider = { hidService?.getBondedDevices().orEmpty() },
                    onButtonChanged = ::handleButtonChanged,
                    onDpadChanged = ::handleDpadChanged,
                    onLeftStickChanged = ::handleLeftStickChanged,
                    onRightStickChanged = ::handleRightStickChanged,
                    onLayoutChanged = { layoutFlow.value = it },
                    onSaveLayout = { layoutPrefs.saveAll(layoutFlow.value) },
                    onResetLayout = { layoutFlow.value = layoutPrefs.resetToDefaults() },
                    onToggleHaptic = {
                        val next = !hapticEnabledFlow.value
                        hapticEnabledFlow.value = next
                        hapticManager.isEnabled = next
                        layoutPrefs.setHapticEnabled(next)
                    },
                    onSelectSurfaceStyle = { style ->
                        surfaceStyleFlow.value = style
                        layoutPrefs.setSurfaceStyle(style)
                    },
                    onRequestBtPermissions = ::requestRequiredPermissions,
                    onMakeDiscoverable = ::makeBluetoothDiscoverable,
                    onConnectBtDevice = { device -> hidService?.connectToDevice(device) },
                    onDisconnectBt = { hidService?.disconnectCurrentHost() },
                    onStartMdnsScan = { mdnsDiscovery.startDiscovery() },
                    onStopMdnsScan = { mdnsDiscovery.stopDiscovery() },
                    onConnectUdp = { host, port ->
                        layoutPrefs.setLastManualIp(host)
                        udpClient.connect(host, port)
                    },
                    onDisconnectUdp = { udpClient.disconnect() }
                )
            }
        }
    }

    private fun handleButtonChanged(button: GamepadButton, pressed: Boolean) {
        val prev = gamepadStateFlow.value
        val nextMask = if (pressed) {
            prev.buttonsMask or button.bitMask
        } else {
            prev.buttonsMask and button.bitMask.inv()
        }
        if (nextMask != prev.buttonsMask) {
            if (pressed) hapticManager.triggerClick()
            val next = prev.copy(
                buttonsMask = nextMask,
                l2Analog = if (button == GamepadButton.L2) (if (pressed) 255 else 0) else prev.l2Analog,
                r2Analog = if (button == GamepadButton.R2) (if (pressed) 255 else 0) else prev.r2Analog
            )
            publishState(next)
        }
    }

    private fun handleDpadChanged(dpadMask: Int) {
        val prev = gamepadStateFlow.value
        if (prev.dpadMask != dpadMask) {
            if (dpadMask != 0) {
                hapticManager.triggerTick()
            }
            publishState(prev.copy(dpadMask = dpadMask))
        }
    }

    private fun handleLeftStickChanged(x: Byte, y: Byte) {
        val prev = gamepadStateFlow.value
        if (prev.leftX != x || prev.leftY != y) {
            publishState(prev.copy(leftX = x, leftY = y))
        }
    }

    private fun handleRightStickChanged(x: Byte, y: Byte) {
        val prev = gamepadStateFlow.value
        if (prev.rightX != x || prev.rightY != y) {
            publishState(prev.copy(rightX = x, rightY = y))
        }
    }

    private fun publishState(next: GamepadState) {
        gamepadStateFlow.value = next
        hidService?.sendGamepadState(next)
        udpClient.sendGamepadState(next)
    }

    private fun startAndBindHidService() {
        val intent = Intent(this, BluetoothHidService::class.java)
        ContextCompat.startForegroundService(this, intent)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        hidService?.startHidSession()
    }

    private fun makeBluetoothDiscoverable() {
        if (!hasRequiredPermissions()) {
            requestRequiredPermissions()
            return
        }
        try {
            val discoverableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
            }
            startActivity(discoverableIntent)
        } catch (_: SecurityException) {
        }
    }

    private fun hasRequiredPermissions(): Boolean {
        val required = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        return required.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestRequiredPermissions() {
        val permissions = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissions.isNotEmpty()) {
            permissionLauncher.launch(permissions.toTypedArray())
        } else {
            startAndBindHidService()
        }
    }

    private fun enableImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onDestroy() {
        statusCollectJob?.cancel()
        statusCollectJob = null
        mdnsDiscovery.close()
        udpClient.close()
        if (isBound) {
            try {
                unbindService(serviceConnection)
            } catch (_: IllegalArgumentException) {
            }
            isBound = false
        }
        if (isFinishing) {
            stopService(Intent(this, BluetoothHidService::class.java))
        }
        super.onDestroy()
    }
}
