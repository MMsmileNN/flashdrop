package com.column.flashdrop.feature.receive

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.column.flashdrop.data.file.FileStorage
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.components.ButtonVariant
import com.column.flashdrop.ui.components.FlashDropButton
import com.column.flashdrop.ui.theme.FlashDropTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.column.flashdrop.data.transfer.IncomingRequestStatus
import com.column.flashdrop.data.transfer.IncomingTransferRequest

@Composable
fun ReceiveScreen(
    onBack: () -> Unit,
    viewModel: ReceiveViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors
    val context = LocalContext.current
    val fileStorage = remember(context) { FileStorage(context) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.brand.copy(alpha = 0.22f), colors.bg),
                    center = Offset(0.5f, 0.35f),
                    radius = 600f,
                )
            ),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 52.dp)
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 118.dp),
        ) {
            item {
                AppTopBar(title = "Receive", onBack = onBack)
            }

            item {
                Spacer(Modifier.height(18.dp))
                Text("— LISTENING —", style = FlashDropTheme.typography.eyebrow, color = colors.inkMute)
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(colors.brand.copy(alpha = 0.18f), colors.signal.copy(alpha = 0.1f))))
                        .border(1.dp, colors.signal.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "TOTAL TO RECEIVE",
                        style = FlashDropTheme.typography.monoSm,
                        color = colors.inkMute,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatSize(state.receivableTotalBytes),
                        style = FlashDropTheme.typography.displayXl.copy(
                            fontStyle = FontStyle.Italic,
                            brush = Brush.linearGradient(
                                listOf(androidx.compose.ui.graphics.Color.White, colors.signal)
                            ),
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Visible as ${state.deviceName}",
                        style = FlashDropTheme.typography.bodySm,
                        color = colors.inkMute,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("INCOMING DATA", style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
                    Text(
                        "${state.receivableRequests.size} ACTIVE",
                        style = FlashDropTheme.typography.monoXs,
                        color = if (state.receivableRequests.isNotEmpty()) colors.signal else colors.inkMute,
                    )
                }
            }

            if (state.receivableRequests.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "No incoming data",
                            style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "WAITING FOR LAN TRANSFER REQUESTS",
                            style = FlashDropTheme.typography.monoXs,
                            color = colors.inkMute,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(state.receivableRequests, key = { it.sessionId }) { request ->
                    IncomingRequestCard(
                        request = request,
                        onAccept = { viewModel.accept(request.sessionId) },
                        onReject = { viewModel.reject(request.sessionId) },
                        onOpenDirectory = {
                            openFlashDropDirectory(context, fileStorage)
                        },
                    )
                }
            }

            val completedRequests = state.requests.filter {
                it.status == IncomingRequestStatus.COMPLETED && it.savedFiles.isNotEmpty()
            }
            if (completedRequests.isNotEmpty()) {
                item {
                    Text(
                        "RECEIVED FILES",
                        style = FlashDropTheme.typography.monoSm,
                        color = colors.inkMute,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                items(completedRequests, key = { "done-${it.sessionId}" }) { request ->
                    IncomingRequestCard(
                        request = request,
                        onAccept = { },
                        onReject = { },
                        onOpenDirectory = {
                            openFlashDropDirectory(context, fileStorage)
                        },
                    )
                }
            }
        }

        FlashDropButton(
            text = "Stop receiving",
            onClick = onBack,
            variant = ButtonVariant.GHOST,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal)
                .padding(bottom = 24.dp),
        )
    }
}

@Composable
private fun IncomingRequestCard(
    request: IncomingTransferRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onOpenDirectory: () -> Unit,
) {
    val colors = FlashDropTheme.colors
    var showFiles by remember(request.sessionId, request.savedFiles.size) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = request.peerName.ifBlank { "Unknown device" },
                    style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                    color = colors.ink,
                )
                Text(
                    text = "${request.files.size} FILES · ${formatSize(request.totalBytes)} · ${request.packageType.name}",
                    style = FlashDropTheme.typography.monoXs,
                    color = colors.inkMute,
                )
            }
            Text(
                text = request.status.name,
                style = FlashDropTheme.typography.monoXs,
                color = when (request.status) {
                    IncomingRequestStatus.PENDING -> colors.warn
                    IncomingRequestStatus.TRANSFERRING, IncomingRequestStatus.ACCEPTED -> colors.signal
                    IncomingRequestStatus.COMPLETED -> colors.signal
                    IncomingRequestStatus.REJECTED, IncomingRequestStatus.FAILED -> colors.danger
                    IncomingRequestStatus.PAUSED -> colors.warn
                },
            )
        }

        if (request.status == IncomingRequestStatus.TRANSFERRING || request.status == IncomingRequestStatus.COMPLETED) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.line),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(request.progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.signal),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "FILES TO RECEIVE",
            style = FlashDropTheme.typography.monoXs,
            color = colors.inkMute,
        )
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            request.files.forEach { file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                        Text(
                            text = file.mime,
                            style = FlashDropTheme.typography.monoXs,
                            color = colors.inkMute,
                        )
                    }
                    Text(
                        text = formatSize(file.size),
                        style = FlashDropTheme.typography.monoXs.copy(fontWeight = FontWeight.Medium),
                        color = colors.signal,
                    )
                }
            }
        }

        if (request.status == IncomingRequestStatus.PENDING) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlashDropButton(
                    text = "Accept",
                    onClick = onAccept,
                    modifier = Modifier.weight(1f),
                )
                FlashDropButton(
                    text = "Reject",
                    onClick = onReject,
                    variant = ButtonVariant.GHOST,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (request.status == IncomingRequestStatus.COMPLETED && request.savedFiles.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlashDropButton(
                text = if (showFiles) "Hide files" else "View files",
                onClick = { showFiles = !showFiles },
                variant = ButtonVariant.GHOST,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (showFiles) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                request.savedFiles.forEach { file ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenDirectory)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = file.name,
                            style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${formatSize(file.sizeBytes)} · ${file.mimeType}",
                            style = FlashDropTheme.typography.monoXs,
                            color = colors.inkMute,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = file.path,
                            style = FlashDropTheme.typography.monoXs,
                            color = colors.signal,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "OPEN FOLDER",
                            style = FlashDropTheme.typography.monoXs.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink,
                        )
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private fun openFlashDropDirectory(context: android.content.Context, fileStorage: FileStorage) {
    try {
        context.startActivity(fileStorage.openFlashDropDirectory())
    } catch (_: Exception) {
        try {
            context.startActivity(fileStorage.openFlashDropDirectoryPicker())
        } catch (_: Exception) {
        }
    }
}
