package com.column.flashdrop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.navigation.MainTab
import com.column.flashdrop.ui.theme.FlashDropTheme

@Composable
fun BottomTabBar(
    currentTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlashDropTheme.colors
    val shapes = FlashDropTheme.shapes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(shapes.tabBar)
            .background(colors.surface.copy(alpha = 0.85f))
            .border(1.dp, colors.line, shapes.tabBar)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        MainTab.entries.forEach { tab ->
            val isSelected = tab == currentTab
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = tab.icon,
                    style = FlashDropTheme.typography.bodyLg,
                    color = if (isSelected) colors.signal else colors.inkFaint,
                )
                Text(
                    text = tab.label,
                    style = FlashDropTheme.typography.monoXs,
                    color = if (isSelected) colors.signal else colors.inkFaint,
                )
            }
        }
    }
}
