package com.column.flashdrop.feature.send.radar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.repository.NearbyDeviceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RadarUiState(
    val devices: List<Device> = emptyList(),
    val isScanning: Boolean = true,
)

class RadarViewModel(application: Application) : AndroidViewModel(application) {

    private val deviceRepository = NearbyDeviceRepository(application)

    private val _uiState = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = _uiState

    init {
        viewModelScope.launch {
            deviceRepository.discoverDevices().collect { devices ->
                _uiState.update { it.copy(devices = devices) }
            }
        }
    }
}
