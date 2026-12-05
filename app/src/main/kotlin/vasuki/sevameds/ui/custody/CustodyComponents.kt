package vasuki.sevameds.ui.custody

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vasuki.sevameds.R
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.IntegrityStatus
import vasuki.sevameds.model.PhotoEvidence
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SupplyOrderCard(
    order: SupplyOrder,
    viewerRole: UserRole,
    loadBitmap: suspend (String?) -> Bitmap?,
    onCaptureDispatch: () -> Unit,
    onCaptureReceipt: () -> Unit,
    onInspectAudit: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val statusColor = when (order.stage) {
        CustodyStage.DISPATCH_PROOF_PENDING -> palette.warning
        CustodyStage.IN_TRANSIT_VERIFIED -> palette.manufacturerAccent
        CustodyStage.DELIVERY_VERIFIED -> palette.verified
        CustodyStage.DISPUTED -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.subtleDivider)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = order.medicine,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val partnerLine = if (viewerRole == UserRole.NGO) {
                        "${order.quantity} packs · ${order.manufacturerName}"
                    } else {
                        "${order.quantity} packs · ${order.ngoName}"
                    }
                    Text(
                        text = partnerLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${order.batchCode} · Exp ${order.expiry}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText
                    )
                }
                Spacer(Modifier.width(8.dp))
                CustodyStatusBadge(text = order.stage.label, color = statusColor)
            }

            CustodyStepIndicator(stage = order.stage)

            if (order.dispatchProof != null || order.receiptProof != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onInspectAudit)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        order.dispatchProof?.let { proof ->
                            CompactEvidenceItem(
                                label = "Dispatch",
                                status = "Locked",
                                proof = proof,
                                accent = palette.manufacturerAccent,
                                loadBitmap = loadBitmap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        order.receiptProof?.let { proof ->
                            CompactEvidenceItem(
                                label = "Receipt",
                                status = if (order.stage == CustodyStage.DISPUTED) "Flagged" else "Verified",
                                proof = proof,
                                accent = if (order.stage == CustodyStage.DISPUTED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    palette.verified
                                },
                                loadBitmap = loadBitmap,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = "Inspect audit trail",
                            tint = palette.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            when {
                viewerRole == UserRole.MANUFACTURER &&
                    order.stage == CustodyStage.DISPATCH_PROOF_PENDING -> {
                    Button(
                        onClick = onCaptureDispatch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.manufacturerAccent,
                            contentColor = palette.onManufacturerAccent
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr_scanner),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scan seal & dispatch photo", style = MaterialTheme.typography.labelLarge)
                    }
                }
                viewerRole == UserRole.NGO &&
                    order.stage == CustodyStage.IN_TRANSIT_VERIFIED -> {
                    Button(
                        onClick = onCaptureReceipt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ngoAccent,
                            contentColor = palette.onNgoAccent
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr_scanner),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scan seal & receipt photo", style = MaterialTheme.typography.labelLarge)
                    }
                }
                else -> {
                    val infoLine = when (order.stage) {
                        CustodyStage.DISPATCH_PROOF_PENDING ->
                            "Awaiting dispatch photo from ${order.manufacturerName}."
                        CustodyStage.IN_TRANSIT_VERIFIED ->
                            "In transit via ${order.courierPartner}."
                        CustodyStage.DELIVERY_VERIFIED ->
                            "Dual-photo chain of custody verified."
                        CustodyStage.DISPUTED ->
                            "Flagged by ${order.ngoName} for review."
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(
                                if (order.stage == CustodyStage.DISPUTED) {
                                    R.drawable.ic_warning
                                } else {
                                    R.drawable.ic_shield_check
                                }
                            ),
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = infoLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText,
                            modifier = Modifier.weight(1f)
                        )
                        if (order.dispatchProof != null) {
                            TextButton(
                                onClick = onInspectAudit,
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Text("Audit", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustodyStepIndicator(stage: CustodyStage) {
    val palette = SevaMedsThemeTokens.palette
    val stepTwoComplete = stage != CustodyStage.DISPATCH_PROOF_PENDING
    val stepThreeComplete = stage == CustodyStage.DELIVERY_VERIFIED
    val stepThreeFlagged = stage == CustodyStage.DISPUTED

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepNode(
            label = "Requested",
            completed = true,
            flagged = false,
            accent = palette.ngoAccent
        )
        StepConnector(
            active = stepTwoComplete,
            accent = palette.manufacturerAccent
        )
        StepNode(
            label = "Dispatched",
            completed = stepTwoComplete,
            flagged = false,
            accent = palette.manufacturerAccent
        )
        StepConnector(
            active = stepThreeComplete || stepThreeFlagged,
            accent = if (stepThreeFlagged) MaterialTheme.colorScheme.error else palette.verified
        )
        StepNode(
            label = if (stepThreeFlagged) "Flagged" else "Verified",
            completed = stepThreeComplete,
            flagged = stepThreeFlagged,
            accent = if (stepThreeFlagged) MaterialTheme.colorScheme.error else palette.verified
        )
    }
}

@Composable
private fun StepNode(
    label: String,
    completed: Boolean,
    flagged: Boolean,
    accent: Color
) {
    val palette = SevaMedsThemeTokens.palette
    val dotColor = when {
        flagged || completed -> accent
        else -> palette.subtleDivider
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (completed || flagged) MaterialTheme.colorScheme.onSurface else palette.mutedText,
            fontWeight = if (completed || flagged) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StepConnector(
    active: Boolean,
    accent: Color
) {
    val palette = SevaMedsThemeTokens.palette
    Box(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 6.dp)
            .height(2.dp)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.55f) else palette.subtleDivider)
    )
}

@Composable
private fun CompactEvidenceItem(
    label: String,
    status: String,
    proof: PhotoEvidence,
    accent: Color,
    loadBitmap: suspend (String?) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val palette = SevaMedsThemeTokens.palette
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = proof.photoUri) {
        value = loadBitmap(proof.photoUri)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "$label photo by ${proof.capturedByOrg}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield_check),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = proof.capturedByOrg,
                style = MaterialTheme.typography.labelSmall,
                color = palette.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustodyAuditSheet(
    order: SupplyOrder,
    loadBitmap: suspend (String?) -> Bitmap?,
    onDismiss: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val integrityColor = when (order.integrityStatus) {
        IntegrityStatus.CHAIN_VERIFIED -> palette.verified
        IntegrityStatus.MISMATCH_FLAGGED -> MaterialTheme.colorScheme.error
        IntegrityStatus.DISPATCH_SEALED -> palette.manufacturerAccent
        IntegrityStatus.PENDING_DISPATCH -> palette.warning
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
                    text = "Chain-of-custody audit",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${order.medicine} · ${order.batchCode} · ${order.quantity} packs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.mutedText
                )
            }

            Surface(
                color = integrityColor.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(
                            if (order.integrityStatus == IntegrityStatus.MISMATCH_FLAGGED) {
                                R.drawable.ic_warning
                            } else {
                                R.drawable.ic_shield_check
                            }
                        ),
                        contentDescription = null,
                        tint = integrityColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = order.integrityStatus.label,
                        color = integrityColor,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            order.dispatchProof?.let { proof ->
                AuditProofSection(
                    heading = "1. Manufacturer dispatch proof",
                    proof = proof,
                    accent = palette.manufacturerAccent,
                    loadBitmap = loadBitmap
                )
            }

            if (order.receiptProof != null) {
                HorizontalDivider(color = palette.subtleDivider)
                AuditProofSection(
                    heading = "2. NGO receipt proof",
                    proof = order.receiptProof,
                    accent = if (order.stage == CustodyStage.DISPUTED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        palette.verified
                    },
                    loadBitmap = loadBitmap
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "2. NGO receipt photo pending upload on delivery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    )
                }
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
            ) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun AuditProofSection(
    heading: String,
    proof: PhotoEvidence,
    accent: Color,
    loadBitmap: suspend (String?) -> Bitmap?
) {
    val palette = SevaMedsThemeTokens.palette
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = proof.photoUri) {
        value = loadBitmap(proof.photoUri)
    }
    val formattedTime = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(proof.capturedAtEpochMs))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "$heading photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        AuditDetailLine("Organisation", proof.capturedByOrg)
        AuditDetailLine("Seal number", proof.sealCode)
        AuditDetailLine("Scan method", proof.scanMethod.label)
        AuditDetailLine("Source", proof.captureSource)
        AuditDetailLine("Captured", formattedTime)
        AuditDetailLine("Condition", if (proof.sealIntact) "Sealed & matched" else "Issue flagged")
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "SHA-256  ${proof.sha256Digest}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = palette.mutedText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
        if (proof.notes.isNotBlank()) {
            AuditDetailLine("Note", proof.notes)
        }
    }
}

@Composable
private fun AuditDetailLine(label: String, value: String) {
    val palette = SevaMedsThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText,
            modifier = Modifier.width(92.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CustodyStatusBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}
