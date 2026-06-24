package com.column.flashdrop.data.transfer

import android.content.Context
import android.os.Build
import android.util.Log
import com.column.flashdrop.data.file.SelectedFile
import com.column.flashdrop.data.webrtc.WebRtcTransferSession
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

class RtcTransferClient(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MINUTES)
        .build()

    fun sendFiles(wsUrl: String, files: List<SelectedFile>, zipBeforeSend: Boolean): Flow<LanTransferEvent> =
        callbackFlow {
            val rtc = WebRtcTransferSession.manager
            if (rtc?.isDataChannelOpen != true) {
                trySend(LanTransferEvent.Error("WebRTC 通道未连接"))
                close()
                return@callbackFlow
            }
            if (files.isEmpty()) {
                trySend(LanTransferEvent.Error("未选择文件"))
                close()
                return@callbackFlow
            }

            val prepared = runCatching {
                if (zipBeforeSend) {
                    trySend(LanTransferEvent.Preparing)
                    PreparedTransfer.fromZip(ZipPackageBuilder.buildFromSelectedFiles(context, files))
                } else {
                    PreparedTransfer.fromSelectedFiles(context, files)
                }
            }.getOrElse { error ->
                trySend(LanTransferEvent.Error(error.message ?: "准备文件失败"))
                close()
                return@callbackFlow
            }

            val sessionId = stableSessionId(wsUrl, prepared.files)
            val request = Request.Builder().url(wsUrl).build()
            var socketRef: WebSocket? = null

            trySend(LanTransferEvent.Connecting)
            socketRef = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(socket: WebSocket, response: Response) {
                    socket.send(
                        TransferMessage.Hello(
                            deviceId = Build.ID.take(12),
                            name = Build.MODEL,
                            role = "android",
                        ).toJson()
                    )
                    socket.send(
                        TransferMessage.TransferRequest(
                            sessionId = sessionId,
                            peerDeviceId = Build.ID.take(12),
                            peerName = Build.MODEL,
                            packageType = prepared.packageType,
                            files = prepared.files.map { it.manifest },
                        ).toJson()
                    )
                    trySend(LanTransferEvent.WaitingForAccept)
                }

                override fun onMessage(socket: WebSocket, text: String) {
                    val msg = TransferMessage.fromJson(text)
                    if (msg is TransferMessage.TransferAccept) {
                        if (!msg.accepted) {
                            trySend(LanTransferEvent.Rejected(msg.reason.ifBlank { "对方已拒绝" }))
                            close()
                            return
                        }
                        runCatching {
                            sendPreparedFiles(rtc, prepared) { fileName, sentBytes, totalBytes ->
                                trySend(LanTransferEvent.Transferring(fileName, sentBytes, totalBytes))
                            }
                            trySend(LanTransferEvent.Completed)
                            socket.close(1000, "complete")
                            close()
                        }.onFailure { error ->
                            trySend(LanTransferEvent.Error(error.message ?: "发送失败"))
                            socket.close(1011, "send-error")
                            close()
                        }
                    }
                }

                override fun onFailure(socket: WebSocket, t: Throwable, response: Response?) {
                    Log.e(TAG, "RTC signaling failed: ${t.message}")
                    trySend(LanTransferEvent.Error(t.message ?: "连接失败"))
                    close()
                }
            })

            awaitClose { socketRef?.close(1000, "bye") }
        }

    private fun sendPreparedFiles(
        rtc: com.column.flashdrop.data.webrtc.WebRtcManager,
        prepared: PreparedTransfer,
        onProgress: (fileName: String, sentBytes: Long, totalBytes: Long) -> Unit,
    ) {
        prepared.files.forEach { file ->
            rtc.sendText(
                """{"type":"file-begin","name":${jsonString(file.manifest.name)},"size":${file.manifest.size},"mime":${jsonString(file.manifest.mime)}}"""
            )

            file.openStream().use { input ->
                val buffer = ByteArray(CHUNK_SIZE)
                var sent = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val chunk = if (read == buffer.size) buffer else buffer.copyOf(read)
                    if (!rtc.send(chunk, binary = true)) {
                        throw IllegalStateException("WebRTC 通道已断开")
                    }
                    sent += read
                    onProgress(file.manifest.name, sent, file.manifest.size)
                }
            }

            rtc.sendText("""{"type":"file-end"}""")
        }
        rtc.sendText("""{"type":"transfer-complete"}""")
    }

    private data class PreparedTransfer(
        val packageType: PackageType,
        val files: List<PreparedFile>,
    ) {
        companion object {
            fun fromSelectedFiles(context: Context, files: List<SelectedFile>): PreparedTransfer {
                return PreparedTransfer(
                    packageType = PackageType.RAW,
                    files = files.map { file ->
                        PreparedFile(
                            manifest = TransferManifestFile(
                                fileId = UUID.nameUUIDFromBytes(file.uri.toString().toByteArray()).toString(),
                                name = file.name,
                                size = file.sizeBytes.coerceAtLeast(0L),
                                mime = file.mimeType,
                            ),
                            openStream = {
                                context.contentResolver.openInputStream(file.uri)
                                    ?: throw IllegalStateException("无法读取文件: ${file.name}")
                            },
                        )
                    },
                )
            }

            fun fromZip(zip: ZipPackage): PreparedTransfer {
                return PreparedTransfer(
                    packageType = PackageType.ZIP,
                    files = listOf(
                        PreparedFile(
                            manifest = TransferManifestFile(
                                fileId = UUID.nameUUIDFromBytes(zip.file.absolutePath.toByteArray()).toString(),
                                name = zip.name,
                                size = zip.sizeBytes,
                                mime = zip.mimeType,
                            ),
                            openStream = { zip.file.inputStream() },
                        )
                    ),
                )
            }
        }
    }

    private data class PreparedFile(
        val manifest: TransferManifestFile,
        val openStream: () -> InputStream,
    )

    private fun stableSessionId(wsUrl: String, files: List<PreparedFile>): String {
        val raw = buildString {
            append(wsUrl)
            files.forEach { file ->
                append('|')
                append(file.manifest.fileId)
                append(':')
                append(file.manifest.size)
            }
        }
        return "rtc-${UUID.nameUUIDFromBytes(raw.toByteArray())}"
    }

    private fun jsonString(value: String): String {
        return org.json.JSONObject.quote(value)
    }

    companion object {
        private const val TAG = "RtcTransferClient"
        private const val CHUNK_SIZE = 16 * 1024
    }
}
