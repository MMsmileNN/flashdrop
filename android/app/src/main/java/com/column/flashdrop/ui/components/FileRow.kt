package com.column.flashdrop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.FileType
import com.column.flashdrop.data.model.TransferFile
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun FileRow(
    file: TransferFile,
    modifier: Modifier = Modifier,
) {
    val colors = FlashDropTheme.colors
    val (iconBg, iconColor) = when (file.type) {
        FileType.PDF -> colors.dangerSoft to colors.danger
        FileType.IMG -> colors.signalSoft to colors.signal
        FileType.MOV -> colors.brandSoft to colors.brand
        FileType.ZIP -> colors.warnSoft to colors.warn
        FileType.DOC -> colors.brandSoft to colors.violet
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = file.type.name,
                        style = FlashDropTheme.typography.monoXs.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        ),
                        color = iconColor,
                    )
                }

                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        text = file.name,
                        style = FlashDropTheme.typography.bodyXs.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        ),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${file.sizeDisplay} · ${file.status.name}",
                        style = FlashDropTheme.typography.monoXs,
                        color = colors.inkMute,
                    )
                }
            }

            Text(
                text = when (file.status) {
                    FileTransferStatus.DONE -> "✓"
                    FileTransferStatus.TRANSFERRING -> "${(file.progress * 100).toInt()}%"
                    else -> "—"
                },
                style = FlashDropTheme.typography.monoMd,
                color = if (file.status == FileTransferStatus.DONE) colors.signal else colors.ink,
            )
        }

        if (file.status == FileTransferStatus.TRANSFERRING) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(file.progress)
                        .height(2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.signal),
                )
            }
        }
    }
}
