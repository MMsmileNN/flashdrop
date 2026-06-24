package com.column.flashdrop.feature.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.theme.FlashDropTheme

private data class ToolItem(
    val num: String,
    val icon: String,
    val title: String,
    val desc: String,
    val isFeatured: Boolean = false,
)

private val TOOLS = listOf(
    ToolItem("01 / FEATURED", "⊞", "Compress to ZIP", "PASSWORD · SPLIT · PREVIEW", true),
    ToolItem("02", "⊟", "Unzip", "ZIP · RAR · 7Z"),
    ToolItem("03", "↻", "Convert", "HEIC · WEBP · MP4"),
    ToolItem("04", "◐", "Image Tools", "RESIZE · STRIP EXIF"),
    ToolItem("05", "≡", "PDF Tools", "MERGE · SPLIT"),
)

@Composable
fun ToolboxScreen(onBack: () -> Unit) {
    val colors = FlashDropTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(top = 52.dp)
            .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
    ) {
        AppTopBar(title = "Toolbox", onBack = onBack)

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Tools for files.",
            style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic),
            color = colors.ink,
        )
        Text(
            text = "PROCESS BEFORE — OR AFTER — SENDING",
            style = FlashDropTheme.typography.monoSm,
            color = colors.inkMute,
        )

        Spacer(Modifier.height(22.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TOOLS.forEach { tool ->
                item(
                    span = { GridItemSpan(if (tool.isFeatured) 2 else 1) }
                ) {
                    val shape = RoundedCornerShape(16.dp)
                    val bg = if (tool.isFeatured) {
                        Brush.linearGradient(listOf(colors.signal.copy(alpha = 0.1f), colors.surface))
                    } else {
                        Brush.linearGradient(listOf(colors.surface, colors.surface))
                    }
                    val borderColor = if (tool.isFeatured) colors.signal.copy(alpha = 0.2f) else colors.line

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!tool.isFeatured) Modifier.aspectRatio(1.1f) else Modifier)
                            .clip(shape)
                            .background(bg)
                            .border(1.dp, borderColor, shape)
                            .clickable { }
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(tool.num, style = FlashDropTheme.typography.monoSm, color = colors.inkFaint)

                        if (tool.isFeatured) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.signalSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(tool.icon, style = FlashDropTheme.typography.bodyMd.copy(fontWeight = FontWeight.SemiBold), color = colors.signal)
                                }
                                Column(modifier = Modifier.padding(start = 12.dp)) {
                                    Text(tool.title, style = FlashDropTheme.typography.bodyMd.copy(fontWeight = FontWeight.Medium), color = colors.ink)
                                    Text(tool.desc, style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
                                }
                            }
                        } else {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.surface2),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(tool.icon, style = FlashDropTheme.typography.bodyMd.copy(fontWeight = FontWeight.SemiBold), color = colors.ink)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(tool.title, style = FlashDropTheme.typography.bodyMd.copy(fontWeight = FontWeight.Medium), color = colors.ink)
                                Text(tool.desc, style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
                            }
                        }
                    }
                }
            }
        }
    }
}
