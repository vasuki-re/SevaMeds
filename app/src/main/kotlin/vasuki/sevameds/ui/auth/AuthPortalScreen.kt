package vasuki.sevameds.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vasuki.sevameds.R
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.components.AppHeading

@Composable
fun AuthPortalScreen(snackbarHostState: SnackbarHostState, onSelectPortal: (UserRole) -> Unit) {
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppHeading(stringResource(R.string.choose_workspace), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.choose_workspace_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            PortalOptionCard(stringResource(R.string.ngo_partner), stringResource(R.string.ngo_portal_description)) { onSelectPortal(UserRole.NGO) }
            PortalOptionCard(stringResource(R.string.manufacturer), stringResource(R.string.manufacturer_portal_description)) { onSelectPortal(UserRole.MANUFACTURER) }
        }
    }
}

@Composable
private fun PortalOptionCard(title: String, description: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
