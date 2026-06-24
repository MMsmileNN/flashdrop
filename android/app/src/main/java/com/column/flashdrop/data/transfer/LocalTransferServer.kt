package com.column.flashdrop.data.transfer

import android.content.Context
import android.util.Log
import com.column.flashdrop.data.file.FileStorage
import com.column.flashdrop.data.history.TransferHistoryRepository
import com.column.flashdrop.data.history.manifestFilesToTransferFiles
import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferSession
import com.column.flashdrop.data.model.TransferState
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LocalTransferServer(
    context: Context,
    private val requestStore: IncomingRequestStore = IncomingRequestStore.shared,
) {
    private val appContext = context.applicationContext
    private val fileStorage = FileStorage(appContext)
    private val transferHistoryRepository = TransferHistoryRepository(appContext)
    private val writer = ResumableFileWriter(File(appContext.cacheDir, "lan-transfer"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessions = mutableMapOf<String, ServerSession>()
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    val port: Int
        get() = serverSocket?.localPort ?: 0

    fun start(): Int {
        if (serverSocket != null) return port
        val socket = ServerSocket(0)
        serverSocket = socket
        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                runCatching { socket.accept() }
                    .onSuccess { client -> launch { handleClient(client) } }
                    .onFailure { error -> Log.d(TAG, "Accept stopped: ${error.message}") }
            }
        }
        return socket.localPort
    }

    fun stop() {
        acceptJob?.cancel()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        var connection: LocalWebSocketConnection? = null
        var sessionId: String? = null
        try {
            if (!performServerHandshake(socket)) {
                socket.close()
                return
            }
            connection = LocalWebSocketConnection(socket)
            while (!socket.isClosed) {
                val frame = connection.readFrame()
                when (frame.opcode) {
                    LocalWebSocketConnection.OPCODE_TEXT -> {
                        val msg = TransferMessage.fromJson(frame.payload.toString(Charsets.UTF_8))
                        if (msg is TransferMessage.TransferRequest) sessionId = msg.sessionId
                        handleMessage(connection, msg)
                    }
                    LocalWebSocketConnection.OPCODE_BINARY -> {
                        val id = sessionId ?: continue
                        handleBinaryChunk(connection, id, frame.payload)
                    }
                    LocalWebSocketConnection.OPCODE_CLOSE -> return
                }
            }
        } catch (error: Exception) {
            sessionId?.let { requestStore.pause(it) }
            Log.e(TAG, "Client handler failed: ${error.message}")
        } finally {
            connection?.close()
        }
    }

    private fun handleMessage(connection: LocalWebSocketConnection, msg: TransferMessage) {
        when (msg) {
            is TransferMessage.TransferRequest -> handleTransferRequest(connection, msg)
            is TransferMessage.ResumeQuery -> handleResumeQuery(connection, msg)
            is TransferMessage.FileStart -> {
                val session = sessions.getOrPut(msg.sessionId) { ServerSession() }
                session.currentFileId = msg.fileId
            }
            is TransferMessage.FileChunkMeta -> {
                val session = sessions.getOrPut(msg.sessionId) { ServerSession() }
                session.pendingChunk = msg
                session.currentFileId = msg.fileId
            }
            is TransferMessage.FileComplete -> handleFileComplete(connection, msg)
            else -> Unit
        }
    }

    private fun handleTransferRequest(
        connection: LocalWebSocketConnection,
        msg: TransferMessage.TransferRequest,
    ) {
        val request = IncomingTransferRequest(
            sessionId = msg.sessionId,
            peerDeviceId = msg.peerDeviceId,
            peerName = msg.peerName,
            files = msg.files,
            totalBytes = msg.files.sumOf { it.size },
            packageType = msg.packageType,
            status = IncomingRequestStatus.PENDING,
            fileProgress = msg.files.associate { it.fileId to writer.resumeOffset(msg.sessionId, it.fileId) },
        )
        sessions[msg.sessionId] = ServerSession(files = msg.files.associateBy { it.fileId })
        requestStore.addOrUpdate(request)
        requestStore.setResponder(msg.sessionId) { accepted ->
            connection.sendText(
                TransferMessage.TransferAccept(
                    sessionId = msg.sessionId,
                    accepted = accepted,
                    reason = if (accepted) "" else "user-rejected",
                ).toJson()
            )
        }
    }

    private fun handleResumeQuery(connection: LocalWebSocketConnection, msg: TransferMessage.ResumeQuery) {
        val state = TransferMessage.ResumeState(
            sessionId = msg.sessionId,
            files = msg.files.map { fileId ->
                ResumeFileState(fileId = fileId, receivedBytes = writer.resumeOffset(msg.sessionId, fileId))
            },
        )
        connection.sendText(state.toJson())
    }

    private fun handleBinaryChunk(connection: LocalWebSocketConnection, sessionId: String, data: ByteArray) {
        val session = sessions[sessionId] ?: return
        val meta = session.pendingChunk ?: return
        val written = writer.writeChunk(sessionId, meta.fileId, meta.offset, data)
        requestStore.updateProgress(sessionId, meta.fileId, written)
        connection.sendText(
            TransferMessage.FileProgress(
                sessionId = sessionId,
                fileId = meta.fileId,
                receivedBytes = written,
            ).toJson()
        )
        session.pendingChunk = null
    }

    private fun handleFileComplete(connection: LocalWebSocketConnection, msg: TransferMessage.FileComplete) {
        val session = sessions[msg.sessionId] ?: return
        val manifest = session.files[msg.fileId] ?: return
        try {
            val complete = writer.completeFile(msg.sessionId, msg.fileId, manifest.name, msg.size)
            val saved = fileStorage.saveFileFromDisk(complete, manifest.name, manifest.mime)
            complete.delete()
            requestStore.addSavedFile(
                msg.sessionId,
                ReceivedFileInfo(
                    name = saved.name,
                    path = saved.path,
                    sizeBytes = saved.sizeBytes,
                    mimeType = saved.mimeType,
                    timestamp = saved.timestamp,
                ),
            )
            requestStore.updateProgress(msg.sessionId, msg.fileId, saved.sizeBytes)

            val request = requestStore.find(msg.sessionId)
            val allDone = request?.files?.all { file ->
                (request.fileProgress[file.fileId] ?: 0L) >= file.size
            } ?: false
            if (allDone) {
                requestStore.complete(msg.sessionId)
                request?.let { saveReceiveHistory(it, TransferState.COMPLETED) }
                writer.cleanup(msg.sessionId)
            }
        } catch (error: Exception) {
            requestStore.fail(msg.sessionId, error.message ?: "保存文件失败")
            requestStore.find(msg.sessionId)?.let { saveReceiveHistory(it, TransferState.FAILED) }
            connection.close()
        }
    }

    private fun saveReceiveHistory(request: IncomingTransferRequest, state: TransferState) {
        val now = System.currentTimeMillis()
        val status = if (state == TransferState.COMPLETED) FileTransferStatus.DONE else FileTransferStatus.FAILED
        scope.launch {
            transferHistoryRepository.save(
                TransferSession(
                    id = request.sessionId,
                    targetDevice = Device(
                        id = request.peerDeviceId,
                        name = request.peerName,
                        platform = DevicePlatform.WEB,
                        isOnline = false,
                        connectionType = ConnectionType.QR,
                    ),
                    files = manifestFilesToTransferFiles(request.files, request.fileProgress, status),
                    direction = TransferDirection.RECEIVE,
                    state = state,
                    overallProgress = if (state == TransferState.COMPLETED) 1f else request.progress,
                    durationSeconds = ((now - request.createdAtMillis) / 1_000).toInt().coerceAtLeast(0),
                    timestampMillis = request.createdAtMillis,
                )
            )
        }
    }

    private data class ServerSession(
        val files: Map<String, TransferManifestFile> = emptyMap(),
        var pendingChunk: TransferMessage.FileChunkMeta? = null,
        var currentFileId: String? = null,
    )

    companion object {
        private const val TAG = "LocalTransferServer"
    }
}
