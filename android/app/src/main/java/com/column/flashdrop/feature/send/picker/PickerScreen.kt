package com.column.flashdrop.feature.send.picker

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.column.flashdrop.data.file.SelectedFile
import com.column.flashdrop.data.file.SelectedFileCategory
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.theme.FlashDropTheme

private val FILTERS = listOf(
    SelectedFileCategory.ALL,
    SelectedFileCategory.PHOTOS,
    SelectedFileCategory.VIDEOS,
    SelectedFileCategory.AUDIO,
    SelectedFileCategory.DOCS,
    SelectedFileCategory.ZIP,
    SelectedFileCategory.OTHER,
)

@Composable
fun PickerScreen(
    onBack: () -> Unit,
    onNext: () -> Unit,
    viewModel: PickerViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors
    val context = LocalContext.current
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.loadFiles(context, uris)
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.loadDeviceFiles(context)
    }

    LaunchedEffect(Unit) {
        val permissions = fileReadPermissions()
        if (permissions.isEmpty()) {
            viewModel.loadDeviceFiles(context)
        } else {
            permissionLauncher.launch(permissions)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 52.dp),
        ) {
            AppTopBar(title = "Choose", onBack = onBack)

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.ink)
                        .clickable { fileLauncher.launch(arrayOf("*/*")) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Browse",
                        style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                        color = colors.bg,
                    )
                }
                Column {
                    Text(
                        text = "Local files",
                        style = FlashDropTheme.typography.displayXs.copy(fontStyle = FontStyle.Italic),
                        color = colors.ink,
                    )
                    Text(
                        text = when {
                            state.isLoading -> "READING PHONE STORAGE..."
                            state.errorMessage != null -> state.errorMessage ?: ""
                            else -> "${state.files.size} FILES FOUND"
                        },
                        style = FlashDropTheme.typography.monoXs,
                        color = if (state.errorMessage == null) colors.inkMute else colors.danger,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FILTERS.forEach { filter ->
                    val isActive = filter == state.activeFilter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isActive) colors.ink else colors.surface)
                            .border(1.dp, if (isActive) colors.ink else colors.line, RoundedCornerShape(999.dp))
                            .clickable { viewModel.setFilter(filter) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = filter.label,
                            style = FlashDropTheme.typography.monoXs,
                            color = if (isActive) colors.bg else colors.inkMute,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    ZipOptionRow(
                        enabled = state.zipBeforeSend,
                        onChange = viewModel::setZipBeforeSend,
                    )
                }

                if (state.visibleFiles.isEmpty()) {
                    item {
                        EmptyFileHint(onBrowse = { fileLauncher.launch(arrayOf("*/*")) })
                    }
                }

                items(state.visibleFiles, key = { it.id }) { file ->
                    FilePickRow(
                        file = file,
                        isSelected = state.selectedIds.contains(file.id),
                        onClick = { viewModel.toggleSelection(file.id) },
                    )
                }

                item { Spacer(Modifier.height(112.dp)) }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal)
                .padding(bottom = 24.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.lineStrong, RoundedCornerShape(18.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "${state.selectedIds.size}",
                    style = FlashDropTheme.typography.displayXs.copy(fontStyle = FontStyle.Italic),
                    color = if (state.canSend) colors.signal else colors.inkFaint,
                )
                Text(
                    text = "SELECTED · ${state.totalSizeDisplay}",
                    style = FlashDropTheme.typography.monoXs,
                    color = colors.inkMute,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (state.canSend) colors.ink else colors.surface2)
                    .clickable(enabled = state.canSend) {
                        viewModel.commitSelection()
                        onNext()
                    }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    "Send →",
                    style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                    color = if (state.canSend) colors.bg else colors.inkFaint,
                )
            }
        }
    }
}

@Composable
private fun EmptyFileHint(onBrowse: () -> Unit) {
    val colors = FlashDropTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(18.dp))
            .clickable(onClick = onBrowse)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No files visible",
            style = FlashDropTheme.typography.displayXs.copy(fontStyle = FontStyle.Italic),
            color = colors.ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "GRANT STORAGE ACCESS OR BROWSE MANUALLY",
            style = FlashDropTheme.typography.monoXs,
            color = colors.inkMute,
        )
    }
}

@Composable
private fun ZipOptionRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = FlashDropTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .clickable { onChange(!enabled) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "ZIP package",
                style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
            )
            Text(
                text = "PACK SELECTED FILES BEFORE SENDING",
                style = FlashDropTheme.typography.monoXs,
                color = colors.inkMute,
            )
        }
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

private fun fileReadPermissions(): Array<String> {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

@Composable
private fun FilePickRow(file: SelectedFile, isSelected: Boolean, onClick: () -> Unit) {
    val colors = FlashDropTheme.colors
    val accent = fileAccent(file.category)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) colors.signalSoft else colors.surface)
            .border(1.dp, if (isSelected) colors.signal else colors.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(file.category.label.take(3), style = FlashDropTheme.typography.monoXs, color = accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${file.category.label} · ${file.sizeDisplay}",
                style = FlashDropTheme.typography.monoXs,
                color = colors.inkMute,
            )
        }
        Text(
            text = if (isSelected) "✓" else "+",
            style = FlashDropTheme.typography.bodyLg.copy(fontWeight = FontWeight.SemiBold),
            color = if (isSelected) colors.signal else colors.inkFaint,
        )
    }
}

@Composable
private fun fileAccent(category: SelectedFileCategory): Color {
    val colors = FlashDropTheme.colors
    return when (category) {
        SelectedFileCategory.PHOTOS -> colors.signal
        SelectedFileCategory.VIDEOS -> colors.brand
        SelectedFileCategory.AUDIO -> colors.violet
        SelectedFileCategory.DOCS -> colors.warn
        SelectedFileCategory.ZIP -> colors.danger
        SelectedFileCategory.ALL, SelectedFileCategory.OTHER -> colors.inkMute
    }
}
