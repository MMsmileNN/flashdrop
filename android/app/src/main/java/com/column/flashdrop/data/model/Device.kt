package com.column.flashdrop.data.model

enum class DevicePlatform { MAC, IPHONE, ANDROID, IPAD, WINDOWS, WEB }

enum class ConnectionType { WIFI_DIRECT, BLUETOOTH, HOTSPOT, QR }

data class Device(
    val id: String,
    val name: String,
    val platform: DevicePlatform,
    val isOnline: Boolean,
    val connectionType: ConnectionType? = null,
    val host: String? = null,
    val port: Int? = null,
    val wsUrl: String? = null,
    val signalLabel: String = connectionType?.name ?: "UNKNOWN",
    val capabilities: Set<String> = emptySet(),
    val lastSeenMillis: Long = System.currentTimeMillis(),
)
