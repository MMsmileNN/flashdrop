package com.column.flashdrop.feature.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.theme.FlashDropTheme
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    viewModel: SplashViewModel = viewModel(),
) {
    val finished by viewModel.finished.collectAsState()
    val colors = FlashDropTheme.colors

    val logoScale = remember { Animatable(0.6f) }
    val textAlpha = remember { Animatable(0f) }
    val tagAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoScale.animateTo(1f, tween(800))
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(300)
        textAlpha.animateTo(1f, tween(600))
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(600)
        tagAlpha.animateTo(1f, tween(600))
    }
    LaunchedEffect(finished) {
        if (finished) onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(colors.brand.copy(alpha = 0.3f), colors.bg),
                    center = Offset(0.5f, 0.3f),
                    radius = 800f,
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .scale(logoScale.value)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.linearGradient(listOf(colors.brand, colors.signal))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(colors.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "FD",
                        style = FlashDropTheme.typography.displayLg.copy(
                            fontStyle = FontStyle.Italic,
                            brush = Brush.linearGradient(listOf(colors.brand, colors.signal)),
                        ),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "FlashDrop",
                style = FlashDropTheme.typography.displayMd.copy(fontStyle = FontStyle.Italic),
                color = colors.ink,
                modifier = Modifier.alpha(textAlpha.value),
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "SEND ANYWHERE · v1.0.0",
                style = FlashDropTheme.typography.monoMd,
                color = colors.inkMute,
                modifier = Modifier.alpha(tagAlpha.value),
            )
        }
    }
}
