package com.column.flashdrop.data.websocket

import android.net.Uri
import org.json.JSONObject
import java.util.UUID

data class FlashDropUri(
    val host: String,
    val port: Int,
    val wsUrl: String,
) {
    companion object {
        fun parse(raw: String): FlashDropUri? {
            val trimmed = raw.trim()
            val uri = Uri.parse(trimmed)

            if (uri.scheme == "flashdrop" && uri.host == "connect") {
                val host = uri.getQueryParameter("host") ?: return null
                val port = uri.getQueryParameter("port")?.toIntOrNull() ?: return null
                val wsUrl = uri.getQueryParameter("ws") ?: return null
                if (!wsUrl.startsWith("ws://") && !wsUrl.startsWith("wss://")) return null
                return FlashDropUri(host = host, port = port, wsUrl = wsUrl)
            }

            if (uri.scheme == "http" || uri.scheme == "https") {
                val host = uri.host ?: return null
                val port = if (uri.port > 0) uri.port else 8080
                val wsUrl = "ws://$host:$port/ws"
                return FlashDropUri(host = host, port = port, wsUrl = wsUrl)
            }

            if (trimmed.startsWith("ws://") || trimmed.startsWith("wss://")) {
                val wsUri = Uri.parse(trimmed)
                val host = wsUri.host ?: return null
                val port = if (wsUri.port > 0) wsUri.port else 8080
                return FlashDropUri(host = host, port = port, wsUrl = trimmed)
            }

            return null
        }
    }
}

sealed interface SignalingMsg {
    data class Hello(
        val deviceId: String,
        val name: String,
        val role: String,
    ) : SignalingMsg

    data class Offer(val sdp: String) : SignalingMsg
    data class Answer(val sdp: String) : SignalingMsg
    data class IceCandidate(
        val candidate: String,
        val sdpMid: String,
        val sdpMLineIndex: Int,
    ) : SignalingMsg

    data class FileOffer(
        val fileName: String,
        val fileSize: Long,
        val mimeType: String,
    ) : SignalingMsg

    data class FileAccept(val accepted: Boolean) : SignalingMsg
    data class Bye(val reason: String = "") : SignalingMsg
    data class Unknown(val raw: String) : SignalingMsg

    fun toJson(): String {
        val obj = JSONObject()
        when (this) {
            is Hello -> {
                obj.put("type", "hello")
                obj.put("deviceId", deviceId)
                obj.put("name", name)
                obj.put("role", role)
            }
            is Offer -> {
                obj.put("type", "offer")
                obj.put("sdp", sdp)
            }
            is Answer -> {
                obj.put("type", "answer")
                obj.put("sdp", sdp)
            }
            is IceCandidate -> {
                obj.put("type", "ice-candidate")
                obj.put("candidate", candidate)
                obj.put("sdpMid", sdpMid)
                obj.put("sdpMLineIndex", sdpMLineIndex)
            }
            is FileOffer -> {
                obj.put("type", "file-offer")
                obj.put("fileName", fileName)
                obj.put("fileSize", fileSize)
                obj.put("mimeType", mimeType)
            }
            is FileAccept -> {
                obj.put("type", "file-accept")
                obj.put("accepted", accepted)
            }
            is Bye -> {
                obj.put("type", "bye")
                obj.put("reason", reason)
            }
            is Unknown -> return raw
        }
        return obj.toString()
    }

    companion object {
        fun fromJson(text: String): SignalingMsg {
            return try {
                val obj = JSONObject(text)
                when (obj.optString("type")) {
                    "hello" -> Hello(
                        deviceId = obj.optString("deviceId", ""),
                        name = obj.optString("name", ""),
                        role = obj.optString("role", ""),
                    )
                    "offer" -> Offer(sdp = obj.getString("sdp"))
                    "answer" -> Answer(sdp = obj.getString("sdp"))
                    "ice-candidate" -> IceCandidate(
                        candidate = obj.getString("candidate"),
                        sdpMid = obj.optString("sdpMid", "0"),
                        sdpMLineIndex = obj.optInt("sdpMLineIndex", 0),
                    )
                    "file-offer" -> FileOffer(
                        fileName = obj.getString("fileName"),
                        fileSize = obj.getLong("fileSize"),
                        mimeType = obj.optString("mimeType", "application/octet-stream"),
                    )
                    "file-accept" -> FileAccept(accepted = obj.getBoolean("accepted"))
                    "bye" -> Bye(reason = obj.optString("reason", ""))
                    else -> Unknown(text)
                }
            } catch (e: Exception) {
                Unknown(text)
            }
        }

        fun generateDeviceId(): String = UUID.randomUUID().toString().take(8)
    }
}
