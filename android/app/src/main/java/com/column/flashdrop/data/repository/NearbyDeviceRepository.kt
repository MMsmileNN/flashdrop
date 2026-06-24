package com.column.flashdrop.data.repository

import android.content.Context
import com.column.flashdrop.data.discovery.BluetoothDiscoveryService
import com.column.flashdrop.data.discovery.LanDiscoveryService
import com.column.flashdrop.data.model.Device
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class NearbyDeviceRepository(context: Context) {
    private val lanDiscoveryService = LanDiscoveryService(context.applicationContext)
    private val bluetoothDiscoveryService = BluetoothDiscoveryService(context.applicationContext)

    fun discoverDevices(): Flow<List<Device>> {
        return combine(
            lanDiscoveryService.discoverDevices(),
            bluetoothDiscoveryService.discoverDevices(),
        ) { lanDevices, bluetoothDevices ->
            (lanDevices + bluetoothDevices).distinctBy { "${it.connectionType}:${it.id}" }
        }
    }
}
