package vasuki.sevameds.ui.custody

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
        CustodyStage.DELIVERY_VERIFIED -> palette.ngoAccent
        CustodyStage.DISPUTED -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = order.medicine,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    val partnerLine = if (viewerRole == UserRole.NGO) {
                        "${order.quantity} packs · From ${order.manufacturerName}"
                    } else {
                        "${order.quantity} packs · To ${order.ngoName}"
                    }
                    Text(
                        text = partnerLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                CustodyStatusBadge(text = order.stage.label, color = statusColor)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetadataChip(order.batchCode)
                MetadataChip("Exp ${order.expiry}")
            }

            CustodyStepIndicator(stage = order.stage)

            if (order.dispatchProof != null || order.receiptProof != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    order.dispatchProof?.let { proof ->
                        EvidenceMiniCard(
                            title = "Dispatch photo",
                            proof = proof,
                            accent = palette.manufacturerAccent,
                            loadBitmap = loadBitmap,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    order.receiptProof?.let { proof ->
                        EvidenceMiniCard(
                            title = "Receipt photo",
                            proof = proof,
                            accent = if (order.stage == CustodyStage.DISPUTED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                palette.ngoAccent
                            },
                            loadBitmap = loadBitmap,
                            modifier = Modifier.weight(1f)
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
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.manufacturerAccent,
                            contentColor = palette.onManufacturerAccent
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_camera),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Click dispatch photo", fontWeight = FontWeight.SemiBold)
                    }
                }
                viewerRole == UserRole.NGO &&
                    order.stage == CustodyStage.IN_TRANSIT_VERIFIED -> {
                    Button(
                        onClick = onCaptureReceipt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.ngoAccent,
                            contentColor = palette.onNgoAccent
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_camera),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Click & upload receipt photo", fontWeight = FontWeight.SemiBold)
                    }
                }
                else -> {
                    val infoLine = when (order.stage) {
                        CustodyStage.DISPATCH_PROOF_PENDING ->
                            "Waiting for ${order.manufacturerName} to click dispatch photo before pickup."
                        CustodyStage.IN_TRANSIT_VERIFIED ->
                            "Dispatch photo locked. Courier ${order.courierPartner} en route to ${order.ngoName}."
                        CustodyStage.DELIVERY_VERIFIED ->
                            "Dual-photo chain of custody verified. Zero diversion detected."
                        CustodyStage.DISPUTED ->
                            "Issue flagged by ${order.ngoName}. Compliance audit active."
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = infoLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (order.dispatchProof != null) {
                OutlinedButton(
                    onClick = onInspectAudit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.subtleDivider)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield_check),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Inspect chain-of-custody proof")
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
        StepConnector(active = stepTwoComplete, accent = palette.manufacturerAccent)
        StepNode(
            label = "Dispatch photo",
            completed = stepTwoComplete,
            flagged = false,
            accent = palette.manufacturerAccent
        )
        StepConnector(
            active = stepThreeComplete || stepThreeFlagged,
            accent = if (stepThreeFlagged) MaterialTheme.colorScheme.error else palette.ngoAccent
        )
        StepNode(
            label = if (stepThreeFlagged) "Flagged" else "Receipt photo",
            completed = stepThreeComplete,
            flagged = stepThreeFlagged,
            accent = if (stepThreeFlagged) MaterialTheme.colorScheme.error else palette.ngoAccent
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
        flagged -> MaterialTheme.colorScheme.error
        completed -> accent
        else -> palette.subtleDivider
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.height(4.dp))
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
            .padding(bottom = 16.dp)
            .height(2.dp)
            .background(if (active) accent else palette.subtleDivider)
    )
}

@Composable
private fun EvidenceMiniCard(
    title: String,
    proof: PhotoEvidence,
    accent: Color,
    loadBitmap: suspend (String?) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val palette = SevaMedsThemeTokens.palette
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = proof.photoUri) {
        value = loadBitmap(proof.photoUri)
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "$title captured by ${proof.capturedByOrg}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shield_check),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Photo locked",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (proof.sealIntact) "Verified" else "Flagged",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold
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

@Composable
fun CustodyAuditDialog(
    order: SupplyOrder,
    loadBitmap: suspend (String?) -> Bitmap?,
    onDismiss: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val integrityColor = when (order.integrityStatus) {
        IntegrityStatus.CHAIN_VERIFIED -> palette.ngoAccent
        IntegrityStatus.MISMATCH_FLAGGED -> MaterialTheme.colorScheme.error
        IntegrityStatus.DISPATCH_SEALED -> palette.manufacturerAccent
        IntegrityStatus.PENDING_DISPATCH -> palette.warning
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Chain-of-custody audit",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${order.medicine} · ${order.batchCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = integrityColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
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
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = order.integrityStatus.label,
                            color = integrityColor,
                            fontWeight = FontWeight.Bold,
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
                            palette.ngoAccent
                        },
                        loadBitmap = loadBitmap
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "2. NGO receipt photo pending upload upon physical delivery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.mutedText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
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

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = heading,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        AuditDetailLine("Organisation", proof.capturedByOrg)
        AuditDetailLine("Pack ref", proof.sealCode)
        AuditDetailLine("Source", proof.captureSource)
        AuditDetailLine("Captured", formattedTime)
        AuditDetailLine("Condition", if (proof.sealIntact) "Sealed & matched" else "Issue flagged")
        Text(
            text = "SHA-256: ${proof.sha256Digest}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = palette.mutedText
        )
        if (proof.notes.isNotBlank()) {
            Text(
                text = "Note: ${proof.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AuditDetailLine(label: String, value: String) {
    val palette = SevaMedsThemeTokens.palette
    Row(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.mutedText,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MetadataChip(text: String) {
    val palette = SevaMedsThemeTokens.palette
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedText,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CustodyStatusBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}
