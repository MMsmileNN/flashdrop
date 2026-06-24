package com.column.flashdrop.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.components.ButtonVariant
import com.column.flashdrop.ui.components.FlashDropButton
import com.column.flashdrop.ui.theme.FlashDropTheme

enum class OnboardingPage(
    val icon: String,
    val title: String,
    val emphasis: String,
    val description: String,
    val step: Int,
    val buttonText: String,
) {
    REACH(
        icon = "🌍",
        title = "Send anywhere",
        emphasis = "anywhere",
        description = "Wi-Fi Direct, Bluetooth, or QR — FlashDrop finds the fastest path between devices.",
        step = 1,
        buttonText = "Next",
    ),
    PRIVACY(
        icon = "🔒",
        title = "End-to-end private",
        emphasis = "private",
        description = "Files never touch a server. Encrypted peer-to-peer, visible only to sender and receiver.",
        step = 2,
        buttonText = "Next",
    ),
    SPEED(
        icon = "⚡",
        title = "Blazing fast",
        emphasis = "fast",
        description = "Transfer gigabytes in seconds. No cloud upload, no file size limits, no waiting.",
        step = 3,
        buttonText = "Get started",
    ),
}

@Composable
fun OnboardingScreen(
    page: OnboardingPage,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = FlashDropTheme.colors
    val accentColors = when (page) {
        OnboardingPage.REACH -> listOf(colors.brand.copy(alpha = 0.2f), colors.signal.copy(alpha = 0.15f))
        OnboardingPage.PRIVACY -> listOf(colors.signal.copy(alpha = 0.2f), colors.violet.copy(alpha = 0.15f))
        OnboardingPage.SPEED -> listOf(colors.warn.copy(alpha = 0.2f), colors.danger.copy(alpha = 0.15f))
    }
    val accentBorder = when (page) {
        OnboardingPage.REACH -> colors.brand.copy(alpha = 0.3f)
        OnboardingPage.PRIVACY -> colors.signal.copy(alpha = 0.3f)
        OnboardingPage.SPEED -> colors.warn.copy(alpha = 0.3f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(180.dp),
                contentAlignment = Alignment.Center,
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                Box(
                    Modifier
                        .size(180.dp)
                        .drawBehind {
                            drawCircle(
                                color = colors.line,
                                radius = size.minDimension / 2,
                                style = Stroke(width = 1f, pathEffect = dashEffect),
                            )
                        }
                )
                Box(
                    Modifier
                        .size(156.dp)
                        .drawBehind {
                            drawCircle(
                                color = colors.lineStrong,
                                radius = size.minDimension / 2,
                                style = Stroke(width = 1f, pathEffect = dashEffect),
                            )
                        }
                )
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(accentColors))
                        .border(1.dp, accentBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = page.icon, style = FlashDropTheme.typography.displayLg)
                }
            }

            Spacer(Modifier.height(32.dp))

            Text(
                text = "— 0${page.step} / 03 —",
                style = FlashDropTheme.typography.eyebrow,
                color = colors.inkMute,
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = page.title,
                style = FlashDropTheme.typography.displayMd.copy(fontStyle = FontStyle.Italic),
                color = colors.ink,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = page.description,
                style = FlashDropTheme.typography.bodySm,
                color = colors.inkMute,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 40.dp),
            )

            Spacer(Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { i ->
                    val isActive = i == page.step - 1
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (isActive) 20.dp else 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isActive) colors.signal else colors.inkFaint),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = FlashDropTheme.spacing.screenHorizontal)
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlashDropButton(
                text = "Skip",
                onClick = onSkip,
                variant = ButtonVariant.GHOST,
                modifier = Modifier.weight(1f),
            )
            FlashDropButton(
                text = page.buttonText,
                onClick = onNext,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
