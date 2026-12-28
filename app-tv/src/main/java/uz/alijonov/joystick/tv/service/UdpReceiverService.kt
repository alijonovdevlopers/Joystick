package uz.alijonov.joystick.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.alijonov.joystick.shared.JoystickProtocolConstants
import uz.alijonov.joystick.shared.UdpPacketCodec
import uz.alijonov.joystick.tv.TvMainActivity
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.SocketTimeoutException

class UdpReceiverService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiveJob: Job? = null

    @Volatile
    private var socket: DatagramSocket? = null

    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var lastSequence = Int.MIN_VALUE
    private var lastClientIp: String? = null
    private var lastInputTimeMs = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        nsdManager = applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat("Wi-Fi UDP tinglanmoqda (:${JoystickProtocolConstants.UDP_PORT})")
        startUdpServer()
        registerMdnsService()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startUdpServer() {
        if (receiveJob?.isActive == true) return
        receiveJob = serviceScope.launch {
            val buffer = ByteArray(128)
            val pongBuffer = ByteArray(JoystickProtocolConstants.UDP_PACKET_SIZE)
            try {
                val datagramSocket = DatagramSocket(JoystickProtocolConstants.UDP_PORT).apply {
                    reuseAddress = true
                    soTimeout = 2000
                }
                socket = datagramSocket
                TvInputBridgeState.updateReceiverStatus { it.copy(isListening = true) }

                val packet = DatagramPacket(buffer, buffer.size)
                while (isActive && !datagramSocket.isClosed) {
                    try {
                        datagramSocket.receive(packet)
                        val decoded = UdpPacketCodec.decode(buffer, packet.length) ?: continue
                        val clientIp = packet.address?.hostAddress
                        val now = System.currentTimeMillis()

                        if (clientIp != null && clientIp != lastClientIp) {
                            lastClientIp = clientIp
                            lastSequence = Int.MIN_VALUE
                        }

                        when (decoded.type) {
                            JoystickProtocolConstants.PACKET_TYPE_PING -> {
                                if (decoded.sequence <= lastSequence) {
                                    lastSequence = Int.MIN_VALUE
                                }
                                UdpPacketCodec.encode(
                                    type = JoystickProtocolConstants.PACKET_TYPE_PONG,
                                    sequence = decoded.sequence,
                                    out = pongBuffer
                                )
                                val pongPacket = DatagramPacket(
                                    pongBuffer,
                                    JoystickProtocolConstants.UDP_PACKET_SIZE,
                                    packet.address,
                                    packet.port
                                )
                                datagramSocket.send(pongPacket)
                                TvInputBridgeState.updateReceiverStatus {
                                    it.copy(
                                        connectedClientIp = clientIp,
                                        lastPacketTimeMs = now
                                    )
                                }
                            }

                            JoystickProtocolConstants.PACKET_TYPE_INPUT -> {
                                val isFreshSession = now - lastInputTimeMs > 2000L
                                if (isFreshSession || decoded.sequence > lastSequence || lastSequence - decoded.sequence > 1000) {
                                    lastSequence = decoded.sequence
                                    lastInputTimeMs = now
                                    TvInputBridgeState.updateGamepadState(decoded.state)
                                    JoystickAccessibilityService.dispatchGamepadState(decoded.state)
                                    TvInputBridgeState.updateReceiverStatus {
                                        it.copy(
                                            connectedClientIp = clientIp,
                                            lastPacketTimeMs = now,
                                            packetsReceived = it.packetsReceived + 1
                                        )
                                    }
                                }
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        val status = TvInputBridgeState.receiverStatus.value
                        if (status.connectedClientIp != null &&
                            System.currentTimeMillis() - status.lastPacketTimeMs > 5000L
                        ) {
                            lastSequence = Int.MIN_VALUE
                            lastClientIp = null
                            JoystickAccessibilityService.resetState()
                            TvInputBridgeState.updateReceiverStatus {
                                it.copy(connectedClientIp = null)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                TvInputBridgeState.updateReceiverStatus { it.copy(isListening = false) }
            }
        }
    }

    private fun registerMdnsService() {
        val manager = nsdManager ?: return
        if (registrationListener != null) return

        val serviceInfo = NsdServiceInfo().apply {
            serviceName = JoystickProtocolConstants.MDNS_SERVICE_NAME
            serviceType = JoystickProtocolConstants.MDNS_SERVICE_TYPE
            port = JoystickProtocolConstants.UDP_PORT
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                TvInputBridgeState.updateReceiverStatus { it.copy(isMdnsRegistered = true) }
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                TvInputBridgeState.updateReceiverStatus { it.copy(isMdnsRegistered = false) }
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) {
                TvInputBridgeState.updateReceiverStatus { it.copy(isMdnsRegistered = false) }
            }

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
        }

        registrationListener = listener
        try {
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: IllegalArgumentException) {
            registrationListener = null
        }
    }

    private fun unregisterMdnsService() {
        val listener = registrationListener
        registrationListener = null
        if (listener != null) {
            try {
                nsdManager?.unregisterService(listener)
            } catch (_: IllegalArgumentException) {
            }
        }
        TvInputBridgeState.updateReceiverStatus { it.copy(isMdnsRegistered = false) }
    }

    private fun startForegroundCompat(text: String) {
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Joystick TV UDP Xizmati",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, TvMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Joystick TV")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        unregisterMdnsService()
        receiveJob?.cancel()
        receiveJob = null
        try {
            socket?.close()
        } catch (_: Exception) {
        } finally {
            socket = null
        }
        JoystickAccessibilityService.resetState()
        TvInputBridgeState.updateReceiverStatus {
            TvReceiverStatus(isListening = false, isMdnsRegistered = false)
        }
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "joystick_tv_udp_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
