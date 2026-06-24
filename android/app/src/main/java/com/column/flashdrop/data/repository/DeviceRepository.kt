package com.column.flashdrop.data.repository

import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class DeviceRepository constructor() {

    fun discoverDevices(): Flow<List<Device>> = flow {
        emit(emptyList())
        delay(800)
        emit(
            listOf(
                Device("d1", "小李", DevicePlatform.MAC, true, ConnectionType.WIFI_DIRECT),
            )
        )
        delay(400)
        emit(
            listOf(
                Device("d1", "小李", DevicePlatform.MAC, true, ConnectionType.WIFI_DIRECT, host = "192.168.1.12", port = 8080, wsUrl = "ws://192.168.1.12:8080/ws", signalLabel = "LAN"),
                Device("d2", "小王", DevicePlatform.IPHONE, true, ConnectionType.BLUETOOTH, signalLabel = "BT"),
            )
        )
        delay(600)
        emit(
            listOf(
                Device("d1", "小李", DevicePlatform.MAC, true, ConnectionType.WIFI_DIRECT, host = "192.168.1.12", port = 8080, wsUrl = "ws://192.168.1.12:8080/ws", signalLabel = "LAN"),
                Device("d2", "小王", DevicePlatform.IPHONE, true, ConnectionType.BLUETOOTH, signalLabel = "BT"),
                Device("d3", "老张", DevicePlatform.ANDROID, false, signalLabel = "OFF"),
                Device("d4", "Mine", DevicePlatform.IPAD, true, ConnectionType.QR, signalLabel = "WEB"),
            )
        )
    }

    fun getNearbyDevices(): List<Device> = listOf(
        Device("d1", "小李", DevicePlatform.MAC, true, ConnectionType.WIFI_DIRECT, host = "192.168.1.12", port = 8080, wsUrl = "ws://192.168.1.12:8080/ws", signalLabel = "LAN"),
        Device("d2", "小王", DevicePlatform.IPHONE, true, ConnectionType.BLUETOOTH, signalLabel = "BT"),
        Device("d3", "老张", DevicePlatform.ANDROID, false),
    )
}
