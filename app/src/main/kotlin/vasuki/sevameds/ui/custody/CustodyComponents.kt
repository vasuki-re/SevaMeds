package vasuki.sevameds.ui.custody

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import vasuki.sevameds.R
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.IntegrityStatus
import vasuki.sevameds.model.PhotoEvidence
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens
import vasuki.sevameds.ui.theme.CardTitleStyle
import vasuki.sevameds.ui.theme.StatusTone
import vasuki.sevameds.ui.theme.colors

@Composable
fun SupplyOrderCard(
    order: SupplyOrder,
    viewerRole: UserRole,
    onCaptureDispatch: () -> Unit,
    onCaptureReceipt: () -> Unit,
    onInspectAudit: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val statusColor = when (order.stage) {
        CustodyStage.DISPATCH_PROOF_PENDING -> palette.warning
        CustodyStage.IN_TRANSIT_VERIFIED -> MaterialTheme.colorScheme.primary
        CustodyStage.DELIVERY_VERIFIED -> palette.verified
        CustodyStage.DISPUTED -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = order.medicine,
                        style = CardTitleStyle,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${order.batchCode} · Exp ${order.expiry}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CustodyStatusBadge(text = order.stage.label, color = statusColor)
            }

            when {
                viewerRole == UserRole.MANUFACTURER &&
                    order.stage == CustodyStage.DISPATCH_PROOF_PENDING -> {
                    Button(
                        onClick = onCaptureDispatch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr_scanner),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.capture_dispatch), style = MaterialTheme.typography.labelLarge)
                    }
                }
                viewerRole == UserRole.NGO &&
                    order.stage == CustodyStage.IN_TRANSIT_VERIFIED -> {
                    Button(
                        onClick = onCaptureReceipt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr_scanner),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.capture_receipt), style = MaterialTheme.typography.labelLarge)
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )

                    }
                }
            }
            TextButton(onClick = onInspectAudit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.view_audit))
            }
        }
    }
}

@Composable
private fun CustodyStepIndicator(stage: CustodyStage) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.request_recorded), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(if (stage == CustodyStage.DISPATCH_PROOF_PENDING) R.string.dispatch_pending else R.string.dispatch_recorded),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            stringResource(when (stage) {
                CustodyStage.DISPUTED -> R.string.delivery_flagged
                CustodyStage.DELIVERY_VERIFIED -> R.string.delivery_verified
                else -> R.string.delivery_pending
            }),
            style = MaterialTheme.typography.bodyMedium,
            color = if (stage == CustodyStage.DISPUTED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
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
    val integrityTone = when (order.integrityStatus) {
        IntegrityStatus.CHAIN_VERIFIED -> StatusTone.Verified
        IntegrityStatus.MISMATCH_FLAGGED -> StatusTone.Error
        IntegrityStatus.DISPATCH_SEALED -> StatusTone.Primary
        IntegrityStatus.PENDING_DISPATCH -> StatusTone.Warning
    }
    val integrityColors = integrityTone.colors()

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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            CustodyStepIndicator(stage = order.stage)

            Surface(
                color = integrityColors.container,
                contentColor = integrityColors.content,
                shape = MaterialTheme.shapes.medium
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
                        tint = integrityColors.content,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = order.integrityStatus.label,
                        color = integrityColors.content,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            order.dispatchProof?.let { proof ->
                AuditProofSection(
                    heading = "1. Manufacturer dispatch proof",
                    proof = proof,
                    accent = MaterialTheme.colorScheme.primary,
                    loadBitmap = loadBitmap
                )
            }

            if (order.receiptProof != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = "2. NGO receipt photo pending upload on delivery.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    .clip(MaterialTheme.shapes.medium)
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
            shape = MaterialTheme.shapes.small
        ) {
            Text(
                text = "SHA-256  ${proof.sha256Digest}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    val tone = when {
        color == SevaMedsThemeTokens.palette.warning -> StatusTone.Warning
        color == SevaMedsThemeTokens.palette.verified -> StatusTone.Verified
        color == MaterialTheme.colorScheme.error -> StatusTone.Error
        else -> StatusTone.Primary
    }
    val statusColors = tone.colors()
    Surface(
        color = statusColors.container,
        contentColor = statusColors.content,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}
