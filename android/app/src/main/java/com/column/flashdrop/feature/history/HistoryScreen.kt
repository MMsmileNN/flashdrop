package com.column.flashdrop.feature.history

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferState
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.components.BottomTabBar
import com.column.flashdrop.ui.components.EmptyState
import com.column.flashdrop.ui.navigation.MainTab
import com.column.flashdrop.ui.theme.FlashDropTheme
import androidx.lifecycle.viewmodel.compose.viewModel

private val TABS = listOf("ALL", "SENT", "RECEIVED")

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: HistoryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 52.dp, bottom = 120.dp)
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
        ) {
            AppTopBar(title = "History", onBack = onBack)

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Transfer log",
                style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic),
                color = colors.ink,
            )

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TABS.forEach { tab ->
                    val isActive = tab == state.activeTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isActive) colors.ink else colors.surface)
                            .border(1.dp, if (isActive) colors.ink else colors.line, RoundedCornerShape(999.dp))
                            .clickable { viewModel.setTab(tab) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(tab, style = FlashDropTheme.typography.monoSm, color = if (isActive) colors.bg else colors.inkMute)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (state.sessions.isEmpty()) {
                    EmptyState(
                        icon = "↔",
                        eyebrow = "NO LOGS",
                        title = "No transfers yet",
                        titleEmphasis = "transfers",
                        description = "完成一次发送或接收后，记录会保存在本机并显示在这里。",
                    )
                } else {
                    Text("RECENT TRANSFERS", style = FlashDropTheme.typography.monoSm, color = colors.inkFaint)
                    Spacer(Modifier.height(8.dp))
                }

                state.sessions.forEach { session ->
                    val arrow = if (session.direction == TransferDirection.SEND) "→" else "←"
                    val avatarColors = when (session.targetDevice.name) {
                        "小李" -> listOf(Color(0xFFFF7C5C), Color(0xFFFFB547))
                        "小王" -> listOf(colors.brand, colors.violet)
                        else -> listOf(Color(0xFF5E6A8A), Color(0xFF2D3349))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.linearGradient(avatarColors)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        session.targetDevice.name.take(1),
                                        style = FlashDropTheme.typography.bodyXs.copy(
                                            fontFamily = com.column.flashdrop.ui.theme.InstrumentSerif,
                                            fontStyle = FontStyle.Italic,
                                        ),
                                        color = Color.White,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "$arrow ${session.targetDevice.name}",
                                        style = FlashDropTheme.typography.bodySm.copy(fontWeight = FontWeight.Medium),
                                        color = colors.ink,
                                    )
                                    Text(
                                        "${session.durationSeconds}s · ${session.targetDevice.connectionType?.name ?: "—"}",
                                        style = FlashDropTheme.typography.monoXs,
                                        color = colors.inkMute,
                                    )
                                }
                            }

                            val (statusText, statusBg, statusColor) = when (session.state) {
                                TransferState.COMPLETED -> Triple("✓ DONE", colors.signalSoft, colors.signal)
                                TransferState.FAILED -> Triple("! FAIL", colors.dangerSoft, colors.danger)
                                else -> Triple("…", colors.surface2, colors.inkMute)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(statusBg)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(statusText, style = FlashDropTheme.typography.monoXs, color = statusColor)
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            session.files.forEach { file ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.surface2)
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                ) {
                                    Text(file.type.name, style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        BottomTabBar(
            currentTab = MainTab.Log,
            onTabSelected = { tab ->
                when (tab) {
                    MainTab.Home -> onHomeClick()
                    MainTab.Me -> onSettingsClick()
                    else -> {}
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
