package com.column.flashdrop.feature.send.qrconnect

import android.Manifest
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.column.flashdrop.ui.components.AppTopBar
import com.column.flashdrop.ui.components.FlashDropButton
import com.column.flashdrop.ui.components.ButtonVariant
import com.column.flashdrop.ui.theme.FlashDropTheme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun QrConnectScreen(
    onBack: () -> Unit,
    onConnected: (wsUrl: String, peerName: String) -> Unit,
    viewModel: QrConnectViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val colors = FlashDropTheme.colors

    var hasCameraPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) { permissionLauncher.launch(Manifest.permission.CAMERA) }

    LaunchedEffect(state.phase) {
        if (state.phase == ConnectPhase.P2P_CONNECTED) {
            viewModel.disconnectForHandoff()
            kotlinx.coroutines.delay(300)
            onConnected(state.parsedUri?.wsUrl ?: "", state.peerName)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(top = 52.dp),
    ) {
        AppTopBar(
            title = "QR Connect",
            onBack = { viewModel.resetScanner(); onBack() },
        )

        when (state.phase) {
            ConnectPhase.SCANNING -> ScanningContent(
                hasCameraPermission = hasCameraPermission,
                onQrDetected = { viewModel.onQrScanned(it) },
            )
            ConnectPhase.CONNECTING_WS -> PhaseIndicator(
                icon = "📡", title = "Connecting…",
                subtitle = "WEBSOCKET → ${state.parsedUri?.host ?: ""}:${state.parsedUri?.port ?: ""}",
                accentColor = colors.brand,
            )
            ConnectPhase.HELLO_SENT -> PhaseIndicator(
                icon = "👋", title = "Hello sent",
                subtitle = "WAITING FOR PEER…",
                accentColor = colors.brand,
            )
            ConnectPhase.EXCHANGING_SDP -> PhaseIndicator(
                icon = "🔗", title = "Exchanging SDP",
                subtitle = "PEER: ${state.peerName}  ·  WEBRTC NEGOTIATION",
                accentColor = colors.signal,
            )
            ConnectPhase.P2P_CONNECTED -> ConnectedContent(state)
            ConnectPhase.ERROR -> ErrorContent(
                message = state.errorMessage ?: "Unknown error",
                onRetry = { viewModel.resetScanner() },
            )
        }
    }
}

@Composable
private fun ScanningContent(
    hasCameraPermission: Boolean,
    onQrDetected: (String) -> Unit,
) {
    val colors = FlashDropTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Scan to connect",
            style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic),
            color = colors.ink,
        )
        Text(
            text = "SCAN FLASHDROP QR FROM WEB PAGE",
            style = FlashDropTheme.typography.monoSm,
            color = colors.inkMute,
        )
        Spacer(Modifier.height(24.dp))

        if (hasCameraPermission) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                CameraPreviewWithQrScanner(onQrDetected = onQrDetected)
                Box(Modifier.matchParentSize()) {
                    val cs = 32.dp
                    val cw = 3.dp
                    val cc = colors.brand
                    val s = RoundedCornerShape(6.dp)
                    Box(Modifier.align(Alignment.TopStart).padding(16.dp).size(cs).border(cw, cc, s))
                    Box(Modifier.align(Alignment.TopEnd).padding(16.dp).size(cs).border(cw, cc, s))
                    Box(Modifier.align(Alignment.BottomStart).padding(16.dp).size(cs).border(cw, cc, s))
                    Box(Modifier.align(Alignment.BottomEnd).padding(16.dp).size(cs).border(cw, cc, s))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("Camera permission required", style = FlashDropTheme.typography.bodySm, color = colors.inkMute)
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = "QR 格式: flashdrop://connect?host=...&port=...&ws=...",
            style = FlashDropTheme.typography.monoXs,
            color = colors.inkFaint,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PhaseIndicator(
    icon: String,
    title: String,
    subtitle: String,
    accentColor: androidx.compose.ui.graphics.Color,
) {
    val colors = FlashDropTheme.colors
    val pulse = rememberInfiniteTransition(label = "phase")
    val alpha by pulse.animateFloat(1f, 0.3f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.15f))
                .border(1.dp, accentColor.copy(alpha = alpha), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, style = FlashDropTheme.typography.displaySm)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic), color = colors.ink)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, style = FlashDropTheme.typography.monoSm, color = colors.inkMute, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ConnectedContent(state: QrConnectUiState) {
    val colors = FlashDropTheme.colors

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(colors.signalSoft)
                .border(1.dp, colors.signal, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("✓", style = FlashDropTheme.typography.displayLg.copy(fontWeight = FontWeight.ExtraLight), color = colors.signal)
        }
        Spacer(Modifier.height(24.dp))
        Text("P2P Connected", style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic), color = colors.signal)
        Spacer(Modifier.height(8.dp))
        Text(state.peerName, style = FlashDropTheme.typography.bodyLg.copy(fontWeight = FontWeight.Medium), color = colors.ink)
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfoChip("CHANNEL", state.dataChannelLabel.ifEmpty { "flashdrop" })
            Spacer(Modifier.width(24.dp))
            InfoChip("HOST", state.parsedUri?.host ?: "—")
            Spacer(Modifier.width(24.dp))
            InfoChip("MSGS", "${state.messagesReceived}")
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String) {
    val colors = FlashDropTheme.colors
    Column {
        Text(label, style = FlashDropTheme.typography.monoXs, color = colors.inkMute)
        Text(value, style = FlashDropTheme.typography.monoMd, color = colors.ink)
    }
}

@Composable
private fun ErrorContent(message: String, onRetry: () -> Unit) {
    val colors = FlashDropTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = FlashDropTheme.spacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(80.dp).clip(CircleShape)
                .background(colors.dangerSoft).border(1.dp, colors.danger, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("!", style = FlashDropTheme.typography.displaySm, color = colors.danger) }
        Spacer(Modifier.height(20.dp))
        Text("Connection failed", style = FlashDropTheme.typography.displaySm.copy(fontStyle = FontStyle.Italic), color = colors.danger)
        Spacer(Modifier.height(8.dp))
        Text(message, style = FlashDropTheme.typography.bodySm, color = colors.inkMute, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        FlashDropButton(text = "Retry", onClick = onRetry, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreviewWithQrScanner(onQrDetected: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var lastDetectedValue by remember { mutableStateOf("") }

    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val scanner = BarcodeScanning.getClient()
                val imageAnalysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(executor) { imageProxy ->
                            processImage(imageProxy, scanner) { value ->
                                if (value != lastDetectedValue) {
                                    lastDetectedValue = value
                                    onQrDetected(value)
                                }
                            }
                        }
                    }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalysis)
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
    )
}

@OptIn(ExperimentalGetImage::class)
private fun processImage(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    onDetected: (String) -> Unit,
) {
    val mediaImage = imageProxy.image ?: run { imageProxy.close(); return }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            for (bc in barcodes) {
                val value = bc.rawValue ?: continue
                val isQr = bc.format == Barcode.FORMAT_QR_CODE
                val isDeepLink = value.startsWith("flashdrop://")
                if (isQr || isDeepLink) {
                    android.util.Log.d("QrScanner", "Detected: $value")
                    onDetected(value)
                    break
                }
            }
        }
        .addOnCompleteListener { imageProxy.close() }
}
