package com.column.flashdrop.data.websocket

import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

sealed interface WsEvent {
    data object Connecting : WsEvent
    data object Connected : WsEvent
    data class Message(val msg: SignalingMsg) : WsEvent
    data class Error(val reason: String) : WsEvent
    data object Disconnected : WsEvent
}

class FlashDropWebSocket {

    private var webSocket: WebSocket? = null
    private val tag = "FlashDropWS"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MINUTES)
        .build()

    fun connect(url: String): Flow<WsEvent> = callbackFlow {
        Log.d(tag, "Connecting to $url")
        trySend(WsEvent.Connecting)

        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(tag, "Connected")
                trySend(WsEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Log.d(tag, "← ${text.take(120)}")
                val msg = SignalingMsg.fromJson(text)
                trySend(WsEvent.Message(msg))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d(tag, "Closing: $code $reason")
                webSocket.close(1000, null)
                trySend(WsEvent.Disconnected)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(tag, "Failed: ${t.message}")
                trySend(WsEvent.Error(t.message ?: "Connection failed"))
                close()
            }
        })

        awaitClose { disconnect() }
    }

    fun send(msg: SignalingMsg) {
        val json = msg.toJson()
        Log.d(tag, "→ ${json.take(120)}")
        webSocket?.send(json)
    }

    fun disconnect() {
        webSocket?.close(1000, "bye")
        webSocket = null
    }
}
