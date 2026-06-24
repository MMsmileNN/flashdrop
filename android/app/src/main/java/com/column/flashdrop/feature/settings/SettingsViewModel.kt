package com.column.flashdrop.feature.settings

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class SettingsUiState(
    val userName: String = "Wilbur",
    val deviceInfo: String = "DEVICE · IPHONE 15 PRO · FD-A7X2",
)


class SettingsViewModel constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState
}
