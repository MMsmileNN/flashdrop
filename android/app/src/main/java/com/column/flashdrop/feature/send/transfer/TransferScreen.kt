package com.column.flashdrop.feature.send.transfer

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.column.flashdrop.data.file.SavedFile
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.components.FlashDropButton
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun TransferScreen(
    onBack: () -> Unit,
    onComplete: () -> Unit,
    viewModel: TransferViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(top = 52.dp)
            .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
    ) {
        AppTopBar(title = "Transfer", onBack = onBack)

        when (state.phase) {
            TransferPhase.CONNECTING -> WaitingContent("Connecting…", "ESTABLISHING CONNECTION")
            TransferPhase.PREPARING -> WaitingContent("Preparing…", state.speedDisplay)
            TransferPhase.WAITING -> WaitingContent("Waiting…", "WAITING FOR ${state.peerName.uppercase()} TO ACCEPT")
            TransferPhase.RECEIVING -> ReceivingContent(state)
            TransferPhase.COMPLETED -> CompletedContent(
                state = state,
                onOpenFile = { file ->
                    try { context.startActivity(viewModel.getOpenFileIntent(file)) } catch (_: Exception) {}
                },
                onOpenDirectory = {
                    try {
                        context.startActivity(viewModel.getOpenDirectoryIntent())
                    } catch (_: Exception) {
                        try { context.startActivity(viewModel.getOpenDirectoryPickerIntent()) } catch (_: Exception) {}
                    }
                },
                onHome = onComplete,
            )
            TransferPhase.ERROR -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("❌", style = FlashDropTheme.typography.displayLg)
                Spacer(Modifier.height(16.dp))
                Text(state.errorMessage ?: "Transfer failed",
                    style = FlashDropTheme.typography.bodySm, color = colors.inkMute, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                FlashDropButton("Go back", onClick = onBack, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun WaitingContent(title: String, subtitle: String) {
    val colors = FlashDropTheme.colors
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(80.dp).clip(CircleShape)
                .background(colors.brand.copy(alpha = 0.15f))
                .border(1.dp, colors.brand.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("📡", style = FlashDropTheme.typography.displaySm) }
        Spacer(Modifier.height(20.dp))
        Text(title, style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic), color = colors.ink)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, style = FlashDropTheme.typography.monoSm, color = colors.inkMute, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ReceivingContent(state: TransferUiState) {
    val colors = FlashDropTheme.colors
    val progress = state.overallProgress

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(14.dp))
        if (state.peerName.isNotEmpty()) {
                Text("PEER", style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
            Text(state.peerName, style = FlashDropTheme.typography.bodyMd.copy(fontWeight = FontWeight.Medium), color = colors.ink)
            Spacer(Modifier.height(16.dp))
        }

        Box(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(colors.brand.copy(alpha = 0.15f), colors.signal.copy(alpha = 0.1f))))
                .border(1.dp, colors.signal.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .padding(18.dp),
        ) {
            Column {
                Text("${(progress * 100).toInt()}%",
                    style = FlashDropTheme.typography.displayLg.copy(fontStyle = FontStyle.Italic), color = colors.ink)
                Spacer(Modifier.height(4.dp))
                Text("${state.files.count { it.done }}/${state.files.size} files · ${state.speedDisplay}",
                    style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.line)) {
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Brush.horizontalGradient(listOf(colors.brand, colors.signal))))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("FILES", style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            state.files.forEach { file ->
                FileProgressRow(file)
                HorizontalDivider(color = colors.line)
            }
        }
    }
}

@Composable
private fun FileProgressRow(file: ReceivingFile) {
    val colors = FlashDropTheme.colors
    val progress = if (file.totalSize > 0) file.receivedSize.toFloat() / file.totalSize else 0f

    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
            .background(if (file.done) colors.signalSoft else colors.brandSoft),
            contentAlignment = Alignment.Center) {
            Text(if (file.done) "✓" else fileIcon(file.name),
                style = FlashDropTheme.typography.monoSm.copy(fontWeight = FontWeight.Bold),
                color = if (file.done) colors.signal else colors.brand)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(file.name, style = FlashDropTheme.typography.bodyXs.copy(fontWeight = FontWeight.Medium),
                color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${formatSize(file.receivedSize)} / ${formatSize(file.totalSize)}",
                style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
        }
        Text(if (file.done) "DONE" else "${(progress * 100).toInt()}%",
            style = FlashDropTheme.typography.monoSm,
            color = if (file.done) colors.signal else colors.ink)
    }
}

@Composable
private fun CompletedContent(
    state: TransferUiState,
    onOpenFile: (SavedFile) -> Unit,
    onOpenDirectory: () -> Unit,
    onHome: () -> Unit,
) {
    val colors = FlashDropTheme.colors

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(30.dp))
        Box(Modifier.size(90.dp).clip(CircleShape).background(colors.signalSoft).border(1.dp, colors.signal, CircleShape),
            contentAlignment = Alignment.Center) {
            Text("✓", style = FlashDropTheme.typography.displayLg.copy(fontWeight = FontWeight.ExtraLight), color = colors.signal)
        }
        Spacer(Modifier.height(20.dp))
        Text("Transfer complete", style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic), color = colors.signal)
        Spacer(Modifier.height(6.dp))
        val completedCount = if (state.savedFiles.isNotEmpty()) state.savedFiles.size else state.files.size
        val completedBytes = if (state.savedFiles.isNotEmpty()) state.savedFiles.sumOf { it.sizeBytes } else state.files.sumOf { it.totalSize }
        Text("$completedCount files · ${formatSize(completedBytes)}",
            style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(colors.brandSoft)
                .border(1.dp, colors.brand.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenDirectory)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Downloads/FlashDrop", style = FlashDropTheme.typography.monoXs, color = colors.brand)
            Spacer(Modifier.width(8.dp))
            Text("OPEN →", style = FlashDropTheme.typography.monoXs.copy(fontWeight = FontWeight.Medium), color = colors.signal)
        }

        Spacer(Modifier.height(20.dp))
        Text("RECEIVED FILES", style = FlashDropTheme.typography.monoSm, color = colors.inkMute, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)).background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState()),
        ) {
            state.savedFiles.forEachIndexed { i, file ->
                Row(Modifier.fillMaxWidth().clickable { onOpenFile(file) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                        .background(fileColor(file.name, colors).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center) {
                        Text(fileIcon(file.name),
                            style = FlashDropTheme.typography.monoSm.copy(fontWeight = FontWeight.Bold),
                            color = fileColor(file.name, colors))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(file.name, style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                            color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${formatSize(file.sizeBytes)} · ${file.mimeType.substringAfter('/')}",
                            style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
                    }
                    Text("OPEN →", style = FlashDropTheme.typography.monoXs.copy(fontWeight = FontWeight.Medium), color = colors.brand)
                }
                if (i < state.savedFiles.lastIndex) HorizontalDivider(color = colors.line, modifier = Modifier.padding(horizontal = 14.dp))
            }
            if (state.savedFiles.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No files saved yet", style = FlashDropTheme.typography.bodySm, color = colors.inkMute)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        FlashDropButton("Done", onClick = onHome, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
    }
}

private fun fileIcon(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "pdf" -> "PDF"; "jpg","jpeg","png","heic","webp","gif","svg" -> "IMG"
        "mp4","mov","avi","mkv" -> "MOV"; "zip","rar","7z","tar","gz" -> "ZIP"
        "doc","docx","txt","md" -> "DOC"; "mp3","wav","aac","flac" -> "♪"
        else -> ext.uppercase().take(3).ifEmpty { "?" }
    }
}

@Composable
private fun fileColor(name: String, colors: com.column.flashdrop.ui.theme.FlashDropColors): Color {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "pdf" -> colors.danger; "jpg","jpeg","png","heic","webp","gif","svg" -> colors.signal
        "mp4","mov","avi","mkv" -> colors.brand; "zip","rar","7z" -> Color(0xFFFFB547)
        else -> colors.violet
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
