package com.column.flashdrop.data.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class LanDiscoveryService(private val context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var registrationListener: NsdManager.RegistrationListener? = null

    fun startAdvertising(port: Int = DEFAULT_PORT) {
        if (registrationListener != null) return

        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "FlashDrop-${Build.MODEL}"
            serviceType = SERVICE_TYPE
            setPort(port)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                setAttribute("deviceId", Build.ID.take(12))
                setAttribute("platform", "ANDROID")
                setAttribute("ws", "ws://0.0.0.0:$port/ws")
                setAttribute("capabilities", "lan,websocket,file-transfer,resume,zip")
            }
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                Log.d(TAG, "NSD registered: ${info.serviceName}")
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "NSD registration failed: $errorCode")
                registrationListener = null
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) {
                Log.d(TAG, "NSD unregistered: ${info.serviceName}")
                registrationListener = null
            }

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "NSD unregister failed: $errorCode")
            }
        }

        registrationListener = listener
        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    fun stopAdvertising() {
        registrationListener?.let { listener ->
            runCatching { nsdManager.unregisterService(listener) }
        }
        registrationListener = null
    }

    fun discoverDevices(): Flow<List<Device>> = callbackFlow {
        val devices = linkedMapOf<String, Device>()
        trySend(emptyList())

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType != SERVICE_TYPE) return
                if (!serviceInfo.serviceName.startsWith("FlashDrop")) return
                runCatching {
                    nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                            Log.e(TAG, "Resolve failed: $errorCode")
                        }

                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val host = info.host?.hostAddress ?: return
                            val id = "$host:${info.port}"
                            val platform = info.attributeString("platform")
                                ?.let { runCatching { DevicePlatform.valueOf(it.uppercase()) }.getOrNull() }
                                ?: DevicePlatform.ANDROID
                            val wsUrl = info.attributeString("ws")
                                ?.replace("0.0.0.0", host)
                                ?: "ws://$host:${info.port}/ws"
                            val capabilities = info.attributeString("capabilities")
                                ?.split(',')
                                ?.map { it.trim() }
                                ?.filter { it.isNotEmpty() }
                                ?.toSet()
                                ?: setOf("lan", "websocket")
                            devices[id] = Device(
                                id = id,
                                name = info.serviceName.removePrefix("FlashDrop-"),
                                platform = platform,
                                isOnline = true,
                                connectionType = ConnectionType.WIFI_DIRECT,
                                host = host,
                                port = info.port,
                                wsUrl = wsUrl,
                                signalLabel = if (platform == DevicePlatform.WEB) "WEB" else "LAN",
                                capabilities = capabilities,
                            )
                            trySend(devices.values.toList())
                        }
                    })
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val removed = devices.entries.firstOrNull { it.value.name == serviceInfo.serviceName.removePrefix("FlashDrop-") }
                if (removed != null) {
                    devices.remove(removed.key)
                    trySend(devices.values.toList())
                }
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "Discovery start failed: $errorCode")
                close()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "Discovery stop failed: $errorCode")
            }
        }

        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        awaitClose {
            runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
        }
    }

    companion object {
        private const val TAG = "LanDiscovery"
        private const val SERVICE_TYPE = "_flashdrop._tcp."
        private const val DEFAULT_PORT = 8080
    }
}

private fun NsdServiceInfo.attributeString(key: String): String? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        attributes[key]?.toString(Charsets.UTF_8)
    } else {
        null
    }
}
