package vasuki.sevameds.ui.custody

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import vasuki.sevameds.R
import vasuki.sevameds.ml.SealNumberParser
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.model.SealCaptureMethod
import vasuki.sevameds.model.SealComparisonOutcome
import vasuki.sevameds.ui.supply.CaptureSheetUiState
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens
import vasuki.sevameds.ui.theme.StatusTone
import vasuki.sevameds.ui.theme.colors
import vasuki.sevameds.ui.theme.CardTitleStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureSheet(
    state: CaptureSheetUiState,
    createDestinationUri: (String, CustodyCheckpoint) -> Uri,
    createCameraFileAndUri: (String, CustodyCheckpoint) -> Pair<File, Uri>,
    loadBitmap: suspend (String?) -> Bitmap?,
    onLiveScannerCaptured: (Uri, String?, SealCaptureMethod, List<String>) -> Unit,
    onPhotoResult: (Uri?, Boolean) -> Unit,
    onCameraLaunchFailed: (String) -> Unit,
    onSelectSealCandidate: (String) -> Unit,
    onManualSealChanged: (String) -> Unit,
    onMatchesDispatchChanged: (Boolean) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = SevaMedsThemeTokens.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var showOptionalNotes by rememberSaveable(state.order.id, state.checkpoint) { mutableStateOf(false) }
    var showLiveScanner by rememberSaveable(state.order.id, state.checkpoint) { mutableStateOf(false) }
    var showManualSealInput by rememberSaveable(state.order.id, state.checkpoint) { mutableStateOf(false) }
    var cameraPermissionDenied by rememberSaveable { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val pendingUri = pendingCaptureUriString?.let(Uri::parse)
        pendingCaptureUriString = null
        onPhotoResult(pendingUri, success)
    }

    fun launchSystemCamera() {
        val uri = createDestinationUri(state.order.id, state.checkpoint)
        pendingCaptureUriString = uri.toString()
        try {
            takePictureLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCaptureUriString = null
            onPhotoResult(uri, false)
            onCameraLaunchFailed("No camera app available on this device.")
        }
    }

    val requestCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPermissionDenied = false
            showLiveScanner = true
        } else {
            cameraPermissionDenied = true
        }
    }

    fun openScannerOrRequestPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            cameraPermissionDenied = false
            showLiveScanner = true
        } else {
            requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val previewBitmap by produceState<Bitmap?>(initialValue = null, key1 = state.capturedPhotoUri) {
        value = loadBitmap(state.capturedPhotoUri)
    }

    val dispatchRefBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = state.order.dispatchProof?.photoUri
    ) {
        value = loadBitmap(state.order.dispatchProof?.photoUri)
    }

    val isDispatch = state.checkpoint == CustodyCheckpoint.DISPATCH
    val expectedSeal = state.order.dispatchProof?.sealCode.orEmpty()
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    if (showLiveScanner) {
        SealCameraScannerDialog(
            checkpoint = state.checkpoint,
            expectedSealCode = if (isDispatch) null else expectedSeal,
            createFileAndUri = { createCameraFileAndUri(state.order.id, state.checkpoint) },
            onCaptured = { uri, code, method, candidates ->
                showLiveScanner = false
                onLiveScannerCaptured(uri, code, method, candidates)
            },
            onFallbackToSystemCamera = {
                showLiveScanner = false
                launchSystemCamera()
            },
            onDismiss = { showLiveScanner = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isDispatch) stringResource(R.string.capture_dispatch_title) else stringResource(R.string.capture_delivery_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isDispatch) {
                        "Scan the carton seal and capture a clear dispatch photo."
                    } else {
                        "Scan the arriving parcel seal to verify against dispatch automatically."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isDispatch && dispatchRefBitmap != null) {
                        Image(
                            bitmap = dispatchRefBitmap!!.asImageBitmap(),
                            contentDescription = "Manufacturer dispatch photo reference",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${state.order.medicine} · ${state.order.quantity} packs",
                            style = CardTitleStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.order.batchCode} · Exp ${state.order.expiry}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isDispatch && expectedSeal.isNotBlank()) {
                            Text(
                                text = "Expected seal: $expectedSeal",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clickable(
                            enabled = !state.isHashingPhoto && !state.isScanningPhoto && !state.isSubmitting
                        ) {
                            openScannerOrRequestPermission()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        state.isHashingPhoto || state.isScanningPhoto -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = accent)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (state.isScanningPhoto) {
                                        "Reading seal number…"
                                    } else {
                                        "Securing live photo…"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        previewBitmap != null -> {
                            Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = "Captured medicine proof photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(196.dp)
                                    .clip(MaterialTheme.shapes.large)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_qr_scanner),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Rescan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Surface(
                                    color = accent.copy(alpha = 0.12f),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_qr_scanner),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Tap to scan seal & capture",
                                    style = CardTitleStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.scan_seal_instruction),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (cameraPermissionDenied) {
                val warningColors = StatusTone.Warning.colors()
                Surface(
                    color = warningColors.container,
                    contentColor = warningColors.content,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Camera permission denied for live scanner",
                                style = MaterialTheme.typography.labelMedium,
                                color = warningColors.content
                            )
                            Text(
                                text = stringResource(R.string.camera_fallback_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = warningColors.content.copy(alpha = 0.88f)
                            )
                        }
                        OutlinedButton(
                            onClick = { launchSystemCamera() },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.device_camera))
                        }
                    }
                }
            }

            if (state.capturedSha256 != null) {
                SealResultCard(
                    checkpoint = state.checkpoint,
                    scannedSealCode = state.scannedSealCode,
                    expectedSealCode = expectedSeal,
                    scanMethod = state.scanMethod,
                    sealComparison = state.sealComparison,
                    hasNearOcrAmbiguity = state.hasNearOcrAmbiguity,
                    candidates = state.sealCandidates,
                    onSelectCandidate = onSelectSealCandidate,
                    onRescan = { openScannerOrRequestPermission() },
                    onToggleManualEdit = { showManualSealInput = !showManualSealInput }
                )

                val forceManualInput = showManualSealInput ||
                    (isDispatch && state.scannedSealCode.isNullOrBlank())

                if (forceManualInput) {
                    OutlinedTextField(
                        value = state.scannedSealCode.orEmpty(),
                        onValueChange = onManualSealChanged,
                        label = { Text("Seal number (4–24 characters)") },
                        placeholder = { Text("e.g. SEAL-KVR-4091") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!isDispatch && state.capturedSha256 != null) {
                val scannedMatches = SealNumberParser.matchesSeal(
                    expectedSeal,
                    state.scannedSealCode.orEmpty()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReceiptVerdictOption(
                        label = "Sealed & matches",
                        selected = state.matchesDispatch,
                        enabled = scannedMatches,
                        accent = palette.verified,
                        onClick = { onMatchesDispatchChanged(true) },
                        modifier = Modifier.weight(1f)
                    )
                    ReceiptVerdictOption(
                        label = "Report issue",
                        selected = !state.matchesDispatch,
                        enabled = true,
                        accent = MaterialTheme.colorScheme.error,
                        onClick = { onMatchesDispatchChanged(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val needsNotes = !isDispatch && state.capturedSha256 != null && !state.matchesDispatch
            if (needsNotes || showOptionalNotes) {
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotesChanged,
                    label = {
                        Text(
                            if (needsNotes) {
                                "Describe mismatch or damaged seal (required)"
                            } else {
                                "Inspection note (optional)"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                TextButton(
                    onClick = { showOptionalNotes = true },
                    modifier = Modifier
                        .align(Alignment.Start)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Add optional note", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            state.errorMessage?.let { error ->
                val errorColors = StatusTone.Error.colors()
                Surface(
                    color = errorColors.container,
                    contentColor = errorColors.content,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_warning),
                            contentDescription = null,
                            tint = errorColors.content,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = errorColors.content
                        )
                    }
                }
            }

            val dispatchValid = isDispatch && SealNumberParser.isValidSealFormat(state.scannedSealCode.orEmpty())
            val receiptValid = !isDispatch && (
                (state.matchesDispatch && SealNumberParser.matchesSeal(expectedSeal, state.scannedSealCode.orEmpty())) ||
                    (!state.matchesDispatch && state.notes.trim().length >= 4)
                )
            val canSubmit = state.capturedPhotoUri != null &&
                state.capturedSha256 != null &&
                !state.isHashingPhoto &&
                !state.isScanningPhoto &&
                !state.isSubmitting &&
                (dispatchValid || receiptValid)

            Button(
                onClick = onSubmit,
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isDispatch && !state.matchesDispatch) {
                        MaterialTheme.colorScheme.error
                    } else {
                        accent
                    },
                    contentColor = if (!isDispatch && !state.matchesDispatch) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        onAccent
                    }
                )
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(
                        color = onAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Uploading proof…")
                } else {
                    Text(
                        text = when {
                            isDispatch -> "Confirm & dispatch"
                            !state.matchesDispatch -> "Flag & upload proof"
                            else -> "Upload & verify receipt"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SealResultCard(
    checkpoint: CustodyCheckpoint,
    scannedSealCode: String?,
    expectedSealCode: String,
    scanMethod: SealCaptureMethod,
    sealComparison: SealComparisonOutcome?,
    hasNearOcrAmbiguity: Boolean,
    candidates: List<String>,
    onSelectCandidate: (String) -> Unit,
    onRescan: () -> Unit,
    onToggleManualEdit: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val isDispatch = checkpoint == CustodyCheckpoint.DISPATCH

    val statusColor = when {
        isDispatch && !scannedSealCode.isNullOrBlank() -> palette.verified
        isDispatch -> palette.warning
        sealComparison == SealComparisonOutcome.MATCHED -> palette.verified
        sealComparison == SealComparisonOutcome.MISMATCH -> MaterialTheme.colorScheme.error
        else -> palette.warning
    }
    val statusTone = when {
        sealComparison == SealComparisonOutcome.MISMATCH -> StatusTone.Error
        statusColor == palette.warning -> StatusTone.Warning
        statusColor == palette.verified -> StatusTone.Verified
        else -> StatusTone.Primary
    }
    val statusColors = statusTone.colors()

    val titleText = when {
        isDispatch && !scannedSealCode.isNullOrBlank() -> "Seal detected: $scannedSealCode"
        isDispatch -> "No seal number detected in photo"
        sealComparison == SealComparisonOutcome.MATCHED -> "Seal matched dispatch · $scannedSealCode"
        sealComparison == SealComparisonOutcome.MISMATCH -> "Mismatch: $scannedSealCode ≠ $expectedSealCode"
        else -> "Seal unreadable in photo"
    }

    val subtitleText = when {
        hasNearOcrAmbiguity -> "Characters like O/0 or I/1 look similar — rescan or edit if glared"
        isDispatch && !scannedSealCode.isNullOrBlank() -> "${scanMethod.label} · Live photo locked"
        isDispatch -> "Enter the physical seal number below or rescan closer"
        sealComparison == SealComparisonOutcome.MATCHED -> "${scanMethod.label} · Live photo locked"
        sealComparison == SealComparisonOutcome.MISMATCH -> "Rescan the seal or submit as a compliance issue"
        else -> "Rescan closer, edit manually, or report a damaged seal"
    }

    Surface(
        color = statusColors.container,
        contentColor = statusColors.content,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, statusColors.content.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(
                        if (statusColor == MaterialTheme.colorScheme.error || statusColor == palette.warning) {
                            R.drawable.ic_warning
                        } else {
                            R.drawable.ic_shield_check
                        }
                    ),
                    contentDescription = null,
                    tint = statusColors.content,
                    modifier = Modifier.size(18.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.labelLarge,
                        color = statusColors.content
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.content
                    )
                }
                TextButton(
                    onClick = onToggleManualEdit,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = "Edit seal number",
                        tint = statusColors.content,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", color = statusColors.content)
                }
            }

            if (candidates.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    candidates.forEach { candidate ->
                        val selected = candidate == scannedSealCode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCandidate(candidate) },
                            label = { Text(candidate, fontFamily = FontFamily.Monospace) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (!isDispatch && sealComparison != SealComparisonOutcome.MATCHED) {
                TextButton(
                    onClick = onRescan,
                    modifier = Modifier
                        .align(Alignment.Start)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_qr_scanner),
                        contentDescription = null,
                        tint = statusColors.content,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.rescan_seal), color = statusColors.content)
                }
            }
        }
    }
}

@Composable
private fun ReceiptVerdictOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tone = when {
        accent == SevaMedsThemeTokens.palette.verified -> StatusTone.Verified
        accent == MaterialTheme.colorScheme.error -> StatusTone.Error
        else -> StatusTone.Primary
    }
    val selectedColors = tone.colors()
    val effectiveAlpha = if (enabled) 1f else 0.45f
    Surface(
        color = if (selected && enabled) {
            selectedColors.container
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = effectiveAlpha)
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) selectedColors.content else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    selected -> selectedColors.content
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
