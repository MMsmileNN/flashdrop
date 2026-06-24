package com.column.flashdrop.data.transfer

import android.content.Context
import android.os.Build
import android.util.Log
import com.column.flashdrop.data.file.SelectedFile
import java.io.File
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
import okio.ByteString.Companion.toByteString

sealed interface LanTransferEvent {
    data object Connecting : LanTransferEvent
    data object Preparing : LanTransferEvent
    data object WaitingForAccept : LanTransferEvent
    data class Transferring(
        val fileName: String,
        val sentBytes: Long,
        val totalBytes: Long,
    ) : LanTransferEvent
    data object Completed : LanTransferEvent
    data class Rejected(val reason: String) : LanTransferEvent
    data class Error(val reason: String) : LanTransferEvent
}

class LanTransferClient(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MINUTES)
        .build()

    fun sendFiles(wsUrl: String, peerName: String, files: List<SelectedFile>, zipBeforeSend: Boolean): Flow<LanTransferEvent> =
        callbackFlow {
            if (files.isEmpty()) {
                trySend(LanTransferEvent.Error("未选择文件"))
                close()
                return@callbackFlow
            }

            trySend(LanTransferEvent.Connecting)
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
            var webSocket: WebSocket? = null
            var accepted = false
            val listener = object : WebSocketListener() {
                override fun onOpen(socket: WebSocket, response: Response) {
                    webSocket = socket
                    socket.send(
                        TransferMessage.Hello(
                            deviceId = Build.ID.take(12),
                            name = Build.MODEL,
                            role = "sender",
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
                    when (val msg = TransferMessage.fromJson(text)) {
                        is TransferMessage.TransferAccept -> {
                            if (!msg.accepted) {
                                trySend(LanTransferEvent.Rejected(msg.reason.ifBlank { "对方已拒绝" }))
                                close()
                                return
                            }
                            accepted = true
                            socket.send(TransferMessage.ResumeQuery(sessionId, prepared.files.map { it.manifest.fileId }).toJson())
                        }

                        is TransferMessage.ResumeState -> {
                            if (accepted) {
                                sendPreparedFiles(socket, sessionId, prepared, msg.files.associate { it.fileId to it.receivedBytes })
                            }
                        }

                        is TransferMessage.FileProgress -> {
                            val file = prepared.files.firstOrNull { it.manifest.fileId == msg.fileId }
                            if (file != null) {
                                trySend(LanTransferEvent.Transferring(file.manifest.name, msg.receivedBytes, file.manifest.size))
                            }
                        }

                        else -> Unit
                    }
                }

                override fun onFailure(socket: WebSocket, t: Throwable, response: Response?) {
                    Log.e(TAG, "Send failed: ${t.message}")
                    trySend(LanTransferEvent.Error(t.message ?: "连接失败"))
                    close()
                }

                override fun onClosed(socket: WebSocket, code: Int, reason: String) {
                    close()
                }

                private fun sendPreparedFiles(
                    socket: WebSocket,
                    sessionId: String,
                    prepared: PreparedTransfer,
                    resumeOffsets: Map<String, Long>,
                ) {
                    try {
                        prepared.files.forEach { file ->
                            val startOffset = resumeOffsets[file.manifest.fileId]?.coerceAtMost(file.manifest.size) ?: 0L
                            socket.send(
                                TransferMessage.FileStart(
                                    sessionId = sessionId,
                                    fileId = file.manifest.fileId,
                                    offset = startOffset,
                                    chunkSize = CHUNK_SIZE,
                                ).toJson()
                            )
                            streamFile(socket, sessionId, file, startOffset)
                            socket.send(
                                TransferMessage.FileComplete(
                                    sessionId = sessionId,
                                    fileId = file.manifest.fileId,
                                    size = file.manifest.size,
                                ).toJson()
                            )
                        }
                        trySend(LanTransferEvent.Completed)
                        socket.close(1000, "complete")
                        close()
                    } catch (error: Exception) {
                        trySend(LanTransferEvent.Error(error.message ?: "发送失败"))
                        socket.close(1011, "send-error")
                        close()
                    }
                }

                private fun streamFile(socket: WebSocket, sessionId: String, file: PreparedFile, startOffset: Long) {
                    file.openStream().use { input ->
                        var skipped = 0L
                        while (skipped < startOffset) {
                            val delta = input.skip(startOffset - skipped)
                            if (delta <= 0L) break
                            skipped += delta
                        }

                        val buffer = ByteArray(CHUNK_SIZE)
                        var offset = startOffset
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            val chunk = if (read == buffer.size) buffer else buffer.copyOf(read)
                            socket.send(
                                TransferMessage.FileChunkMeta(
                                    sessionId = sessionId,
                                    fileId = file.manifest.fileId,
                                    offset = offset,
                                    size = read,
                                ).toJson()
                            )
                            socket.send(chunk.toByteString())
                            offset += read
                            trySend(LanTransferEvent.Transferring(file.manifest.name, offset, file.manifest.size))
                        }
                    }
                }
            }

            webSocket = client.newWebSocket(request, listener)
            awaitClose { webSocket?.close(1000, "bye") }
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
        return "tx-${UUID.nameUUIDFromBytes(raw.toByteArray())}"
    }

    companion object {
        private const val TAG = "LanTransferClient"
        private const val CHUNK_SIZE = 256 * 1024
    }
}
