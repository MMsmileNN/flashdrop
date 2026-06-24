package com.column.flashdrop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun DeviceChip(
    device: Device,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = FlashDropTheme.colors
    val bg = if (device.isOnline) colors.signal.copy(alpha = 0.05f) else colors.surface2
    val borderColor = if (device.isOnline) colors.signalSoft else colors.line

    Column(
        modifier = modifier
            .width(80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = device.platform.name.take(3),
            style = FlashDropTheme.typography.monoXs,
            color = if (device.isOnline) colors.signal else colors.inkMute,
        )
        Text(
            text = device.name,
            style = FlashDropTheme.typography.bodyXs.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            ),
            color = colors.ink,
        )
    }
}
