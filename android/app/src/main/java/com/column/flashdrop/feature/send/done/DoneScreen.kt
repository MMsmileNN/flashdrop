package com.column.flashdrop.feature.send.done

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.components.ButtonVariant
import com.column.flashdrop.ui.components.FlashDropButton
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun DoneScreen(
    onHome: () -> Unit,
    onSendMore: () -> Unit,
) {
    val colors = FlashDropTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.signal.copy(alpha = 0.18f), colors.bg),
                    center = Offset(0.5f, 0.35f),
                    radius = 600f,
                )
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(132.dp))

            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(colors.signalSoft)
                    .border(1.dp, colors.signal, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "✓",
                    style = FlashDropTheme.typography.displayXl.copy(fontWeight = FontWeight.ExtraLight),
                    color = colors.signal,
                )
            }

            Spacer(Modifier.height(30.dp))

            Text(
                text = "Delivered.",
                style = FlashDropTheme.typography.displayMd.copy(fontStyle = FontStyle.Italic),
                color = colors.signal,
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "3 FILES · 574.6 MB · ENCRYPTED",
                style = FlashDropTheme.typography.monoSm,
                color = colors.inkMute,
            )

            Spacer(Modifier.height(28.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard("43s", "DURATION", Modifier.weight(1f))
                StatCard("11.8M", "AVG MB/s", Modifier.weight(1f))
                StatCard("0", "RESENDS", Modifier.weight(1f))
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal)
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlashDropButton(
                text = "Home",
                onClick = onHome,
                variant = ButtonVariant.GHOST,
                modifier = Modifier.weight(1f),
            )
            FlashDropButton(
                text = "Send more",
                onClick = onSendMore,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = FlashDropTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = FlashDropTheme.typography.displayXs.copy(fontStyle = FontStyle.Italic),
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = FlashDropTheme.typography.monoXs,
            color = colors.inkMute,
            textAlign = TextAlign.Center,
        )
    }
}
