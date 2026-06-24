package com.column.flashdrop.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class FlashDropSpacing(
    val none: Dp = 0.dp,
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 40.dp,
    val huge: Dp = 48.dp,
    val massive: Dp = 64.dp,
    val giant: Dp = 80.dp,

    val screenHorizontal: Dp = 22.dp,
    val cardPadding: Dp = 16.dp,
    val cardGap: Dp = 10.dp,
    val sectionGap: Dp = 24.dp,
)

val LocalFlashDropSpacing = staticCompositionLocalOf { FlashDropSpacing() }
