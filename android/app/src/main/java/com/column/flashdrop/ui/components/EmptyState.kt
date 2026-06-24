package com.column.flashdrop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.theme.FlashDropTheme

enum class EdgeSemantic { NEUTRAL, WARN, ALERT }

@Composable
fun EmptyState(
    icon: String,
    eyebrow: String,
    title: String,
    titleEmphasis: String,
    description: String,
    semantic: EdgeSemantic = EdgeSemantic.NEUTRAL,
    modifier: Modifier = Modifier,
    checklist: List<String> = emptyList(),
    checklistTitle: String = "",
    actions: @Composable () -> Unit = {},
) {
    val colors = FlashDropTheme.colors
    val (iconBg, accentColor) = when (semantic) {
        EdgeSemantic.NEUTRAL -> colors.surface2 to colors.inkMute
        EdgeSemantic.WARN -> colors.warnSoft to colors.warn
        EdgeSemantic.ALERT -> colors.dangerSoft to colors.danger
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(30.dp))

        Box(
            modifier = Modifier.size(130.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(130.dp)
                    .border(1.dp, colors.line, CircleShape)
            )
            Box(
                Modifier
                    .size(108.dp)
                    .border(1.dp, colors.line.copy(alpha = 0.5f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = icon, style = FlashDropTheme.typography.displaySm)
            }
        }

        Spacer(Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (semantic == EdgeSemantic.NEUTRAL) colors.surface2 else iconBg)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                text = eyebrow,
                style = FlashDropTheme.typography.monoXs,
                color = accentColor,
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = title.replace(titleEmphasis, ""),
            style = FlashDropTheme.typography.displaySm,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = description,
            style = FlashDropTheme.typography.bodySm,
            color = colors.inkMute,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp),
        )

        if (checklist.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlashDropTheme.spacing.screenHorizontal)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (checklistTitle.isNotEmpty()) {
                    Text(
                        text = checklistTitle,
                        style = FlashDropTheme.typography.monoXs,
                        color = colors.inkMute,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                checklist.forEachIndexed { i, item ->
                    Text(
                        text = "${i + 1}.  $item",
                        style = FlashDropTheme.typography.bodyXs,
                        color = colors.inkMute,
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        actions()
    }
}
