package uz.alijonov.joystick.network

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.alijonov.joystick.shared.GamepadState
import uz.alijonov.joystick.shared.JoystickProtocolConstants
import uz.alijonov.joystick.shared.UdpPacketCodec
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

sealed class UdpConnectionState {
    data object Idle : UdpConnectionState()
    data class Connecting(val host: String, val port: Int) : UdpConnectionState()
    data class Connected(val host: String, val port: Int, val rttMs: Long) : UdpConnectionState()
    data class Error(val message: String) : UdpConnectionState()
}

class UdpTransportClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sendExecutor = Executors.newSingleThreadExecutor()
    private val sequence = AtomicInteger(0)

    private val latestState = AtomicReference(GamepadState())
    private val lastSentState = AtomicReference<GamepadState?>(null)
    private val flushScheduled = AtomicBoolean(false)

    @Volatile
    private var lastAnalogSendMs: Long = 0L

    private val _state = MutableStateFlow<UdpConnectionState>(UdpConnectionState.Idle)
    val state: StateFlow<UdpConnectionState> = _state.asStateFlow()

    @Volatile
    private var socket: DatagramSocket? = null

    @Volatile
    private var targetAddress: InetAddress? = null

    @Volatile
    private var targetPort: Int = JoystickProtocolConstants.UDP_PORT

    @Volatile
    private var lastPingSentAtMs: Long = 0L

    @Volatile
    private var lastPongReceivedAtMs: Long = 0L

    private var heartbeatJob: Job? = null
    private var receiveJob: Job? = null
    private val sendLock = Any()
    private val sendBuffer = ByteArray(JoystickProtocolConstants.UDP_PACKET_SIZE)

    fun connect(host: String, port: Int = JoystickProtocolConstants.UDP_PORT) {
        val trimmedHost = host.trim()
        if (trimmedHost.isEmpty()) return

        disconnect()
        _state.value = UdpConnectionState.Connecting(trimmedHost, port)

        scope.launch {
            try {
                val resolved = InetAddress.getByName(trimmedHost)
                val datagramSocket = DatagramSocket().apply {
                    soTimeout = 1500
                    reuseAddress = true
                }
                socket = datagramSocket
                targetAddress = resolved
                targetPort = port
                lastPongReceivedAtMs = 0L
                lastSentState.set(null)

                startReceiveLoop(datagramSocket, trimmedHost, port)
                startHeartbeatLoop(trimmedHost, port)
            } catch (e: Exception) {
                _state.value = UdpConnectionState.Error("IP manzilga ulanib bo'lmadi: ${e.localizedMessage ?: "xato"}")
                disconnectInternal()
            }
        }
    }

    fun sendGamepadState(gamepadState: GamepadState) {
        latestState.set(gamepadState)
        if (socket == null || targetAddress == null) return
        scheduleFlush()
    }

    private fun scheduleFlush() {
        if (sendExecutor.isShutdown) return
        if (!flushScheduled.compareAndSet(false, true)) return
        try {
            sendExecutor.execute {
                try {
                    drainLatestPackets()
                } finally {
                    flushScheduled.set(false)
                    if (socket != null &&
                        targetAddress != null &&
                        latestState.get() != lastSentState.get() &&
                        !sendExecutor.isShutdown
                    ) {
                        scheduleFlush()
                    }
                }
            }
        } catch (_: Exception) {
            flushScheduled.set(false)
        }
    }

    private fun drainLatestPackets() {
        while (!sendExecutor.isShutdown) {
            val activeSocket = socket ?: return
            val address = targetAddress ?: return
            val port = targetPort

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

            sendPacketInternal(
                activeSocket,
                address,
                port,
                JoystickProtocolConstants.PACKET_TYPE_INPUT,
                target
            )
            lastSentState.set(target)
            lastAnalogSendMs = SystemClock.elapsedRealtime()
        }
    }

    private fun sendPacketInternal(
        activeSocket: DatagramSocket,
        address: InetAddress,
        port: Int,
        type: Byte,
        gamepadState: GamepadState = GamepadState()
    ) {
        try {
            synchronized(sendLock) {
                val seq = sequence.incrementAndGet()
                UdpPacketCodec.encode(
                    type = type,
                    sequence = seq,
                    state = gamepadState,
                    out = sendBuffer
                )
                val packet = DatagramPacket(sendBuffer, JoystickProtocolConstants.UDP_PACKET_SIZE, address, port)
                activeSocket.send(packet)
            }
        } catch (_: Exception) {
            // Transient socket send error is handled by heartbeat timeout
        }
    }

    private fun startReceiveLoop(datagramSocket: DatagramSocket, host: String, port: Int) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            val rxBuf = ByteArray(64)
            val rxPacket = DatagramPacket(rxBuf, rxBuf.size)
            while (isActive && !datagramSocket.isClosed) {
                try {
                    datagramSocket.receive(rxPacket)
                    val decoded = UdpPacketCodec.decode(rxBuf, rxPacket.length)
                    if (decoded?.type == JoystickProtocolConstants.PACKET_TYPE_PONG) {
                        val now = System.currentTimeMillis()
                        lastPongReceivedAtMs = now
                        val rtt = (now - lastPingSentAtMs).coerceAtLeast(1L)
                        _state.value = UdpConnectionState.Connected(host, port, rtt)
                    }
                } catch (_: java.net.SocketTimeoutException) {
                    // Expected timeout to check isActive
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun startHeartbeatLoop(host: String, port: Int) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                val activeSocket = socket
                val address = targetAddress
                if (activeSocket != null && address != null && !activeSocket.isClosed) {
                    lastPingSentAtMs = System.currentTimeMillis()
                    sendPacketInternal(
                        activeSocket,
                        address,
                        port,
                        JoystickProtocolConstants.PACKET_TYPE_PING
                    )
                    if (lastPongReceivedAtMs > 0 &&
                        System.currentTimeMillis() - lastPongReceivedAtMs > 4500L
                    ) {
                        _state.value = UdpConnectionState.Connecting(host, port)
                    }
                }
                delay(1000L)
            }
        }
    }

    fun disconnect() {
        disconnectInternal()
        _state.value = UdpConnectionState.Idle
    }

    private fun disconnectInternal() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        receiveJob?.cancel()
        receiveJob = null
        targetAddress = null
        lastSentState.set(null)
        try {
            socket?.close()
        } catch (_: Exception) {
        } finally {
            socket = null
        }
    }

    fun close() {
        disconnect()
        sendExecutor.shutdownNow()
        scope.cancel()
    }

    companion object {
        private const val ANALOG_MIN_INTERVAL_MS = 8L
    }
}
