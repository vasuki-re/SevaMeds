package vasuki.sevameds.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vasuki.sevameds.R
import vasuki.sevameds.model.ManufacturerBatch
import vasuki.sevameds.model.MedicineOffer
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.inventory.BatchCard
import vasuki.sevameds.ui.offers.OfferCard
import vasuki.sevameds.ui.components.AppHeading

@Composable
internal fun HomeScreen(
    account: OrganisationAccount,
    offers: List<MedicineOffer>,
    batches: List<ManufacturerBatch>,
    pendingPhotoCount: Int,
    onRequest: (MedicineOffer) -> Unit,
    onBrowseOffers: () -> Unit,
    onListBatch: () -> Unit,
    onOpenPendingVerification: () -> Unit
) {
    val isNgo = account.role == UserRole.NGO
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            AppHeading(account.name, style = MaterialTheme.typography.headlineSmall)
            Text(account.role.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (pendingPhotoCount > 0) {
            item { PendingCustodyBanner(account.role, pendingPhotoCount, onOpenPendingVerification) }
        }
        if (!isNgo) {
            item {
                Button(onClick = onListBatch, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.add_batch))
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppHeading(
                    stringResource(if (isNgo) R.string.available_medicine else R.string.active_listings),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onBrowseOffers) { Text(stringResource(R.string.view_all)) }
            }
        }
        if (isNgo) {
            val available = offers.filter { it.status == "Available" }.take(2)
            if (available.isEmpty()) {
                item { Text(stringResource(R.string.no_available_medicine), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(available, key = { it.id }) { offer -> OfferCard(offer, { onRequest(offer) }) }
        } else {
            if (batches.isEmpty()) {
                item { Text(stringResource(R.string.no_listings), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(batches.take(2), key = { it.id }) { BatchCard(it) }
        }
    }
}

@Composable
private fun PendingCustodyBanner(role: UserRole, pendingCount: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                androidx.compose.ui.res.pluralStringResource(R.plurals.pending_verifications, pendingCount, pendingCount),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                stringResource(if (role == UserRole.NGO) R.string.review_receipts else R.string.review_dispatches),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}
