package vasuki.sevameds

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.auth.AuthPortalScreen
import vasuki.sevameds.ui.auth.AuthViewModel
import vasuki.sevameds.ui.auth.ManufacturerLoginScreen
import vasuki.sevameds.ui.auth.NgoLoginScreen
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens
import vasuki.sevameds.ui.theme.SevamedsTheme

private data class MedicineOffer(
    val id: String,
    val name: String,
    val strength: String,
    val form: String,
    val quantity: Int,
    val expiry: String,
    val daysLeft: Int,
    val location: String,
    val supplier: String,
    val status: String = "Available"
)

private data class SevaRequest(
    val medicine: String,
    val quantity: Int,
    val ngo: String,
    val status: String,
    val delivery: String
)

private data class ManufacturerBatch(
    val medicine: String,
    val quantity: Int,
    val expiry: String,
    val daysLeft: Int,
    val requests: Int,
    val status: String
)

private val sampleOffers = listOf(
    MedicineOffer("amox", "Amoxicillin", "500 mg", "Capsules", 120, "18 Dec 2026", 13, "Bengaluru", "Kaveri Pharma"),
    MedicineOffer("ors", "ORS Sachets", "21 g", "Powder", 250, "20 Dec 2026", 15, "Mysuru", "Asha Healthworks"),
    MedicineOffer("paracetamol", "Paracetamol", "650 mg", "Tablets", 80, "16 Dec 2026", 11, "Bengaluru", "Janani Labs", "Requested")
)

private val sampleRequests = listOf(
    SevaRequest("Amoxicillin 500 mg", 60, "Sahara Community Clinic", "Awaiting pickup", "Partner courier assigned"),
    SevaRequest("ORS Sachets", 100, "Mysuru Relief Network", "Delivered", "Delivered 02 Dec 2026"),
    SevaRequest("Paracetamol 650 mg", 40, "Hope Children's Trust", "Under review", "Courier not assigned")
)

private val sampleBatches = listOf(
    ManufacturerBatch("Amoxicillin 500 mg", 120, "18 Dec 2026", 13, 2, "Open to requests"),
    ManufacturerBatch("ORS Sachets", 250, "20 Dec 2026", 15, 4, "Open to requests"),
    ManufacturerBatch("Azithromycin 250 mg", 60, "28 Dec 2026", 23, 0, "Needs verification")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SevamedsTheme {
                SevaMedsApp()
            }
        }
    }
}

@Composable
private fun SevaMedsApp(authViewModel: AuthViewModel = viewModel()) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val session = authState.session

    LaunchedEffect(authState.statusMessage) {
        val message = authState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        authViewModel.clearStatusMessage()
    }

    if (session == null) {
        when (authState.selectedPortal) {
            null -> AuthPortalScreen(
                snackbarHostState = snackbarHostState,
                onSelectPortal = authViewModel::selectPortal
            )
            UserRole.NGO -> NgoLoginScreen(
                formState = authState.ngoForm,
                demoCredentials = authViewModel.demoCredentials(UserRole.NGO),
                snackbarHostState = snackbarHostState,
                onBack = { authViewModel.selectPortal(null) },
                onEmailChange = { authViewModel.onEmailChanged(UserRole.NGO, it) },
                onPasswordChange = { authViewModel.onPasswordChanged(UserRole.NGO, it) },
                onTogglePasswordVisibility = { authViewModel.togglePasswordVisibility(UserRole.NGO) },
                onSubmit = { authViewModel.submitLogin(UserRole.NGO) },
                onFillDemo = { authViewModel.fillDemoCredentials(UserRole.NGO) },
                onSwitchPortal = { target -> authViewModel.switchPortalForMismatch(UserRole.NGO, target) },
                onResetPassword = { email -> authViewModel.requestPasswordReset(UserRole.NGO, email) }
            )
            UserRole.MANUFACTURER -> ManufacturerLoginScreen(
                formState = authState.manufacturerForm,
                demoCredentials = authViewModel.demoCredentials(UserRole.MANUFACTURER),
                snackbarHostState = snackbarHostState,
                onBack = { authViewModel.selectPortal(null) },
                onEmailChange = { authViewModel.onEmailChanged(UserRole.MANUFACTURER, it) },
                onPasswordChange = { authViewModel.onPasswordChanged(UserRole.MANUFACTURER, it) },
                onTogglePasswordVisibility = { authViewModel.togglePasswordVisibility(UserRole.MANUFACTURER) },
                onSubmit = { authViewModel.submitLogin(UserRole.MANUFACTURER) },
                onFillDemo = { authViewModel.fillDemoCredentials(UserRole.MANUFACTURER) },
                onSwitchPortal = { target -> authViewModel.switchPortalForMismatch(UserRole.MANUFACTURER, target) },
                onResetPassword = { email -> authViewModel.requestPasswordReset(UserRole.MANUFACTURER, email) }
            )
        }
        return
    }

    AuthenticatedApp(
        account = session.account,
        snackbarHostState = snackbarHostState,
        onSignOut = authViewModel::signOut
    )
}

