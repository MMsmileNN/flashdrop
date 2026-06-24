package com.column.flashdrop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

object FlashDropTheme {
    val colors: FlashDropColors
        @Composable @ReadOnlyComposable
        get() = LocalFlashDropColors.current

    val typography: FlashDropTypography
        @Composable @ReadOnlyComposable
        get() = LocalFlashDropTypography.current

    val spacing: FlashDropSpacing
        @Composable @ReadOnlyComposable
        get() = LocalFlashDropSpacing.current

    val shapes: FlashDropShapes
        @Composable @ReadOnlyComposable
        get() = LocalFlashDropShapes.current
}

@Composable
fun FlashDropTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = FlashDropColors()
    val typography = FlashDropTypography()
    val spacing = FlashDropSpacing()
    val shapes = FlashDropShapes()

    CompositionLocalProvider(
        LocalFlashDropColors provides colors,
        LocalFlashDropTypography provides typography,
        LocalFlashDropSpacing provides spacing,
        LocalFlashDropShapes provides shapes,
        content = content,
    )
}
