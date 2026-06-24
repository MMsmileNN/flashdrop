package com.column.flashdrop.data.transfer

import android.util.Base64
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.InputStream
import java.net.Socket
import java.security.MessageDigest
import kotlin.experimental.xor

internal data class WebSocketFrame(
    val opcode: Int,
    val payload: ByteArray,
)

internal class LocalWebSocketConnection(private val socket: Socket) {
    private val input = BufferedInputStream(socket.getInputStream())
    private val output = socket.getOutputStream()
    private val writeLock = Any()

    fun readFrame(): WebSocketFrame {
        val first = input.readByteStrict()
        val second = input.readByteStrict()
        val opcode = first and 0x0F
        val masked = (second and 0x80) != 0
        var length = (second and 0x7F).toLong()
        if (length == 126L) {
            length = input.readUnsignedShort().toLong()
        } else if (length == 127L) {
            length = input.readLong()
        }

        val mask = if (masked) input.readExactly(4) else null
        val payload = input.readExactly(length.toInt())
        if (mask != null) {
            for (i in payload.indices) {
                payload[i] = payload[i] xor mask[i % 4]
            }
        }
        return WebSocketFrame(opcode, payload)
    }

    fun sendText(text: String) {
        sendFrame(opcode = OPCODE_TEXT, payload = text.toByteArray(Charsets.UTF_8))
    }

    fun sendBinary(data: ByteArray) {
        sendFrame(opcode = OPCODE_BINARY, payload = data)
    }

    fun close() {
        runCatching { sendFrame(OPCODE_CLOSE, ByteArray(0)) }
        runCatching { socket.close() }
    }

    private fun sendFrame(opcode: Int, payload: ByteArray) {
        synchronized(writeLock) {
            output.write(0x80 or opcode)
            when {
                payload.size < 126 -> output.write(payload.size)
                payload.size <= 0xFFFF -> {
                    output.write(126)
                    output.write((payload.size shr 8) and 0xFF)
                    output.write(payload.size and 0xFF)
                }
                else -> {
                    output.write(127)
                    for (shift in 56 downTo 0 step 8) {
                        output.write(((payload.size.toLong() shr shift) and 0xFF).toInt())
                    }
                }
            }
            output.write(payload)
            output.flush()
        }
    }

    companion object {
        const val OPCODE_TEXT = 1
        const val OPCODE_BINARY = 2
        const val OPCODE_CLOSE = 8
    }
}

internal fun performServerHandshake(socket: Socket): Boolean {
    var webSocketKey: String? = null
    val input = socket.getInputStream()
    val requestLine = input.readHttpLine() ?: return false
    if (!requestLine.startsWith("GET ")) return false

    while (true) {
        val line = input.readHttpLine() ?: return false
        if (line.isEmpty()) break
        val separator = line.indexOf(':')
        if (separator > 0) {
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            if (key.equals("Sec-WebSocket-Key", ignoreCase = true)) {
                webSocketKey = value
            }
        }
    }

    val accept = webSocketAccept(webSocketKey ?: return false)
    val response = buildString {
        append("HTTP/1.1 101 Switching Protocols\r\n")
        append("Upgrade: websocket\r\n")
        append("Connection: Upgrade\r\n")
        append("Sec-WebSocket-Accept: $accept\r\n")
        append("\r\n")
    }
    socket.getOutputStream().write(response.toByteArray(Charsets.UTF_8))
    socket.getOutputStream().flush()
    return true
}

private fun webSocketAccept(key: String): String {
    val digest = MessageDigest.getInstance("SHA-1")
        .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.UTF_8))
    return Base64.encodeToString(digest, Base64.NO_WRAP)
}

private fun InputStream.readByteStrict(): Int {
    val value = read()
    if (value < 0) throw EOFException("Unexpected end of WebSocket stream")
    return value
}

private fun InputStream.readHttpLine(): String? {
    val bytes = mutableListOf<Byte>()
    while (true) {
        val value = read()
        if (value < 0) return null
        if (value == '\n'.code) break
        if (value != '\r'.code) bytes.add(value.toByte())
    }
    return bytes.toByteArray().toString(Charsets.UTF_8)
}

private fun InputStream.readExactly(size: Int): ByteArray {
    val buffer = ByteArray(size)
    var offset = 0
    while (offset < size) {
        val read = read(buffer, offset, size - offset)
        if (read < 0) throw EOFException("Unexpected end of WebSocket payload")
        offset += read
    }
    return buffer
}

private fun InputStream.readUnsignedShort(): Int {
    return (readByteStrict() shl 8) or readByteStrict()
}

private fun InputStream.readLong(): Long {
    var value = 0L
    repeat(8) {
        value = (value shl 8) or readByteStrict().toLong()
    }
    return value
}