@Composable
private fun AuthenticatedApp(
    account: OrganisationAccount,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    var selectedTab by rememberSaveable(account.id) { mutableStateOf(0) }
    var offers by remember { mutableStateOf(sampleOffers) }
    var showListDialog by rememberSaveable { mutableStateOf(false) }
    var showHelpDialog by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val role = account.role

    fun requestOffer(offer: MedicineOffer) {
        offers = offers.map { item -> if (item.id == offer.id) item.copy(status = "Requested") else item }
        scope.launch { snackbarHostState.showSnackbar("Request sent to ${offer.supplier}") }
    }

    val secondTabLabel = if (role == UserRole.NGO) "Offers" else "Inventory"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                listOf("Home", secondTabLabel, "Requests", "Account").forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Text(if (index == 0) "⌂" else if (index == 1) "＋" else if (index == 2) "✓" else "●", fontSize = 20.sp) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            AppHeader(account = account, onShowHelp = { showHelpDialog = true })
            when (selectedTab) {
                0 -> HomeScreen(
                    account = account,
                    offers = offers,
                    onRequest = ::requestOffer,
                    onBrowseOffers = { selectedTab = 1 },
                    onListBatch = { showListDialog = true }
                )
                1 -> if (role == UserRole.NGO) {
                    OffersScreen(offers, ::requestOffer)
                } else {
                    InventoryScreen { showListDialog = true }
                }
                2 -> RequestsScreen(role)
                else -> AccountScreen(account = account, onSignOut = onSignOut)
            }
        }
    }

    if (showListDialog) {
        ListBatchDialog(
            onDismiss = { showListDialog = false },
            onSaved = {
                showListDialog = false
                scope.launch { snackbarHostState.showSnackbar("Batch submitted for verification") }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("SevaMeds safety rules") },
            text = {
                Text("Only sealed packs within 1-14 days before expiry are eligible for review. Courier pickup is assigned only after batch verification.")
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AppHeader(account: OrganisationAccount, onShowHelp: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    val roleAccent = if (account.role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(palette.manufacturerAccent),
                contentAlignment = Alignment.Center
            ) {
                Text("S", color = palette.onManufacturerAccent, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("SevaMeds", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("${account.name} · ${account.role.label}", style = MaterialTheme.typography.bodySmall, color = palette.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StatusPill(account.role.label, roleAccent)
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onShowHelp) {
                Text("?", color = palette.ngoAccent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    account: OrganisationAccount,
    offers: List<MedicineOffer>,
    onRequest: (MedicineOffer) -> Unit,
    onBrowseOffers: () -> Unit,
    onListBatch: () -> Unit
) {
    val role = account.role
    val palette = SevaMedsThemeTokens.palette

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Good morning, ${account.name}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(4.dp))
            Text(if (role == UserRole.NGO) "Find safe, verified medicine for the people you serve." else "Give every eligible batch a useful next chapter.", style = MaterialTheme.typography.bodyLarge, color = palette.mutedText)
        }
        item { HeroCard(role, onBrowseOffers, onListBatch) }
        item { ImpactRow(role) }
        item { Text(if (role == UserRole.NGO) "Near you" else "Your active listings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground) }
        if (role == UserRole.NGO) {
            items(offers.take(2), key = { offer -> offer.id }) { offer -> OfferCard(offer, { onRequest(offer) }) }
        } else {
            items(sampleBatches.take(2), key = { it.medicine }) { BatchCard(it) }
        }
    }
}

@Composable
private fun HeroCard(role: UserRole, onBrowseOffers: () -> Unit, onListBatch: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    val accent = if (role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent
    val onAccent = if (role == UserRole.NGO) palette.onNgoAccent else palette.onManufacturerAccent
    Card(colors = CardDefaults.cardColors(containerColor = accent), shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(22.dp)) {
            Text(if (role == UserRole.NGO) "Care is closer than you think" else "Turn stock into support", style = MaterialTheme.typography.headlineSmall, color = onAccent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(if (role == UserRole.NGO) "Browse sealed, verified batches with 11–15 days left before expiry." else "List eligible medicines with expiry, batch and storage details for NGO partners.", style = MaterialTheme.typography.bodyLarge, color = onAccent.copy(alpha = 0.88f))
            Spacer(Modifier.height(18.dp))
            if (role == UserRole.NGO) {
                Button(onBrowseOffers, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = palette.ngoAccent)) { Text("Find medicines", fontWeight = FontWeight.Bold) }
            } else {
                Button(onListBatch, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = palette.manufacturerAccent)) { Text("List a batch", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ImpactRow(role: UserRole) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ImpactMetric(if (role == UserRole.NGO) "24" else "3", if (role == UserRole.NGO) "open offers" else "active batches", Modifier.weight(1f))
        ImpactMetric(if (role == UserRole.NGO) "860" else "410", "packs redirected", Modifier.weight(1f))
        ImpactMetric("6.2 kg", "waste avoided", Modifier.weight(1f))
    }
}

@Composable
private fun ImpactMetric(value: String, label: String, modifier: Modifier) {
    val palette = SevaMedsThemeTokens.palette
    Surface(modifier, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.mutedText)
        }
    }
}

@Composable
private fun OffersScreen(offers: List<MedicineOffer>, onRequest: (MedicineOffer) -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val visibleOffers = offers.filter {
        val matchesQuery = query.isBlank() || "${it.name} ${it.strength} ${it.location}".contains(query, true)
        val matchesFilter = filter == "All" || (filter == "Urgent" && it.daysLeft <= 12) || (filter == "Available" && it.status == "Available")
        matchesQuery && matchesFilter
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Find medicine", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(4.dp))
            Text("Search by medicine, strength or city.", color = palette.mutedText)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search offers") }, placeholder = { Text("Try amoxicillin or Bengaluru") }, singleLine = true, shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Urgent", "Available").forEach { option -> FilterChip(filter == option, { filter = option }, label = { Text(option) }) }
            }
        }
        if (visibleOffers.isEmpty()) item { EmptyState() } else items(visibleOffers, key = { offer -> offer.id }) { offer -> OfferCard(offer, { onRequest(offer) }) }
    }
}

@Composable
private fun OfferCard(offer: MedicineOffer, onRequest: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(offer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("${offer.strength} · ${offer.form}", color = palette.mutedText)
                }
                StatusPill("${offer.daysLeft} days", if (offer.daysLeft <= 12) palette.warning else palette.ngoAccent)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailPill("${offer.quantity} packs")
                DetailPill(offer.location)
            }
            Spacer(Modifier.height(14.dp))
            Text("Expires ${offer.expiry}", color = MaterialTheme.colorScheme.onSurface)
            Text("Listed by ${offer.supplier}", style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
            Spacer(Modifier.height(16.dp))
            if (offer.status == "Requested") OutlinedButton({}, Modifier.fillMaxWidth()) { Text("Request sent") }
            else Button(onRequest, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Request this batch") }
        }
    }
}

@Composable
private fun DetailPill(text: String) {
    Surface(color = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(10.dp)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InventoryScreen(onListBatch: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your inventory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                    Text("Only batches within the 2-week window can be listed.", color = palette.mutedText)
                }
                Button(onListBatch, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) { Text("Add") }
            }
        }
        items(sampleBatches, key = { it.medicine }) { BatchCard(it) }
    }
}

@Composable
private fun BatchCard(batch: ManufacturerBatch) {
    val palette = SevaMedsThemeTokens.palette
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(batch.medicine, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("${batch.quantity} packs · Expires ${batch.expiry}", color = palette.mutedText)
                }
                StatusPill(batch.status, if (batch.status == "Needs verification") palette.warning else palette.ngoAccent)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailPill("${batch.daysLeft} days left")
                DetailPill("${batch.requests} requests")
            }
        }
    }
}

