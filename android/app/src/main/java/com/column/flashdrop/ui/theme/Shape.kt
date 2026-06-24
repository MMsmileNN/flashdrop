package com.column.flashdrop.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Immutable
data class FlashDropShapes(
    val sm: Shape = RoundedCornerShape(4.dp),
    val md: Shape = RoundedCornerShape(8.dp),
    val lg: Shape = RoundedCornerShape(12.dp),
    val xl: Shape = RoundedCornerShape(16.dp),
    val xxl: Shape = RoundedCornerShape(24.dp),
    val pill: Shape = RoundedCornerShape(percent = 50),
    val bottomSheet: Shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    val tabBar: Shape = RoundedCornerShape(18.dp),
)

val LocalFlashDropShapes = staticCompositionLocalOf { FlashDropShapes() }
