package com.column.flashdrop.feature.send.radar

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.theme.FlashDropTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import kotlin.math.cos
import kotlin.math.sin

private data class PinPosition(val xFraction: Float, val yFraction: Float)
private val PIN_POSITIONS = listOf(
    PinPosition(0.22f, 0.25f),
    PinPosition(0.78f, 0.28f),
    PinPosition(0.18f, 0.70f),
    PinPosition(0.80f, 0.72f),
)

@Composable
fun RadarScreen(
    onBack: () -> Unit,
    onDeviceSelected: (Device) -> Unit,
    onQrConnect: () -> Unit,
    viewModel: RadarViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {}
    val radarTransition = rememberInfiniteTransition(label = "radar")
    val pointerRotation by radarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radarPointer",
    )

    LaunchedEffect(Unit) {
        permissionLauncher.launch(discoveryPermissions())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(top = 52.dp)
            .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
    ) {
        AppTopBar(title = "Nearby", onBack = onBack)

        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(colors.signal))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "SCANNING · ${state.devices.size} DEVICES FOUND",
                style = FlashDropTheme.typography.monoSm,
                color = colors.signal,
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Pick a device.",
            style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic),
            color = colors.ink,
        )

        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .drawBehind {
                    val center = Offset(size.width / 2, size.height / 2)
                    val ringColor = colors.brand.copy(alpha = 0.42f)
                    val signalRingColor = colors.signal.copy(alpha = 0.28f)
                    listOf(0.25f, 0.45f, 0.65f).forEach { fraction ->
                        drawCircle(
                            color = ringColor,
                            radius = size.minDimension * fraction / 2,
                            center = center,
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = signalRingColor,
                        radius = size.minDimension * 0.82f / 2,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    rotate(degrees = pointerRotation, pivot = center) {
                        val radius = size.minDimension * 0.39f
                        val end = Offset(
                            x = center.x + cos(0.0).toFloat() * radius,
                            y = center.y + sin(0.0).toFloat() * radius,
                        )
                        drawLine(
                            color = colors.signal.copy(alpha = 0.9f),
                            start = center,
                            end = end,
                            strokeWidth = 2.dp.toPx(),
                        )
                        drawCircle(
                            color = colors.signal.copy(alpha = 0.95f),
                            radius = 3.5.dp.toPx(),
                            center = end,
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(colors.brand, colors.signal))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "FD",
                    style = FlashDropTheme.typography.bodyLg.copy(
                        fontFamily = com.column.flashdrop.ui.theme.InstrumentSerif,
                        fontStyle = FontStyle.Italic,
                    ),
                    color = androidx.compose.ui.graphics.Color.White,
                )
            }

            state.devices.forEachIndexed { i, device ->
                if (i < PIN_POSITIONS.size) {
                    val pos = PIN_POSITIONS[i]
                    val accent = connectionAccent(device.connectionType)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(
                                x = (pos.xFraction * 280).dp - 16.dp,
                                y = (pos.yFraction * 280).dp - 16.dp,
                            ),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable(enabled = device.isOnline) { onDeviceSelected(device) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (device.isOnline) accent.copy(alpha = 0.16f) else colors.surface2)
                                    .border(
                                        1.dp,
                                        if (device.isOnline) accent else colors.lineStrong,
                                        RoundedCornerShape(11.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    device.signalLabel.take(3),
                                    style = FlashDropTheme.typography.monoXs,
                                    color = if (device.isOnline) accent else colors.inkMute,
                                )
                            }
                            Text(
                                device.name,
                                style = FlashDropTheme.typography.monoXs,
                                color = if (device.isOnline) accent else colors.inkMute,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("QR" to "scan code", "HOT" to "hotspot", "PIN" to "enter PIN").forEach { (title, sub) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable { if (title == "QR") onQrConnect() }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(title, style = FlashDropTheme.typography.monoSm.copy(fontWeight = FontWeight.Medium), color = colors.ink)
                    Text(sub, style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
                }
            }
        }
    }
}

private fun discoveryPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        buildList {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }.toTypedArray()
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

@Composable
private fun connectionAccent(type: ConnectionType?): androidx.compose.ui.graphics.Color {
    val colors = FlashDropTheme.colors
    return when (type) {
        ConnectionType.WIFI_DIRECT -> colors.signal
        ConnectionType.BLUETOOTH -> colors.brand
        ConnectionType.HOTSPOT -> colors.warn
        ConnectionType.QR -> colors.violet
        null -> colors.inkMute
    }
}