@Composable
private fun RequestsScreen(role: UserRole) {
    val palette = SevaMedsThemeTokens.palette
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(if (role == UserRole.NGO) "My requests" else "Partner requests", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(4.dp))
            Text("Track every handoff without handling delivery yourself.", color = palette.mutedText)
        }
        items(sampleRequests, key = { it.medicine }) { RequestCard(it) }
    }
}

@Composable
private fun RequestCard(request: SevaRequest) {
    val palette = SevaMedsThemeTokens.palette
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(request.medicine, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("${request.quantity} packs · ${request.ngo}", color = palette.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                StatusPill(request.status, if (request.status == "Delivered") palette.ngoAccent else palette.warning)
            }
            Spacer(Modifier.height(14.dp))
            Text(request.delivery, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AccountScreen(account: OrganisationAccount, onSignOut: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    val cardContainer = if (account.role == UserRole.NGO) palette.ngoContainer else palette.manufacturerContainer

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = cardContainer), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text(account.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("${account.verificationLabel} · ${account.city}", color = palette.mutedText)
                    Spacer(Modifier.height(4.dp))
                    Text(account.email, style = MaterialTheme.typography.bodySmall, color = palette.mutedText)
                }
            }
        }
        item { SettingRow("Verification status", "Verified") }
        item { SettingRow("Delivery partner", "SwiftRoute Logistics") }
        item { SettingRow("Safety standard", "Sealed packs only") }
        item {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Sign out", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String) {
    val palette = SevaMedsThemeTokens.palette
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            Text(value, color = palette.ngoAccent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EmptyState() {
    val palette = SevaMedsThemeTokens.palette
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No matching offers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text("Try another medicine, strength or city.", color = palette.mutedText)
        }
    }
}

@Composable
private fun ListBatchDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    var medicine by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf("18 Dec 2026") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("List a near-expiry batch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Eligible window: 1–14 days before expiry. A verification check follows submission.", color = palette.mutedText)
                OutlinedTextField(medicine, { medicine = it }, label = { Text("Medicine name") }, singleLine = true)
                OutlinedTextField(quantity, { quantity = it }, label = { Text("Pack quantity") }, singleLine = true)
                OutlinedTextField(expiry, { expiry = it }, label = { Text("Expiry date") }, singleLine = true)
            }
        },
        confirmButton = { Button(onSaved, enabled = medicine.isNotBlank() && quantity.isNotBlank()) { Text("Submit for review") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}
