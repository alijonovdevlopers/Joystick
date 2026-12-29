package uz.alijonov.joystick.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uz.alijonov.joystick.MainActivity
import uz.alijonov.joystick.shared.GamepadState
import uz.alijonov.joystick.shared.HidDescriptor
import uz.alijonov.joystick.shared.HidKeyboardMapper
import uz.alijonov.joystick.shared.JoystickProtocolConstants
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

sealed class BluetoothHidStatus {
    data object Idle : BluetoothHidStatus()
    data object BluetoothDisabled : BluetoothHidStatus()
    data object MissingPermission : BluetoothHidStatus()
    data object Registering : BluetoothHidStatus()
    data object WaitingForHost : BluetoothHidStatus()
    data class Connecting(val deviceName: String) : BluetoothHidStatus()
    data class Connected(val deviceName: String, val deviceAddress: String) : BluetoothHidStatus()
    data class Error(val reason: String) : BluetoothHidStatus()
}

class BluetoothHidService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): BluetoothHidService = this@BluetoothHidService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hidExecutor = Executors.newSingleThreadExecutor()
    private val reportLock = Any()
    private val reportBuffer = ByteArray(JoystickProtocolConstants.HID_REPORT_BYTE_COUNT)

    private val latestState = AtomicReference(GamepadState())
    private val lastSentState = AtomicReference<GamepadState?>(null)
    private val flushScheduled = AtomicBoolean(false)

    @Volatile
    private var lastAnalogSendMs: Long = 0L

    private val _status = MutableStateFlow<BluetoothHidStatus>(BluetoothHidStatus.Idle)
    val status: StateFlow<BluetoothHidStatus> = _status.asStateFlow()

    private var bluetoothAdapter: BluetoothAdapter? = null
    private var hidDevice: BluetoothHidDevice? = null

    @Volatile
    private var connectedHost: BluetoothDevice? = null

    @Volatile
    private var isAppRegistered = false
    private var reconnectJob: Job? = null
    private var isReceiverRegistered = false

    private val prefs by lazy {
        applicationContext.getSharedPreferences("joystick_bt_prefs", Context.MODE_PRIVATE)
    }

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                when (state) {
                    BluetoothAdapter.STATE_ON -> initializeHidProfile()
                    BluetoothAdapter.STATE_OFF -> {
                        connectedHost = null
                        isAppRegistered = false
                        lastSentState.set(null)
                        _status.value = BluetoothHidStatus.BluetoothDisabled
                        updateNotification("Bluetooth o'chirilgan")
                    }
                }
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = proxy as BluetoothHidDevice
                registerHidApp()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedHost = null
                isAppRegistered = false
                lastSentState.set(null)
                _status.value = BluetoothHidStatus.Idle
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isAppRegistered = registered
            if (registered) {
                if (pluggedDevice != null) {
                    attemptConnect(pluggedDevice)
                } else {
                    _status.value = BluetoothHidStatus.WaitingForHost
                    updateNotification("Bluetooth ulanish kutilmoqda")
                    tryReconnectLastDevice()
                }
            } else {
                connectedHost = null
                lastSentState.set(null)
                _status.value = BluetoothHidStatus.Idle
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            val deviceName = safeDeviceName(device)
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    reconnectJob?.cancel()
                    connectedHost = device
                    lastSentState.set(null)
                    saveLastDeviceAddress(device.address)
                    _status.value = BluetoothHidStatus.Connected(deviceName, device.address)
                    updateNotification("Ulandi: $deviceName")
                    scheduleFlush()
                }

                BluetoothProfile.STATE_CONNECTING -> {
                    _status.value = BluetoothHidStatus.Connecting(deviceName)
                    updateNotification("Ulanmoqda: $deviceName")
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    val wasConnected = connectedHost?.address == device.address
                    if (wasConnected) {
                        connectedHost = null
                        lastSentState.set(null)
                    }
                    _status.value = BluetoothHidStatus.WaitingForHost
                    updateNotification("Bluetooth ulanish kutilmoqda")
                    if (wasConnected && isAppRegistered) {
                        scheduleReconnect(device)
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val hid = hidDevice ?: return
            if (!hasBluetoothConnectPermission()) return
            try {
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT) {
                    val snapshot = when (id.toInt()) {
                        JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID ->
                            ByteArray(JoystickProtocolConstants.HID_KEYBOARD_BYTE_COUNT)
                        JoystickProtocolConstants.HID_CONSUMER_REPORT_ID ->
                            ByteArray(JoystickProtocolConstants.HID_CONSUMER_BYTE_COUNT)
                        else -> synchronized(reportLock) { reportBuffer.copyOf() }
                    }
                    hid.replyReport(device, type, id, snapshot)
                } else {
                    hid.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }

        @SuppressLint("MissingPermission")
        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray?) {
            val hid = hidDevice ?: return
            if (!hasBluetoothConnectPermission()) return
            try {
                hid.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        synchronized(reportLock) {
            GamepadState().toHidReport(reportBuffer)
        }
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bluetoothAdapter = btManager?.adapter

        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bluetoothStateReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(bluetoothStateReceiver, filter)
        }
        isReceiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            disconnectCurrentHost()
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCompat("Joystick HID tayyorlanmoqda")
        initializeHidProfile()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    fun startHidSession() {
        initializeHidProfile()
    }

    fun sendGamepadState(state: GamepadState) {
        latestState.set(state)
        if (hidDevice == null || connectedHost == null) return
        if (!hasBluetoothConnectPermission()) return
        scheduleFlush()
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardKey(keyCode: Byte, modifier: Byte = 0) {
        val device = hidDevice ?: return
        val host = connectedHost ?: return
        if (!hasBluetoothConnectPermission() || hidExecutor.isShutdown) return
        hidExecutor.execute {
            try {
                val press = HidKeyboardMapper.buildKeyboardReport(modifier, keyCode)
                val release = HidKeyboardMapper.buildKeyboardReport(0, 0)
                device.sendReport(host, JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID, press)
                Thread.sleep(18L)
                device.sendReport(host, JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID, release)
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardText(text: String, pressEnterAfter: Boolean = false) {
        val device = hidDevice ?: return
        val host = connectedHost ?: return
        if (!hasBluetoothConnectPermission() || hidExecutor.isShutdown) return
        val release = HidKeyboardMapper.buildKeyboardReport(0, 0)
        hidExecutor.execute {
            try {
                for (ch in text) {
                    val stroke = HidKeyboardMapper.mapChar(ch) ?: continue
                    val press = HidKeyboardMapper.buildKeyboardReport(stroke.modifier, stroke.keyCode)
                    device.sendReport(host, JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID, press)
                    Thread.sleep(16L)
                    device.sendReport(host, JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID, release)
                    Thread.sleep(18L)
                }
                if (pressEnterAfter) {
                    val enterPress = HidKeyboardMapper.buildKeyboardReport(0, HidKeyboardMapper.KEY_ENTER)
                    device.sendReport(host, JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID, enterPress)
                    Thread.sleep(20L)
                    device.sendReport(host, JoystickProtocolConstants.HID_KEYBOARD_REPORT_ID, release)
                }
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendConsumerKey(usageId: Int) {
        val device = hidDevice ?: return
        val host = connectedHost ?: return
        if (!hasBluetoothConnectPermission() || hidExecutor.isShutdown) return
        hidExecutor.execute {
            try {
                val press = HidKeyboardMapper.buildConsumerReport(usageId)
                val release = HidKeyboardMapper.buildConsumerReport(0)
                device.sendReport(host, JoystickProtocolConstants.HID_CONSUMER_REPORT_ID, press)
                Thread.sleep(25L)
                device.sendReport(host, JoystickProtocolConstants.HID_CONSUMER_REPORT_ID, release)
            } catch (_: Exception) {
            }
        }
    }

    private fun scheduleFlush() {
        if (hidExecutor.isShutdown) return
        if (!flushScheduled.compareAndSet(false, true)) return
        try {
            hidExecutor.execute {
                try {
                    drainLatestReports()
                } finally {
                    flushScheduled.set(false)
                    if (connectedHost != null &&
                        latestState.get() != lastSentState.get() &&
                        !hidExecutor.isShutdown
                    ) {
                        scheduleFlush()
                    }
                }
            }
        } catch (_: Exception) {
            flushScheduled.set(false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun drainLatestReports() {
        while (!hidExecutor.isShutdown) {
            val device = hidDevice ?: return
            val host = connectedHost ?: return
            if (!hasBluetoothConnectPermission()) return

            var target = latestState.get()
            val prev = lastSentState.get()
            if (target == prev) return

            val isDigitalPriority = prev == null ||
                target.buttonsMask != prev.buttonsMask ||
                target.dpadMask != prev.dpadMask ||
                target.l2Analog != prev.l2Analog ||
                target.r2Analog != prev.r2Analog

            if (!isDigitalPriority) {
                val elapsed = SystemClock.elapsedRealtime() - lastAnalogSendMs
                if (elapsed < ANALOG_MIN_INTERVAL_MS) {
                    try {
                        Thread.sleep(ANALOG_MIN_INTERVAL_MS - elapsed)
                    } catch (_: InterruptedException) {
                        return
                    }
                    target = latestState.get()
                    if (target == prev) return
                }
            }

            try {
                val payload = synchronized(reportLock) {
                    target.toHidReport(reportBuffer)
                    reportBuffer.copyOf()
                }
                device.sendReport(host, JoystickProtocolConstants.HID_REPORT_ID, payload)
                lastSentState.set(target)
                lastAnalogSendMs = SystemClock.elapsedRealtime()
            } catch (_: SecurityException) {
                return
            } catch (_: Exception) {
                return
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectCurrentHost() {
        val device = hidDevice ?: return
        val host = connectedHost ?: return
        if (!hasBluetoothConnectPermission()) return
        reconnectJob?.cancel()
        try {
            device.disconnect(host)
        } catch (_: SecurityException) {
        }
    }

    @SuppressLint("MissingPermission")
    fun getBondedDevices(): List<BluetoothDevice> {
        val adapter = bluetoothAdapter ?: return emptyList()
        if (!hasBluetoothConnectPermission()) return emptyList()
        return try {
            adapter.bondedDevices?.toList().orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        attemptConnect(device)
    }

    private fun initializeHidProfile() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _status.value = BluetoothHidStatus.Error("Qurilmada Bluetooth mavjud emas")
            return
        }
        if (!hasBluetoothConnectPermission()) {
            _status.value = BluetoothHidStatus.MissingPermission
            updateNotification("Bluetooth ruxsati berilmagan")
            return
        }
        if (!adapter.isEnabled) {
            _status.value = BluetoothHidStatus.BluetoothDisabled
            updateNotification("Bluetooth o'chirilgan")
            return
        }

        if (hidDevice != null) {
            if (!isAppRegistered) {
                registerHidApp()
            }
            return
        }

        _status.value = BluetoothHidStatus.Registering
        try {
            adapter.getProfileProxy(applicationContext, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (_: SecurityException) {
            _status.value = BluetoothHidStatus.MissingPermission
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerHidApp() {
        val device = hidDevice ?: return
        if (!hasBluetoothConnectPermission()) {
            _status.value = BluetoothHidStatus.MissingPermission
            return
        }

        val sdpSettings = BluetoothHidDeviceAppSdpSettings(
            "Joystick Hub",
            "PlayStation Gamepad, Remote & Keyboard",
            "Alijonov",
            BluetoothHidDevice.SUBCLASS2_GAMEPAD,
            HidDescriptor.GAMEPAD_REPORT_DESCRIPTOR
        )
        val qos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800,
            9,
            0,
            8000,
            BluetoothHidDeviceAppQosSettings.MAX
        )

        try {
            val ok = device.registerApp(sdpSettings, null, qos, hidExecutor, hidCallback)
            if (!ok) {
                _status.value = BluetoothHidStatus.Error("HID profilini ro'yxatdan o'tkazib bo'lmadi")
            }
        } catch (_: SecurityException) {
            _status.value = BluetoothHidStatus.MissingPermission
        }
    }

    @SuppressLint("MissingPermission")
    private fun attemptConnect(device: BluetoothDevice) {
        val hid = hidDevice ?: return
        if (!hasBluetoothConnectPermission()) return
        try {
            _status.value = BluetoothHidStatus.Connecting(safeDeviceName(device))
            hid.connect(device)
        } catch (_: SecurityException) {
            _status.value = BluetoothHidStatus.MissingPermission
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryReconnectLastDevice() {
        val lastAddr = prefs.getString("last_bt_address", null) ?: return
        val adapter = bluetoothAdapter ?: return
        if (!hasBluetoothConnectPermission()) return
        try {
            val device = adapter.getRemoteDevice(lastAddr)
            if (device != null && device.bondState == BluetoothDevice.BOND_BONDED) {
                attemptConnect(device)
            }
        } catch (_: Exception) {
        }
    }

    private fun scheduleReconnect(device: BluetoothDevice) {
        reconnectJob?.cancel()
        reconnectJob = serviceScope.launch {
            delay(2000L)
            if (isAppRegistered && connectedHost == null && hasBluetoothConnectPermission()) {
                attemptConnect(device)
            }
        }
    }

    private fun saveLastDeviceAddress(address: String) {
        prefs.edit().putString("last_bt_address", address).apply()
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice): String {
        if (!hasBluetoothConnectPermission()) return device.address ?: "Qurilma"
        return try {
            device.name ?: device.address ?: "Qurilma"
        } catch (_: SecurityException) {
            "Qurilma"
        }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun startForegroundCompat(text: String) {
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Joystick Bluetooth HID",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Bluetooth gamepad, pult va klaviatura ulanishini faol ushlab turish"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(this, BluetoothHidService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Joystick")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "To'xtatish", stopPendingIntent)
            .build()
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        reconnectJob?.cancel()
        if (isReceiverRegistered) {
            try {
                unregisterReceiver(bluetoothStateReceiver)
            } catch (_: IllegalArgumentException) {
            }
            isReceiverRegistered = false
        }
        try {
            if (isAppRegistered && hasBluetoothConnectPermission()) {
                hidDevice?.unregisterApp()
            }
        } catch (_: Exception) {
        }
        hidDevice?.let { proxy ->
            try {
                bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
            } catch (_: Exception) {
            }
        }
        hidDevice = null
        connectedHost = null
        isAppRegistered = false
        serviceScope.cancel()
        hidExecutor.shutdownNow()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "joystick_hid_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ANALOG_MIN_INTERVAL_MS = 8L
        const val ACTION_STOP_SERVICE = "uz.alijonov.joystick.ACTION_STOP_HID_SERVICE"
    }
}
