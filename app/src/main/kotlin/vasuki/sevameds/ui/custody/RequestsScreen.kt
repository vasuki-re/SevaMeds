package vasuki.sevameds.ui.custody

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vasuki.sevameds.R
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole

@Composable
internal fun RequestsScreen(
    role: UserRole,
    orders: List<SupplyOrder>,
    onCaptureDispatch: (SupplyOrder) -> Unit,
    onCaptureReceipt: (SupplyOrder) -> Unit,
    onInspectAudit: (SupplyOrder) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("All") }

    val filteredOrders = orders.filter { order ->
        when (filter) {
            "Action needed" -> if (role == UserRole.MANUFACTURER) {
                order.stage == CustodyStage.DISPATCH_PROOF_PENDING
            } else {
                order.stage == CustodyStage.IN_TRANSIT_VERIFIED
            }
            "Verified" -> order.stage == CustodyStage.DELIVERY_VERIFIED
            else -> true
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (role == UserRole.MANUFACTURER) {
                            stringResource(R.string.capture_dispatch_hint)
                        } else {
                            stringResource(R.string.capture_receipt_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Action needed", "Verified").forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option) }
                        )
                    }
                }
            }
        }
        if (filteredOrders.isEmpty()) {
            item { EmptyOrdersState(filter) }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                SupplyOrderCard(
                    order = order,
                    viewerRole = role,
                    onCaptureDispatch = { onCaptureDispatch(order) },
                    onCaptureReceipt = { onCaptureReceipt(order) },
                    onInspectAudit = { onInspectAudit(order) }
                )
            }
        }
    }
}

@Composable
private fun EmptyOrdersState(filter: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "No $filter orders",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Switch filters or create a supply request to begin verification.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
