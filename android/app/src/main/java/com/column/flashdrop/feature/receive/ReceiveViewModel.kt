package com.column.flashdrop.feature.receive

import android.os.Build
import androidx.lifecycle.ViewModel
import com.column.flashdrop.data.transfer.IncomingRequestStore
import com.column.flashdrop.data.transfer.IncomingTransferRequest
import com.column.flashdrop.data.transfer.isReceivable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted

data class ReceiveUiState(
    val pin: String = "4823",
    val deviceName: String = Build.MODEL,
    val isListening: Boolean = true,
    val requests: List<IncomingTransferRequest> = emptyList(),
    val receivableRequests: List<IncomingTransferRequest> = emptyList(),
    val receivableTotalBytes: Long = 0,
)

class ReceiveViewModel constructor() : ViewModel() {
    private val baseState = MutableStateFlow(ReceiveUiState())
    private val requestStore = IncomingRequestStore.shared

    val uiState: StateFlow<ReceiveUiState> = combine(
        baseState,
        requestStore.requests,
    ) { state, requests ->
        val sorted = requests.sortedByDescending { it.updatedAtMillis }
        val receivable = sorted.filter { it.status.isReceivable }
        state.copy(
            requests = sorted,
            receivableRequests = receivable,
            receivableTotalBytes = receivable.sumOf { it.totalBytes },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReceiveUiState())

    fun accept(sessionId: String) {
        requestStore.accept(sessionId)
    }

    fun reject(sessionId: String) {
        requestStore.reject(sessionId)
    }
}
