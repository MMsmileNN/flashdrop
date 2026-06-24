package com.column.flashdrop.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.repository.DeviceRepository
import com.column.flashdrop.data.transfer.IncomingRequestStore
import com.column.flashdrop.data.transfer.isReceivable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val userName: String = "Wilbur",
    val nearbyDevices: List<Device> = emptyList(),
    val pin: String = "4823",
    val hasReceivableData: Boolean = false,
)

class HomeViewModel : ViewModel() {

    private val deviceRepository = DeviceRepository()
    private val requestStore = IncomingRequestStore.shared

    private val baseState = MutableStateFlow(
        HomeUiState(nearbyDevices = deviceRepository.getNearbyDevices())
    )
    val uiState: StateFlow<HomeUiState> = combine(
        baseState,
        requestStore.requests,
    ) { state, requests ->
        state.copy(hasReceivableData = requests.any { it.status.isReceivable })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), baseState.value)
}
