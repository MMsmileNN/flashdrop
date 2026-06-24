package com.column.flashdrop.feature.home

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.components.BottomTabBar
import com.column.flashdrop.ui.components.DeviceChip
import com.column.flashdrop.ui.navigation.MainTab
import com.column.flashdrop.ui.theme.FlashDropTheme
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun HomeScreen(
    onSendClick: () -> Unit,
    onReceiveClick: () -> Unit,
    onToolboxClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onQrScanClick: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors
    val spacing = FlashDropTheme.spacing

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.screenHorizontal)
                .padding(top = 52.dp, bottom = 120.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Hi, ${state.userName}",
                        style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic),
                        color = colors.ink,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.signal)
                        )
                        Spacer(Modifier.width(8.dp))
                        val onlineCount = state.nearbyDevices.count { it.isOnline }
                        Text(
                            text = "$onlineCount DEVICES NEARBY · READY",
                            style = FlashDropTheme.typography.monoXs,
                            color = colors.inkMute,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(
                            androidx.compose.ui.graphics.Color(0xFFFF7C5C),
                            androidx.compose.ui.graphics.Color(0xFFFFB547),
                        )))
                        .clickable(onClick = onSettingsClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = state.userName.take(1),
                        style = FlashDropTheme.typography.bodyMd.copy(
                            fontFamily = com.column.flashdrop.ui.theme.InstrumentSerif,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.05f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(listOf(colors.brand, colors.violet))
                    )
                    .clickable(onClick = onSendClick)
                    .padding(20.dp),
            ) {
                Text(
                    text = "PRIMARY ACTION",
                    style = FlashDropTheme.typography.monoSm,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f),
                )
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = "Send",
                        style = FlashDropTheme.typography.displayLg,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                    Text(
                        text = "files",
                        style = FlashDropTheme.typography.displayLg.copy(fontStyle = FontStyle.Italic),
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f))
                        .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("↗", color = androidx.compose.ui.graphics.Color.White)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SmallActionCard(
                    icon = "↓",
                    iconBg = colors.signalSoft,
                    iconColor = colors.signal,
                    title = "Receive",
                    sub = "PIN · ${state.pin}",
                    showDot = state.hasReceivableData,
                    onClick = onReceiveClick,
                    modifier = Modifier.weight(1f),
                )
                SmallActionCard(
                    icon = "⊞",
                    iconBg = colors.warnSoft,
                    iconColor = colors.warn,
                    title = "Toolbox",
                    sub = "ZIP · CONVERT",
                    onClick = onToolboxClick,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(listOf(colors.brand.copy(alpha = 0.12f), colors.signal.copy(alpha = 0.08f)))
                    )
                    .border(1.dp, colors.brand.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onQrScanClick)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.brandSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("⊞", style = FlashDropTheme.typography.bodyLg.copy(fontWeight = FontWeight.SemiBold), color = colors.brand)
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Scan to Connect Web", style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium), color = colors.ink)
                    Text("SCAN QR CODE · WEBSOCKET", style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
                }
                Text("→", style = FlashDropTheme.typography.bodyLg, color = colors.brand)
            }

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("NEARBY", style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
                    val onlineCount = state.nearbyDevices.count { it.isOnline }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.signalSoft)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text("$onlineCount ONLINE", style = FlashDropTheme.typography.monoXs, color = colors.signal)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.nearbyDevices.forEach { device ->
                        DeviceChip(device = device)
                    }
                }
            }
        }

        BottomTabBar(
            currentTab = MainTab.Home,
            onTabSelected = { tab ->
                when (tab) {
                    MainTab.Send -> onSendClick()
                    MainTab.Log -> onHistoryClick()
                    MainTab.Me -> onSettingsClick()
                    else -> {}
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun SmallActionCard(
    icon: String,
    iconBg: androidx.compose.ui.graphics.Color,
    iconColor: androidx.compose.ui.graphics.Color,
    title: String,
    sub: String,
    showDot: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlashDropTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.SemiBold), color = iconColor)
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.danger),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium), color = colors.ink)
        Spacer(Modifier.height(3.dp))
        Text(sub, style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
    }
}
