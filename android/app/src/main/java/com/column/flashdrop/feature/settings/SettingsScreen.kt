package com.column.flashdrop.feature.settings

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
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.components.BottomTabBar
import com.column.flashdrop.ui.navigation.MainTab
import com.column.flashdrop.ui.theme.FlashDropTheme
import androidx.lifecycle.viewmodel.compose.viewModel

private data class SettingRow(
    val icon: String,
    val iconBg: @Composable () -> Color,
    val label: String,
    val value: String,
)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    onHistoryClick: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 52.dp, bottom = 120.dp)
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal)
                .verticalScroll(rememberScrollState()),
        ) {
            AppTopBar(title = "Settings", onBack = onBack)

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFFF7C5C), Color(0xFFFFB547)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        state.userName.take(1),
                        style = FlashDropTheme.typography.displayXs.copy(
                            fontFamily = com.column.flashdrop.ui.theme.InstrumentSerif,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(state.userName, style = FlashDropTheme.typography.bodyLg.copy(fontWeight = FontWeight.Medium), color = colors.ink)
                    Text(state.deviceInfo, style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
                }
            }

            Spacer(Modifier.height(16.dp))

            SettingsGroup(
                label = "TRANSFER",
                items = listOf(
                    Triple("📶", "Connection", "Auto"),
                    Triple("📁", "Save location", "Files"),
                    Triple("🔔", "Notifications", "On"),
                ),
            )

            Spacer(Modifier.height(12.dp))

            SettingsGroup(
                label = "APPEARANCE",
                items = listOf(
                    Triple("🌙", "Theme", "Dark"),
                    Triple("👴", "Elder Mode", "Off"),
                ),
            )

            Spacer(Modifier.height(12.dp))

            SettingsGroup(
                label = "ABOUT",
                items = listOf(
                    Triple("ℹ️", "About FlashDrop", "v1.0.0"),
                ),
            )
        }

        BottomTabBar(
            currentTab = MainTab.Me,
            onTabSelected = { tab ->
                when (tab) {
                    MainTab.Home -> onHomeClick()
                    MainTab.Log -> onHistoryClick()
                    else -> {}
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun SettingsGroup(
    label: String,
    items: List<Triple<String, String, String>>,
) {
    val colors = FlashDropTheme.colors

    Text(
        label,
        style = FlashDropTheme.typography.monoSm,
        color = colors.inkFaint,
        modifier = Modifier.padding(bottom = 6.dp),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, colors.line, RoundedCornerShape(12.dp)),
    ) {
        items.forEachIndexed { i, (icon, label, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .clickable { }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(icon, style = FlashDropTheme.typography.bodyMd)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(label, style = FlashDropTheme.typography.bodySm, color = colors.ink)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(value, style = FlashDropTheme.typography.monoSm, color = colors.inkMute)
                    Spacer(Modifier.width(6.dp))
                    Text("›", style = FlashDropTheme.typography.bodyMd, color = colors.inkFaint)
                }
            }
            if (i < items.lastIndex) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.line)
                )
            }
        }
    }
}
