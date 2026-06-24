package com.column.flashdrop.feature.send.transfer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.column.flashdrop.data.file.FileStorage
import com.column.flashdrop.data.file.SavedFile
import com.column.flashdrop.data.file.SelectedFileRepository
import com.column.flashdrop.data.history.TransferHistoryRepository
import com.column.flashdrop.data.history.selectedFilesToTransferFiles
import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferSession
import com.column.flashdrop.data.model.TransferState
import com.column.flashdrop.data.transfer.LanTransferClient
import com.column.flashdrop.data.transfer.LanTransferEvent
import com.column.flashdrop.data.transfer.RtcTransferClient
import com.column.flashdrop.data.webrtc.WebRtcTransferSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TransferPhase { CONNECTING, PREPARING, WAITING, RECEIVING, COMPLETED, ERROR }

data class ReceivingFile(
    val name: String,
    val totalSize: Long,
    val receivedSize: Long = 0,
    val mimeType: String = "application/octet-stream",
    val done: Boolean = false,
)

data class TransferUiState(
    val phase: TransferPhase = TransferPhase.CONNECTING,
    val peerName: String = "",
    val files: List<ReceivingFile> = emptyList(),
    val savedFiles: List<SavedFile> = emptyList(),
    val overallProgress: Float = 0f,
    val speedDisplay: String = "—",
    val errorMessage: String? = null,
    val isComplete: Boolean = false,
)

class TransferViewModel(application: Application) : AndroidViewModel(application) {

    private val fileStorage = FileStorage(application)
    private val lanTransferClient = LanTransferClient(application)
    private val rtcTransferClient = RtcTransferClient(application)
    private val transferHistoryRepository = TransferHistoryRepository(application)
    private var transferJob: Job? = null
    private var transferStartedAtMillis: Long = 0L
    private var historySaved = false

    private val _uiState = MutableStateFlow(TransferUiState())
    val uiState: StateFlow<TransferUiState> = _uiState

    fun connectAndListen(url: String, peerName: String) {
        if (transferJob?.isActive == true) return
        val selectedFiles = SelectedFileRepository.selectedFiles.value
        val zipBeforeSend = SelectedFileRepository.zipBeforeSend.value
        transferStartedAtMillis = System.currentTimeMillis()
        historySaved = false
        _uiState.update {
            it.copy(
                phase = TransferPhase.CONNECTING,
                peerName = peerName,
                files = selectedFiles.map { file ->
                    ReceivingFile(
                        name = file.name,
                        totalSize = file.sizeBytes.coerceAtLeast(0L),
                        mimeType = file.mimeType,
                    )
                },
                errorMessage = null,
            )
        }

        transferJob = viewModelScope.launch {
            val events = if (WebRtcTransferSession.isReady) {
                rtcTransferClient.sendFiles(url, selectedFiles, zipBeforeSend)
            } else {
                lanTransferClient.sendFiles(url, peerName, selectedFiles, zipBeforeSend)
            }
            events.collect { event ->
                handleSendEvent(event)
            }
        }
    }

    private fun handleSendEvent(event: LanTransferEvent) {
        when (event) {
            LanTransferEvent.Connecting -> {
                _uiState.update { it.copy(phase = TransferPhase.CONNECTING, speedDisplay = "CONNECTING") }
            }
            LanTransferEvent.Preparing -> {
                _uiState.update { it.copy(phase = TransferPhase.PREPARING, speedDisplay = "CREATING ZIP") }
            }
            LanTransferEvent.WaitingForAccept -> {
                _uiState.update { it.copy(phase = TransferPhase.WAITING, speedDisplay = "WAITING FOR ACCEPT") }
            }
            is LanTransferEvent.Transferring -> {
                _uiState.update { state ->
                    val files = state.files.map { file ->
                        if (file.name == event.fileName) {
                            file.copy(
                                receivedSize = event.sentBytes.coerceAtMost(event.totalBytes),
                                totalSize = event.totalBytes,
                                done = event.sentBytes >= event.totalBytes,
                            )
                        } else {
                            file
                        }
                    }.ifEmpty {
                        listOf(
                            ReceivingFile(
                                name = event.fileName,
                                totalSize = event.totalBytes,
                                receivedSize = event.sentBytes,
                                done = event.sentBytes >= event.totalBytes,
                            )
                        )
                    }
                    val total = files.sumOf { it.totalSize }.coerceAtLeast(1L)
                    val sent = files.sumOf { it.receivedSize }
                    state.copy(
                        phase = TransferPhase.RECEIVING,
                        files = files,
                        overallProgress = (sent.toFloat() / total).coerceIn(0f, 1f),
                        speedDisplay = "${event.sentBytes / 1024} KB sent",
                    )
                }
            }
            LanTransferEvent.Completed -> {
                _uiState.update { state ->
                    state.copy(
                        phase = TransferPhase.COMPLETED,
                        files = state.files.map { it.copy(receivedSize = it.totalSize, done = true) },
                        overallProgress = 1f,
                        isComplete = true,
                    )
                }
                saveSendHistory(TransferState.COMPLETED)
            }
            is LanTransferEvent.Rejected -> {
                _uiState.update {
                    it.copy(phase = TransferPhase.ERROR, errorMessage = event.reason)
                }
                saveSendHistory(TransferState.FAILED)
            }
            is LanTransferEvent.Error -> {
                _uiState.update {
                    it.copy(phase = TransferPhase.ERROR, errorMessage = event.reason)
                }
                saveSendHistory(TransferState.FAILED)
            }
        }
    }

    private fun saveSendHistory(state: TransferState) {
        if (historySaved) return
        val selectedFiles = SelectedFileRepository.selectedFiles.value
        if (selectedFiles.isEmpty()) return

        historySaved = true
        val startedAt = transferStartedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val now = System.currentTimeMillis()
        val currentState = _uiState.value
        val fileStatus = if (state == TransferState.COMPLETED) FileTransferStatus.DONE else FileTransferStatus.FAILED

        viewModelScope.launch {
            transferHistoryRepository.save(
                TransferSession(
                    id = "tx-send-$startedAt",
                    targetDevice = Device(
                        id = "peer-${currentState.peerName.ifBlank { "unknown" }}",
                        name = currentState.peerName.ifBlank { "Unknown" },
                        platform = DevicePlatform.WEB,
                        isOnline = false,
                        connectionType = ConnectionType.QR,
                    ),
                    files = selectedFilesToTransferFiles(selectedFiles, fileStatus),
                    direction = TransferDirection.SEND,
                    state = state,
                    overallProgress = if (state == TransferState.COMPLETED) 1f else currentState.overallProgress,
                    durationSeconds = ((now - startedAt) / 1_000).toInt().coerceAtLeast(0),
                    timestampMillis = startedAt,
                )
            )
        }
    }

    fun loadSavedFiles() {
        val files = fileStorage.getReceivedFiles()
        _uiState.update { it.copy(savedFiles = files) }
    }

    fun getOpenFileIntent(savedFile: SavedFile) = fileStorage.openFile(savedFile)

    fun getOpenDirectoryIntent() = fileStorage.openFlashDropDirectory()

    fun getOpenDirectoryPickerIntent() = fileStorage.openFlashDropDirectoryPicker()

    fun disconnect() {
        transferJob?.cancel()
        transferJob = null
        WebRtcTransferSession.clear()
    }

    override fun onCleared() {
        disconnect()
    }
}
