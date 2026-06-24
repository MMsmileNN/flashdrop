package com.column.flashdrop.data.webrtc

object WebRtcTransferSession {
    var manager: WebRtcManager? = null

    val isReady: Boolean
        get() = manager?.isDataChannelOpen == true

    fun clear() {
        manager?.dispose()
        manager = null
    }
}
