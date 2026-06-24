package com.column.flashdrop.feature.send.qrconnect

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.column.flashdrop.data.webrtc.RtcEvent
import com.column.flashdrop.data.webrtc.WebRtcManager
import com.column.flashdrop.data.webrtc.WebRtcTransferSession
import com.column.flashdrop.data.websocket.FlashDropWebSocket
import com.column.flashdrop.data.websocket.FlashDropUri
import com.column.flashdrop.data.websocket.SignalingMsg
import com.column.flashdrop.data.websocket.WsEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ConnectPhase {
    SCANNING,
    CONNECTING_WS,
    HELLO_SENT,
    EXCHANGING_SDP,
    P2P_CONNECTED,
    ERROR,
}

data class QrConnectUiState(
    val phase: ConnectPhase = ConnectPhase.SCANNING,
    val parsedUri: FlashDropUri? = null,
    val peerName: String = "",
    val peerRole: String = "",
    val dataChannelLabel: String = "",
    val messagesReceived: Int = 0,
    val errorMessage: String? = null,
)

class QrConnectViewModel(application: Application) : AndroidViewModel(application) {

    private val tag = "QrConnect"
    private val deviceId = SignalingMsg.generateDeviceId()
    private val ws = FlashDropWebSocket()
    private var rtc: WebRtcManager? = null

    private val _uiState = MutableStateFlow(QrConnectUiState())
    val uiState: StateFlow<QrConnectUiState> = _uiState

    fun onQrScanned(rawValue: String) {
        if (_uiState.value.phase != ConnectPhase.SCANNING) return

        val parsed = FlashDropUri.parse(rawValue)
        if (parsed == null) {
            Log.d(tag, "Not a flashdrop:// URI, ignored: ${rawValue.take(60)}")
            return
        }

        Log.d(tag, "Parsed: host=${parsed.host} port=${parsed.port} ws=${parsed.wsUrl}")
        _uiState.update { it.copy(phase = ConnectPhase.CONNECTING_WS, parsedUri = parsed) }

        initWebRtc()
        connectWebSocket(parsed.wsUrl)
    }

    private fun initWebRtc() {
        rtc = WebRtcManager(getApplication()).apply {
            onEvent = { event -> handleRtcEvent(event) }
            createPeerConnection()
        }
        WebRtcTransferSession.manager = rtc
    }

    private fun connectWebSocket(url: String) {
        viewModelScope.launch {
            ws.connect(url).collect { event ->
                when (event) {
                    is WsEvent.Connecting -> {}
                    is WsEvent.Connected -> sendHello()
                    is WsEvent.Message -> handleSignaling(event.msg)
                    is WsEvent.Error -> setError(event.reason)
                    is WsEvent.Disconnected -> {
                        if (_uiState.value.phase != ConnectPhase.P2P_CONNECTED) {
                            setError("WebSocket disconnected")
                        }
                    }
                }
            }
        }
    }

    private fun sendHello() {
        Log.d(tag, "Sending hello")
        ws.send(
            SignalingMsg.Hello(
                deviceId = deviceId,
                name = android.os.Build.MODEL,
                role = "android",
            )
        )
        _uiState.update { it.copy(phase = ConnectPhase.HELLO_SENT) }
    }

    private fun handleSignaling(msg: SignalingMsg) {
        when (msg) {
            is SignalingMsg.Hello -> {
                Log.d(tag, "Peer hello: ${msg.name} (${msg.role})")
                _uiState.update {
                    it.copy(peerName = msg.name, peerRole = msg.role, phase = ConnectPhase.EXCHANGING_SDP)
                }
            }
            is SignalingMsg.Offer -> {
                Log.d(tag, "Received offer")
                _uiState.update { it.copy(phase = ConnectPhase.EXCHANGING_SDP) }
                rtc?.handleOffer(msg.sdp) { answer ->
                    ws.send(SignalingMsg.Answer(answer))
                }
            }
            is SignalingMsg.Answer -> {
                Log.d(tag, "Received answer")
            }
            is SignalingMsg.IceCandidate -> {
                Log.d(tag, "Received ICE candidate")
                rtc?.addIceCandidate(msg.candidate, msg.sdpMid, msg.sdpMLineIndex)
            }
            else -> {
                _uiState.update { it.copy(messagesReceived = it.messagesReceived + 1) }
            }
        }
    }

    private fun handleRtcEvent(event: RtcEvent) {
        when (event) {
            is RtcEvent.IceCandidateGenerated -> {
                ws.send(
                    SignalingMsg.IceCandidate(
                        candidate = event.candidate,
                        sdpMid = event.sdpMid,
                        sdpMLineIndex = event.sdpMLineIndex,
                    )
                )
            }
            is RtcEvent.DataChannelOpen -> {
                Log.d(tag, "DataChannel open: ${event.label}")
                _uiState.update {
                    it.copy(phase = ConnectPhase.P2P_CONNECTED, dataChannelLabel = event.label)
                }
            }
            is RtcEvent.DataChannelMessage -> {
                _uiState.update { it.copy(messagesReceived = it.messagesReceived + 1) }
            }
            RtcEvent.DataChannelClosed -> Log.d(tag, "DataChannel closed")
            is RtcEvent.ConnectionStateChanged -> Log.d(tag, "RTC state: ${event.state}")
            is RtcEvent.Error -> setError(event.reason)
        }
    }

    private fun setError(reason: String) {
        Log.e(tag, "Error: $reason")
        _uiState.update { it.copy(phase = ConnectPhase.ERROR, errorMessage = reason) }
    }

    fun disconnectForHandoff() {
        Log.d(tag, "Keeping WebRTC channel for handoff to TransferScreen")
        ws.disconnect()
    }

    fun resetScanner() {
        ws.disconnect()
        WebRtcTransferSession.clear()
        rtc = null
        _uiState.value = QrConnectUiState()
    }

    override fun onCleared() {
        ws.disconnect()
    }
}
