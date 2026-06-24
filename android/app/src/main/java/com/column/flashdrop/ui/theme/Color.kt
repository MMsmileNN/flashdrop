package com.column.flashdrop.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FlashDropColors(
    val void: Color = Color(0xFF06070B),
    val bg: Color = Color(0xFF0A0B11),
    val surface: Color = Color(0xFF11131C),
    val surface2: Color = Color(0xFF181B27),
    val surface3: Color = Color(0xFF20243A),

    val ink: Color = Color(0xFFF2F4FA),
    val inkMute: Color = Color(0xFF9098AE),
    val inkFaint: Color = Color(0xFF4B5169),

    val line: Color = Color(0x0FFFFFFF),
    val lineStrong: Color = Color(0x1FFFFFFF),

    val brand: Color = Color(0xFF4F7CFF),
    val brandSoft: Color = Color(0x244F7CFF),

    val signal: Color = Color(0xFF00F5A0),
    val signalSoft: Color = Color(0x2400F5A0),

    val warn: Color = Color(0xFFFFB547),
    val warnSoft: Color = Color(0x24FFB547),

    val danger: Color = Color(0xFFFF5C7C),
    val dangerSoft: Color = Color(0x24FF5C7C),

    val violet: Color = Color(0xFF8C64FF),
)

val LocalFlashDropColors = staticCompositionLocalOf { FlashDropColors() }
