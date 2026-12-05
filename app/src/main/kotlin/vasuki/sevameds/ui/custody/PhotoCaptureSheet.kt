package vasuki.sevameds.ui.custody

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vasuki.sevameds.R
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.ui.supply.CaptureSheetUiState
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureSheet(
    state: CaptureSheetUiState,
    createDestinationUri: (String, CustodyCheckpoint) -> Uri,
    loadBitmap: suspend (String?) -> Bitmap?,
    onPhotoResult: (Uri?, Boolean) -> Unit,
    onCameraLaunchFailed: (String) -> Unit,
    onMatchesDispatchChanged: (Boolean) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var showOptionalNotes by rememberSaveable(state.order.id, state.checkpoint) { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val pendingUri = pendingCaptureUriString?.let(Uri::parse)
        pendingCaptureUriString = null
        onPhotoResult(pendingUri, success)
    }

    fun launchCamera() {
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
    val accent = if (isDispatch) palette.manufacturerAccent else palette.ngoAccent
    val onAccent = if (isDispatch) palette.onManufacturerAccent else palette.onNgoAccent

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isDispatch) "Dispatch photo lock" else "Receipt photo verification",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isDispatch) {
                        "Click a live photo of the sealed carton before pickup."
                    } else {
                        "Compare against dispatch, click a live photo, and upload."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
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
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${state.order.medicine} · ${state.order.quantity} packs",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.order.batchCode} · Exp ${state.order.expiry}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText
                        )
                        if (!isDispatch && state.order.dispatchProof != null) {
                            Text(
                                text = "Dispatched by ${state.order.dispatchProof.capturedByOrg}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.manufacturerAccent
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clickable(enabled = !state.isHashingPhoto && !state.isSubmitting) {
                            launchCamera()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        state.isHashingPhoto -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = accent)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Securing live photo…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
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
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(10.dp),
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
                                        painter = painterResource(R.drawable.ic_camera),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Retake",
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
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_camera),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier
                                            .padding(12.dp)
                                            .size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Tap to open camera",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Live capture only to prevent photo reuse",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.mutedText
                                )
                            }
                        }
                    }
                }
            }

            if (state.capturedSha256 != null) {
                Surface(
                    color = palette.verified.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shield_check),
                            contentDescription = null,
                            tint = palette.verified,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Live photo verified & tamper-locked",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.verified
                        )
                    }
                }
            }

            if (!isDispatch) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReceiptVerdictOption(
                        label = "Sealed & matches",
                        selected = state.matchesDispatch,
                        accent = palette.verified,
                        onClick = { onMatchesDispatchChanged(true) },
                        modifier = Modifier.weight(1f)
                    )
                    ReceiptVerdictOption(
                        label = "Report issue",
                        selected = !state.matchesDispatch,
                        accent = MaterialTheme.colorScheme.error,
                        onClick = { onMatchesDispatchChanged(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val needsNotes = !isDispatch && !state.matchesDispatch
            if (needsNotes || showOptionalNotes) {
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotesChanged,
                    label = {
                        Text(
                            if (needsNotes) {
                                "Describe tampering or mismatch (required)"
                            } else {
                                "Inspection note (optional)"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                TextButton(
                    onClick = { showOptionalNotes = true },
                    modifier = Modifier
                        .align(Alignment.Start)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Add optional note", color = palette.mutedText)
                }
            }

            state.errorMessage?.let { error ->
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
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
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            val canSubmit = state.capturedPhotoUri != null &&
                state.capturedSha256 != null &&
                !state.isHashingPhoto &&
                !state.isSubmitting &&
                (isDispatch || state.matchesDispatch || state.notes.trim().length >= 4)

            Button(
                onClick = onSubmit,
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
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
private fun ReceiptVerdictOption(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SevaMedsThemeTokens.palette
    Surface(
        modifier = modifier.heightIn(min = 48.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else palette.subtleDivider
        ),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
