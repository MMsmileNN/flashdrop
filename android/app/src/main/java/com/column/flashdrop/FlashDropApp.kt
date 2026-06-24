package com.column.flashdrop

import android.app.Application
import com.column.flashdrop.data.discovery.LanDiscoveryService
import com.column.flashdrop.data.transfer.LocalTransferServer


class FlashDropApp : Application() {
    private lateinit var lanDiscoveryService: LanDiscoveryService
    private lateinit var localTransferServer: LocalTransferServer

    override fun onCreate() {
        super.onCreate()
        localTransferServer = LocalTransferServer(this)
        val port = localTransferServer.start()
        lanDiscoveryService = LanDiscoveryService(this)
        lanDiscoveryService.startAdvertising(port)
    }

    override fun onTerminate() {
        lanDiscoveryService.stopAdvertising()
        localTransferServer.stop()
        super.onTerminate()
    }
}
