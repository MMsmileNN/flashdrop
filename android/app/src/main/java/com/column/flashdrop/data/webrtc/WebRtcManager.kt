package com.column.flashdrop.data.webrtc

import android.content.Context
import android.util.Log
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.EglBase
import java.nio.ByteBuffer

sealed interface RtcEvent {
    data class IceCandidateGenerated(
        val candidate: String,
        val sdpMid: String,
        val sdpMLineIndex: Int,
    ) : RtcEvent

    data class DataChannelOpen(val label: String) : RtcEvent
    data class DataChannelMessage(val data: ByteArray) : RtcEvent
    data object DataChannelClosed : RtcEvent
    data class ConnectionStateChanged(val state: String) : RtcEvent
    data class Error(val reason: String) : RtcEvent
}

class WebRtcManager(context: Context) {

    private val tag = "WebRTC"
    private val appContext = context.applicationContext
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var dataChannel: DataChannel? = null
    var onEvent: ((RtcEvent) -> Unit)? = null

    val isDataChannelOpen: Boolean
        get() = dataChannel?.state() == DataChannel.State.OPEN

    fun createPeerConnection() {
        if (peerConnection != null) return

        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext)
                .createInitializationOptions()
        )

        val eglBase = EglBase.create()
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .createPeerConnectionFactory()

        peerConnection = factory?.createPeerConnection(emptyList(), object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                onEvent?.invoke(
                    RtcEvent.IceCandidateGenerated(
                        candidate = candidate.sdp,
                        sdpMid = candidate.sdpMid,
                        sdpMLineIndex = candidate.sdpMLineIndex,
                    )
                )
            }

            override fun onDataChannel(channel: DataChannel) {
                Log.d(tag, "DataChannel received: ${channel.label()}")
                setDataChannel(channel)
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                onEvent?.invoke(RtcEvent.ConnectionStateChanged(newState.name.lowercase()))
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = Unit
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
            override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
            override fun onAddStream(stream: org.webrtc.MediaStream) = Unit
            override fun onRemoveStream(stream: org.webrtc.MediaStream) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) = Unit
        })
    }

    fun handleOffer(sdp: String, onAnswer: (String) -> Unit) {
        val pc = peerConnection ?: return
        pc.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                pc.createAnswer(object : SdpObserver {
                    override fun onCreateSuccess(desc: SessionDescription) {
                        pc.setLocalDescription(simpleObserver("setLocalAnswer"), desc)
                        onAnswer(desc.description)
                    }

                    override fun onSetSuccess() = Unit
                    override fun onCreateFailure(error: String) {
                        onEvent?.invoke(RtcEvent.Error(error))
                    }

                    override fun onSetFailure(error: String) {
                        onEvent?.invoke(RtcEvent.Error(error))
                    }
                }, MediaConstraints())
            }

            override fun onCreateSuccess(desc: SessionDescription) = Unit
            override fun onCreateFailure(error: String) {
                onEvent?.invoke(RtcEvent.Error(error))
            }

            override fun onSetFailure(error: String) {
                onEvent?.invoke(RtcEvent.Error(error))
            }
        }, SessionDescription(SessionDescription.Type.OFFER, sdp))
    }

    fun addIceCandidate(candidate: String, sdpMid: String, sdpMLineIndex: Int) {
        peerConnection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, candidate))
    }

    fun send(data: ByteArray, binary: Boolean = true): Boolean {
        val channel = dataChannel ?: return false
        if (channel.state() != DataChannel.State.OPEN) return false
        return channel.send(DataChannel.Buffer(ByteBuffer.wrap(data), binary))
    }

    fun sendText(text: String): Boolean {
        return send(text.toByteArray(Charsets.UTF_8), binary = false)
    }

    fun dispose() {
        dataChannel?.close()
        dataChannel?.dispose()
        dataChannel = null
        peerConnection?.close()
        peerConnection?.dispose()
        peerConnection = null
        factory?.dispose()
        factory = null
        Log.d(tag, "Disposed")
    }

    private fun setDataChannel(channel: DataChannel) {
        dataChannel = channel
        channel.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) = Unit

            override fun onStateChange() {
                when (channel.state()) {
                    DataChannel.State.OPEN -> onEvent?.invoke(RtcEvent.DataChannelOpen(channel.label()))
                    DataChannel.State.CLOSED -> onEvent?.invoke(RtcEvent.DataChannelClosed)
                    else -> Unit
                }
            }

            override fun onMessage(buffer: DataChannel.Buffer) {
                val bytes = ByteArray(buffer.data.remaining())
                buffer.data.get(bytes)
                onEvent?.invoke(RtcEvent.DataChannelMessage(bytes))
            }
        })
    }

    private fun simpleObserver(label: String): SdpObserver {
        return object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription) = Unit
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(error: String) {
                onEvent?.invoke(RtcEvent.Error("$label create failed: $error"))
            }

            override fun onSetFailure(error: String) {
                onEvent?.invoke(RtcEvent.Error("$label set failed: $error"))
            }
        }
    }
}
