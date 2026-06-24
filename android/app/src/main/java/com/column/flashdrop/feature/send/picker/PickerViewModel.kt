package com.column.flashdrop.feature.send.picker

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.column.flashdrop.data.file.SelectedFile
import com.column.flashdrop.data.file.SelectedFileCategory
import com.column.flashdrop.data.file.SelectedFileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PickerUiState(
    val files: List<SelectedFile> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val activeFilter: SelectedFileCategory = SelectedFileCategory.ALL,
    val zipBeforeSend: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

val PickerUiState.visibleFiles: List<SelectedFile>
    get() = if (activeFilter == SelectedFileCategory.ALL) files else files.filter { it.category == activeFilter }

val PickerUiState.selectedFiles: List<SelectedFile>
    get() = files.filter { selectedIds.contains(it.id) }

val PickerUiState.totalSelectedBytes: Long
    get() = selectedFiles.sumOf { it.sizeBytes.coerceAtLeast(0) }

val PickerUiState.canSend: Boolean
    get() = selectedIds.isNotEmpty()

val PickerUiState.totalSizeDisplay: String
    get() = when {
        totalSelectedBytes >= 1_073_741_824 -> "%.1f GB".format(totalSelectedBytes / 1_073_741_824.0)
        totalSelectedBytes >= 1_048_576 -> "%.1f MB".format(totalSelectedBytes / 1_048_576.0)
        totalSelectedBytes >= 1024 -> "%.1f KB".format(totalSelectedBytes / 1024.0)
        else -> "$totalSelectedBytes B"
    }


class PickerViewModel constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(PickerUiState())
    val uiState: StateFlow<PickerUiState> = _uiState

    fun loadDeviceFiles(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val files = SelectedFileRepository.loadDeviceFiles(context)
                _uiState.update { state ->
                    val validIds = files.map { it.id }.toSet()
                    state.copy(
                        files = files,
                        selectedIds = state.selectedIds.intersect(validIds),
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "读取本地文件失败") }
            }
        }
    }

    fun loadFiles(context: Context, uris: List<Uri>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val pickedFiles = SelectedFileRepository.resolve(context, uris)
                _uiState.update { state ->
                    val files = (pickedFiles + state.files).distinctBy { it.id }
                    state.copy(
                        files = files,
                        selectedIds = state.selectedIds + pickedFiles.map { file -> file.id },
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "读取文件失败") }
            }
        }
    }

    fun toggleSelection(fileId: String) {
        _uiState.update { state ->
            val next = state.selectedIds.toMutableSet()
            if (next.contains(fileId)) next.remove(fileId) else next.add(fileId)
            state.copy(selectedIds = next)
        }
    }

    fun setFilter(filter: SelectedFileCategory) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun setZipBeforeSend(enabled: Boolean) {
        _uiState.update { it.copy(zipBeforeSend = enabled) }
    }

    fun commitSelection() {
        val state = _uiState.value
        SelectedFileRepository.setSelectedFiles(state.selectedFiles)
        SelectedFileRepository.setZipBeforeSend(state.zipBeforeSend)
    }
}
