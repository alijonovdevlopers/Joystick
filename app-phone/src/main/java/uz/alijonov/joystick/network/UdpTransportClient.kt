package uz.alijonov.joystick.network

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
import java.util.concurrent.atomic.AtomicInteger

sealed class UdpConnectionState {
    data object Idle : UdpConnectionState()
    data class Connecting(val host: String, val port: Int) : UdpConnectionState()
    data class Connected(val host: String, val port: Int, val rttMs: Long) : UdpConnectionState()
    data class Error(val message: String) : UdpConnectionState()
}

class UdpTransportClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sequence = AtomicInteger(0)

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

                startReceiveLoop(datagramSocket, trimmedHost, port)
                startHeartbeatLoop(trimmedHost, port)
            } catch (e: Exception) {
                _state.value = UdpConnectionState.Error("IP manzilga ulanib bo'lmadi: ${e.localizedMessage ?: "xato"}")
                disconnectInternal()
            }
        }
    }

    fun sendGamepadState(gamepadState: GamepadState) {
        val activeSocket = socket ?: return
        val address = targetAddress ?: return
        val port = targetPort

        scope.launch {
            sendPacketInternal(
                activeSocket,
                address,
                port,
                JoystickProtocolConstants.PACKET_TYPE_INPUT,
                gamepadState
            )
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
        try {
            socket?.close()
        } catch (_: Exception) {
        } finally {
            socket = null
        }
    }

    fun close() {
        disconnect()
        scope.cancel()
    }
}
