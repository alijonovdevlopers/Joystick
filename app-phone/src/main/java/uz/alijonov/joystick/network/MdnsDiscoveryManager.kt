package uz.alijonov.joystick.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.alijonov.joystick.shared.JoystickProtocolConstants
import java.net.Inet4Address
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class DiscoveredTv(
    val serviceName: String,
    val hostAddress: String,
    val port: Int
)

class MdnsDiscoveryManager(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val resolveExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun startDiscovery() {
        val manager = nsdManager ?: return
        if (discoveryListener != null || resolveExecutor.isShutdown) return

        acquireMulticastLock()
        _discoveredTvs.value = emptyList()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isScanning.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("_joystick")) {
                    resolveService(service)
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _discoveredTvs.value = _discoveredTvs.value.filterNot {
                    it.serviceName == service.serviceName
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isScanning.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
                stopDiscovery()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }
        }

        discoveryListener = listener
        try {
            manager.discoverServices(
                JoystickProtocolConstants.MDNS_SERVICE_TYPE,
                NsdManager.PROTOCOL_DNS_SD,
                listener
            )
        } catch (_: IllegalArgumentException) {
            discoveryListener = null
            _isScanning.value = false
            releaseMulticastLock()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(service: NsdServiceInfo) {
        val manager = nsdManager ?: return
        if (resolveExecutor.isShutdown) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.registerServiceInfoCallback(
                service,
                resolveExecutor,
                object : NsdManager.ServiceInfoCallback {
                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit
                    override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                        val ip = serviceInfo.hostAddresses
                            .firstOrNull { it is Inet4Address }
                            ?.hostAddress
                            ?: serviceInfo.hostAddresses.firstOrNull()?.hostAddress
                            ?: return
                        addOrUpdateTv(serviceInfo.serviceName, ip, serviceInfo.port)
                        try {
                            manager.unregisterServiceInfoCallback(this)
                        } catch (_: IllegalArgumentException) {
                        }
                    }

                    override fun onServiceLost() = Unit
                    override fun onServiceInfoCallbackUnregistered() = Unit
                }
            )
        } else {
            manager.resolveService(service, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    val host = serviceInfo.host?.hostAddress ?: return
                    addOrUpdateTv(serviceInfo.serviceName, host, serviceInfo.port)
                }
            })
        }
    }

    private fun addOrUpdateTv(name: String, host: String, port: Int) {
        val updated = _discoveredTvs.value.filterNot { it.hostAddress == host } +
            DiscoveredTv(serviceName = name, hostAddress = host, port = port)
        _discoveredTvs.value = updated
    }

    fun stopDiscovery() {
        val listener = discoveryListener
        discoveryListener = null
        if (listener != null) {
            try {
                nsdManager?.stopServiceDiscovery(listener)
            } catch (_: IllegalArgumentException) {
            }
        }
        _isScanning.value = false
        releaseMulticastLock()
    }

    fun close() {
        stopDiscovery()
        resolveExecutor.shutdownNow()
    }

    private fun acquireMulticastLock() {
        if (multicastLock == null) {
            multicastLock = wifiManager?.createMulticastLock("JoystickMdnsLock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        try {
            multicastLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: RuntimeException) {
        } finally {
            multicastLock = null
        }
    }
}
