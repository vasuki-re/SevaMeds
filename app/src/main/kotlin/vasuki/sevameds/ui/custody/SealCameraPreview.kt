package vasuki.sevameds.ui.custody

import android.net.Uri
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executors
import vasuki.sevameds.R
import vasuki.sevameds.ml.ParsedSealResult
import vasuki.sevameds.ml.SealNumberParser
import vasuki.sevameds.ml.SealScannerEngine
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.model.SealCaptureMethod
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens
import vasuki.sevameds.ui.theme.StatusTone
import vasuki.sevameds.ui.theme.colors

@Composable
fun SealCameraScannerDialog(
    checkpoint: CustodyCheckpoint,
    expectedSealCode: String?,
    createFileAndUri: () -> Pair<File, Uri>,
    onCaptured: (Uri, String?, SealCaptureMethod, List<String>) -> Unit,
    onFallbackToSystemCamera: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val palette = SevaMedsThemeTokens.palette
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val scannerEngine = remember { SealScannerEngine() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var lockedResult by remember { mutableStateOf<ParsedSealResult?>(null) }
    var observedCandidate by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var lastHapticCode by remember { mutableStateOf<String?>(null) }

    val isDispatch = checkpoint == CustodyCheckpoint.DISPATCH
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    LaunchedEffect(lockedResult?.primaryCode) {
        val code = lockedResult?.primaryCode
        if (code != null && code != lastHapticCode) {
            lastHapticCode = code
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val provider = providerFuture.get()
                    boundProvider = provider
                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    val captureUseCase = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    val analysisUseCase = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    val analyzer = scannerEngine.createFrameAnalyzer(
                        onSealLocked = { result ->
                            mainExecutor.execute {
                                lockedResult = result
                            }
                        },
                        onCandidateObserved = { candidate ->
                            mainExecutor.execute {
                                observedCandidate = candidate
                            }
                        }
                    )
                    analysisUseCase.setAnalyzer(analysisExecutor, analyzer)
                    provider.unbindAll()
                    val boundCamera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        captureUseCase,
                        analysisUseCase
                    )
                    camera = boundCamera
                    imageCapture = captureUseCase
                }.onFailure { error ->
                    cameraError = error.message ?: "Unable to start live scanner on this device"
                }
            },
            mainExecutor
        )

        onDispose {
            runCatching { boundProvider?.unbindAll() }
            scannerEngine.close()
            analysisExecutor.shutdown()
        }
    }

    val isReceiptMatch = !isDispatch &&
        !expectedSealCode.isNullOrBlank() &&
        lockedResult != null &&
        SealNumberParser.matchesSeal(expectedSealCode, lockedResult!!.primaryCode)

    val isReceiptMismatch = !isDispatch &&
        !expectedSealCode.isNullOrBlank() &&
        lockedResult != null &&
        !SealNumberParser.matchesSeal(expectedSealCode, lockedResult!!.primaryCode)

    val reticleColor = when {
        isReceiptMatch -> palette.verified
        isReceiptMismatch -> MaterialTheme.colorScheme.error
        lockedResult != null -> palette.verified
        else -> accent
    }

    Dialog(
        onDismissRequest = { if (!isCapturing) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (cameraError == null) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            }

            ScannerReticleOverlay(
                reticleColor = reticleColor,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                enabled = !isCapturing,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = "Close scanner",
                                    tint = Color.White
                                )
                            }
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = if (isDispatch) "Scan dispatch seal" else "Scan arrival seal",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }

                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            IconButton(
                                onClick = {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    camera?.cameraControl?.enableTorch(next)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (torchEnabled) R.drawable.ic_flash_on else R.drawable.ic_flash_off
                                    ),
                                    contentDescription = if (torchEnabled) "Turn off flash" else "Turn on flash",
                                    tint = if (torchEnabled) palette.warning else Color.White
                                )
                            }
                        }
                    }

                    if (!isDispatch && !expectedSealCode.isNullOrBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.82f),
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Expected seal: $expectedSealCode",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (cameraError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_warning),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = cameraError ?: "Camera unavailable",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = onFallbackToSystemCamera,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text("Use system camera instead")
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val statusTone = when {
                        isReceiptMismatch -> StatusTone.Error
                        lockedResult != null -> StatusTone.Verified
                        else -> StatusTone.Primary
                    }
                    val statusColors = statusTone.colors()
                    val statusBackground = if (lockedResult == null && !isReceiptMismatch) {
                        MaterialTheme.colorScheme.inverseSurface
                    } else {
                        statusColors.container
                    }
                    val statusContent = if (lockedResult == null && !isReceiptMismatch) {
                        MaterialTheme.colorScheme.inverseOnSurface
                    } else {
                        statusColors.content
                    }

                    Surface(
                        color = statusBackground,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, statusContent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    when {
                                        isReceiptMismatch -> R.drawable.ic_warning
                                        lockedResult != null -> R.drawable.ic_shield_check
                                        else -> R.drawable.ic_qr_scanner
                                    }
                                ),
                                contentDescription = null,
                                tint = statusContent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        lockedResult != null && isReceiptMatch ->
                                            "Matched: ${lockedResult!!.primaryCode}"
                                        lockedResult != null && isReceiptMismatch ->
                                            "Mismatch: ${lockedResult!!.primaryCode}"
                                        lockedResult != null ->
                                            "Detected: ${lockedResult!!.primaryCode}"
                                        observedCandidate != null ->
                                            "Reading: $observedCandidate"
                                        else ->
                                            "Align seal number or barcode inside frame"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusContent
                                )
                                Text(
                                    text = when {
                                        lockedResult != null -> lockedResult!!.method.label
                                        else -> "Point the camera at the seal number or barcode"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusContent
                                )
                            }
                            if (lockedResult != null) {
                                TextButton(
                                    onClick = {
                                        lockedResult = null
                                        observedCandidate = null
                                        lastHapticCode = null
                                    }
                                ) {
                                    Text("Clear", color = statusContent)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onFallbackToSystemCamera,
                            enabled = !isCapturing,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Text(stringResource(R.string.device_camera), color = Color.White)
                        }

                        Button(
                            onClick = {
                                val capture = imageCapture ?: return@Button
                                isCapturing = true
                                val (file, uri) = createFileAndUri()
                                val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                                capture.takePicture(
                                    outputOptions,
                                    mainExecutor,
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            isCapturing = false
                                            onCaptured(
                                                uri,
                                                lockedResult?.primaryCode,
                                                lockedResult?.method ?: SealCaptureMethod.MLKIT_LIVE_OCR,
                                                lockedResult?.candidates.orEmpty()
                                            )
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            isCapturing = false
                                            cameraError = exception.message ?: "Capture failed"
                                        }
                                    }
                                )
                            },
                            enabled = imageCapture != null && !isCapturing,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = onAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    color = onAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Capturing…")
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(onAccent, CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (lockedResult != null) {
                                        "Capture & lock seal"
                                    } else {
                                        "Capture photo"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(
    reticleColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val boxWidth = size.width * 0.78f
        val boxHeight = size.height * 0.24f
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) / 2f - size.height * 0.04f

        drawRect(color = Color.Black.copy(alpha = 0.42f))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.25f),
            topLeft = Offset(left, top),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(24f, 24f),
            style = Stroke(width = 2f)
        )

        val cornerLen = 42f
        val strokeWidth = 7f
        val right = left + boxWidth
        val bottom = top + boxHeight

        drawLine(reticleColor, Offset(left, top), Offset(left + cornerLen, top), strokeWidth, StrokeCap.Round)
        drawLine(reticleColor, Offset(left, top), Offset(left, top + cornerLen), strokeWidth, StrokeCap.Round)

        drawLine(reticleColor, Offset(right - cornerLen, top), Offset(right, top), strokeWidth, StrokeCap.Round)
        drawLine(reticleColor, Offset(right, top), Offset(right, top + cornerLen), strokeWidth, StrokeCap.Round)

        drawLine(reticleColor, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeWidth, StrokeCap.Round)
        drawLine(reticleColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeWidth, StrokeCap.Round)

        drawLine(reticleColor, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeWidth, StrokeCap.Round)
        drawLine(reticleColor, Offset(right, bottom - cornerLen), Offset(right, bottom), strokeWidth, StrokeCap.Round)
    }
}
