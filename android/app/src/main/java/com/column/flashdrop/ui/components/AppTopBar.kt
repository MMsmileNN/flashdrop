package com.column.flashdrop.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (onBack != null) {
            Text(
                text = "← Back",
                style = FlashDropTheme.typography.monoMd,
                color = FlashDropTheme.colors.inkMute,
                modifier = Modifier.clickable(onClick = onBack),
            )
        } else {
            Text(text = "")
        }

        Text(
            text = title,
            style = FlashDropTheme.typography.bodyMd.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            ),
            color = FlashDropTheme.colors.ink,
        )

        if (trailing != null) {
            trailing()
        } else {
            FlashDropMiniLogo()
        }
    }
}

@Composable
private fun FlashDropMiniLogo() {
    val colors = FlashDropTheme.colors

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(colors.brand, colors.signal)))
            .border(1.dp, colors.lineStrong, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "FD",
            style = FlashDropTheme.typography.monoXs.copy(
                fontFamily = com.column.flashdrop.ui.theme.InstrumentSerif,
                fontStyle = FontStyle.Italic,
            ),
            color = androidx.compose.ui.graphics.Color.White,
        )
    }
}
