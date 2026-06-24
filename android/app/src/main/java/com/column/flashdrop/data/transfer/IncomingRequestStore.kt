package com.column.flashdrop.data.transfer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class IncomingRequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    TRANSFERRING,
    PAUSED,
    COMPLETED,
    FAILED,
}

val IncomingRequestStatus.isReceivable: Boolean
    get() = when (this) {
        IncomingRequestStatus.PENDING,
        IncomingRequestStatus.ACCEPTED,
        IncomingRequestStatus.TRANSFERRING,
        IncomingRequestStatus.PAUSED -> true
        IncomingRequestStatus.REJECTED,
        IncomingRequestStatus.COMPLETED,
        IncomingRequestStatus.FAILED -> false
    }

data class IncomingTransferRequest(
    val sessionId: String,
    val peerDeviceId: String,
    val peerName: String,
    val files: List<TransferManifestFile>,
    val totalBytes: Long,
    val packageType: PackageType,
    val status: IncomingRequestStatus,
    val fileProgress: Map<String, Long> = emptyMap(),
    val savedFiles: List<ReceivedFileInfo> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val errorMessage: String? = null,
) {
    val receivedBytes: Long
        get() = fileProgress.values.sum()

    val progress: Float
        get() = if (totalBytes <= 0L) 0f else (receivedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

data class ReceivedFileInfo(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val mimeType: String,
    val timestamp: Long = System.currentTimeMillis(),
)

class IncomingRequestStore {
    private val _requests = MutableStateFlow<List<IncomingTransferRequest>>(emptyList())
    private val responders = mutableMapOf<String, (Boolean) -> Unit>()
    private val responderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val requests: StateFlow<List<IncomingTransferRequest>> = _requests

    fun addOrUpdate(request: IncomingTransferRequest) {
        _requests.update { current ->
            val index = current.indexOfFirst { it.sessionId == request.sessionId }
            if (index < 0) current + request
            else current.toMutableList().also { it[index] = request.copy(updatedAtMillis = System.currentTimeMillis()) }
        }
    }

    fun find(sessionId: String): IncomingTransferRequest? {
        return _requests.value.firstOrNull { it.sessionId == sessionId }
    }

    fun accept(sessionId: String) {
        updateStatus(sessionId, IncomingRequestStatus.ACCEPTED)
        notifyResponder(sessionId, accepted = true)
    }

    fun reject(sessionId: String) {
        updateStatus(sessionId, IncomingRequestStatus.REJECTED)
        notifyResponder(sessionId, accepted = false)
    }

    fun pause(sessionId: String) {
        updateStatus(sessionId, IncomingRequestStatus.PAUSED)
    }

    fun complete(sessionId: String) {
        updateStatus(sessionId, IncomingRequestStatus.COMPLETED)
    }

    fun fail(sessionId: String, reason: String) {
        mutate(sessionId) { it.copy(status = IncomingRequestStatus.FAILED, errorMessage = reason) }
    }

    fun updateProgress(sessionId: String, fileId: String, receivedBytes: Long) {
        mutate(sessionId) { request ->
            request.copy(
                status = IncomingRequestStatus.TRANSFERRING,
                fileProgress = request.fileProgress + (fileId to receivedBytes),
            )
        }
    }

    fun addSavedFile(sessionId: String, file: ReceivedFileInfo) {
        mutate(sessionId) { request ->
            val nextFiles = (request.savedFiles + file).distinctBy { "${it.path}:${it.name}" }
            request.copy(savedFiles = nextFiles)
        }
    }

    fun remove(sessionId: String) {
        _requests.update { current -> current.filterNot { it.sessionId == sessionId } }
        responders.remove(sessionId)
    }

    fun setResponder(sessionId: String, responder: (Boolean) -> Unit) {
        responders[sessionId] = responder
    }

    private fun notifyResponder(sessionId: String, accepted: Boolean) {
        val responder = responders[sessionId] ?: return
        responderScope.launch {
            responder(accepted)
        }
    }

    private fun updateStatus(sessionId: String, status: IncomingRequestStatus) {
        mutate(sessionId) { it.copy(status = status) }
    }

    private fun mutate(sessionId: String, transform: (IncomingTransferRequest) -> IncomingTransferRequest) {
        _requests.update { current ->
            current.map { request ->
                if (request.sessionId == sessionId) {
                    transform(request).copy(updatedAtMillis = System.currentTimeMillis())
                } else {
                    request
                }
            }
        }
    }

    companion object {
        val shared = IncomingRequestStore()
    }
}
