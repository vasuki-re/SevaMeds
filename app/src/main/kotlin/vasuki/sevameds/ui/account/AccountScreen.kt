package vasuki.sevameds.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import vasuki.sevameds.R
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.ui.theme.ThemePreference
import vasuki.sevameds.ui.components.AppHeading

@Composable
internal fun AccountScreen(
    account: OrganisationAccount,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onSignOut: () -> Unit
) {
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppHeading(account.name, style = MaterialTheme.typography.headlineSmall)
                Text(account.role.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(account.email, style = MaterialTheme.typography.bodyLarge)
                Text("${account.verificationLabel} · ${account.city}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            AppHeading(stringResource(R.string.settings_title))
        }
        item {
            Surface(onClick = { showThemeDialog = true }, shape = MaterialTheme.shapes.large) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.theme_setting)) },
                    supportingContent = { Text(themePreference.label()) },
                    trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) }
                )
            }
        }
        item {
            TextButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.sign_out))
            }
        }
    }
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.theme_setting)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    ThemePreference.entries.forEach { preference ->
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(
                                    selected = preference == themePreference,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onThemeChange(preference)
                                        showThemeDialog = false
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = preference == themePreference, onClick = null)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(preference.label())
                                if (preference == ThemePreference.AUTO) {
                                    Text(
                                        stringResource(R.string.theme_auto_description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text(stringResource(R.string.theme_cancel))
                }
            }
        )
    }
}

@Composable
private fun ThemePreference.label(): String = stringResource(
    when (this) {
        ThemePreference.AUTO -> R.string.theme_auto
        ThemePreference.LIGHT -> R.string.theme_light
        ThemePreference.DARK -> R.string.theme_dark
    }
)
