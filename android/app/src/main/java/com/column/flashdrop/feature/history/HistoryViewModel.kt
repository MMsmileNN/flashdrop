package com.column.flashdrop.feature.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.column.flashdrop.data.history.TransferHistoryRepository
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HistoryUiState(
    val sessions: List<TransferSession> = emptyList(),
    val activeTab: String = "ALL",
)

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val transferHistoryRepository = TransferHistoryRepository(application)
    private val activeTab = MutableStateFlow("ALL")

    val uiState: StateFlow<HistoryUiState> = combine(
        transferHistoryRepository.observeHistory(),
        activeTab,
    ) { sessions, tab ->
        HistoryUiState(
            sessions = sessions.filterByTab(tab),
            activeTab = tab,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setTab(tab: String) {
        activeTab.value = tab
    }

    private fun List<TransferSession>.filterByTab(tab: String): List<TransferSession> {
        return when (tab) {
            "SENT" -> filter { it.direction == TransferDirection.SEND }
            "RECEIVED" -> filter { it.direction == TransferDirection.RECEIVE }
            else -> this
        }
    }
}
