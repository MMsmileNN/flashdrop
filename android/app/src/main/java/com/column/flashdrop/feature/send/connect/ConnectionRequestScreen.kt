package com.column.flashdrop.feature.send.connect

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.components.FlashDropButton
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun ConnectionRequestScreen(
    deviceName: String,
    connectionType: String,
    onBack: () -> Unit,
) {
    val colors = FlashDropTheme.colors
    val accent = when (connectionType.uppercase()) {
        "BLUETOOTH" -> colors.brand
        "HOTSPOT" -> colors.warn
        "QR" -> colors.violet
        else -> colors.signal
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(top = 52.dp)
            .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
    ) {
        AppTopBar(title = "Connect", onBack = onBack)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = connectionType.take(2).uppercase(),
                    style = FlashDropTheme.typography.displayXs.copy(
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = accent,
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "Request sent",
                style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic),
                color = colors.ink,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "$connectionType · $deviceName",
                style = FlashDropTheme.typography.monoSm,
                color = accent,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (connectionType.equals("BLUETOOTH", ignoreCase = true)) {
                    "蓝牙设备已发现。V1.1 先建立连接请求入口，大文件传输仍优先使用局域网。"
                } else {
                    "正在按当前设备类型准备连接。"
                },
                style = FlashDropTheme.typography.bodySm,
                color = colors.inkMute,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            FlashDropButton(
                text = "Back to radar",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
