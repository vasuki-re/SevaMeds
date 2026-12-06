package vasuki.sevameds

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.ManufacturerBatch
import vasuki.sevameds.model.MedicineOffer
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.auth.AuthPortalScreen
import vasuki.sevameds.ui.auth.AuthViewModel
import vasuki.sevameds.ui.auth.ManufacturerLoginScreen
import vasuki.sevameds.ui.auth.NgoLoginScreen
import vasuki.sevameds.ui.custody.CustodyAuditSheet
import vasuki.sevameds.ui.custody.PhotoCaptureSheet
import vasuki.sevameds.ui.custody.SupplyOrderCard
import vasuki.sevameds.ui.supply.SupplyViewModel
import vasuki.sevameds.ui.theme.SevaMedsThemeTokens
import vasuki.sevameds.ui.theme.SevamedsTheme
import vasuki.sevameds.ui.theme.ThemePreference
import vasuki.sevameds.ui.theme.ThemeSettingsError
import vasuki.sevameds.ui.theme.ThemeSettingsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: ThemeSettingsViewModel = viewModel()
            val settings by settingsViewModel.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = (settings.preference ?: ThemePreference.AUTO).isDark(systemDark)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            SevamedsTheme(darkTheme = darkTheme) {
                if (settings.preference != null) {
                    SevaMedsApp(
                        themePreference = settings.preference ?: ThemePreference.AUTO,
                        onThemeChange = settingsViewModel::select,
                        themeError = settings.error,
                        onThemeErrorShown = settingsViewModel::clearError
                    )
                } else {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
                }
            }
        }
    }
}

@Composable
private fun SevaMedsApp(
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    themeError: ThemeSettingsError?,
    onThemeErrorShown: () -> Unit,
    authViewModel: AuthViewModel = viewModel(),
    supplyViewModel: SupplyViewModel = viewModel()
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val session = authState.session
    val themeErrorMessage = when (themeError) {
        ThemeSettingsError.LOAD -> stringResource(R.string.theme_load_error)
        ThemeSettingsError.SAVE -> stringResource(R.string.theme_save_error)
        null -> null
    }

    LaunchedEffect(themeError) {
        if (themeErrorMessage != null) {
            snackbarHostState.showSnackbar(themeErrorMessage)
            onThemeErrorShown()
        }
    }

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
        supplyViewModel = supplyViewModel,
        snackbarHostState = snackbarHostState,
        themePreference = themePreference,
        onThemeChange = onThemeChange,
        onSignOut = authViewModel::signOut
    )
}

@Composable
private fun AuthenticatedApp(
    account: OrganisationAccount,
    supplyViewModel: SupplyViewModel,
    snackbarHostState: SnackbarHostState,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onSignOut: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    var selectedTab by rememberSaveable(account.id) { mutableStateOf(0) }
    val offers by supplyViewModel.offers.collectAsStateWithLifecycle()
    val batches by supplyViewModel.batches.collectAsStateWithLifecycle()
    val allOrders by supplyViewModel.orders.collectAsStateWithLifecycle()
    val captureSheetState by supplyViewModel.captureSheetState.collectAsStateWithLifecycle()
    val auditOrder by supplyViewModel.auditOrder.collectAsStateWithLifecycle()
    val supplyStatus by supplyViewModel.statusMessage.collectAsStateWithLifecycle()

    var showListSheet by rememberSaveable { mutableStateOf(false) }
    var showHelpDialog by rememberSaveable { mutableStateOf(false) }
    val role = account.role
    val roleAccent = if (role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent

    LaunchedEffect(supplyStatus) {
        val message = supplyStatus ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        supplyViewModel.clearStatusMessage()
    }

    val partnerOrders = remember(allOrders, account.name, role) {
        allOrders.filter { order ->
            if (role == UserRole.NGO) {
                order.ngoName.equals(account.name, ignoreCase = true)
            } else {
                order.manufacturerName.equals(account.name, ignoreCase = true)
            }
        }
    }

    val pendingPhotoCount = remember(partnerOrders, role) {
        partnerOrders.count { order ->
            if (role == UserRole.MANUFACTURER) {
                order.stage == CustodyStage.DISPATCH_PROOF_PENDING
            } else {
                order.stage == CustodyStage.IN_TRANSIT_VERIFIED
            }
        }
    }

    val secondTabLabel = if (role == UserRole.NGO) "Offers" else "Inventory"
    val secondTabIcon = if (role == UserRole.NGO) R.drawable.ic_search else R.drawable.ic_inventory
    val navTabs = listOf(
        "Home" to R.drawable.ic_home,
        secondTabLabel to secondTabIcon,
        "Custody" to R.drawable.ic_shield_check,
        "Account" to R.drawable.ic_person
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(color = palette.subtleDivider)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    navTabs.forEachIndexed { index, (label, iconRes) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = roleAccent,
                                selectedTextColor = roleAccent,
                                indicatorColor = roleAccent.copy(alpha = 0.12f),
                                unselectedIconColor = palette.mutedText,
                                unselectedTextColor = palette.mutedText
                            ),
                            icon = {
                                if (index == 2 && pendingPhotoCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = roleAccent,
                                                contentColor = if (role == UserRole.NGO) {
                                                    palette.onNgoAccent
                                                } else {
                                                    palette.onManufacturerAccent
                                                }
                                            ) {
                                                Text(pendingPhotoCount.toString())
                                            }
                                        }
                                    ) {
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        painter = painterResource(iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AppHeader(account = account, onShowHelp = { showHelpDialog = true })
            when (selectedTab) {
                0 -> HomeScreen(
                    account = account,
                    offers = offers,
                    batches = batches,
                    pendingPhotoCount = pendingPhotoCount,
                    onRequest = { offer -> supplyViewModel.requestOffer(offer, account) },
                    onBrowseOffers = { selectedTab = 1 },
                    onListBatch = { showListSheet = true },
                    onOpenPendingVerification = { selectedTab = 2 }
                )
                1 -> if (role == UserRole.NGO) {
                    OffersScreen(offers) { offer -> supplyViewModel.requestOffer(offer, account) }
                } else {
                    InventoryScreen(batches) { showListSheet = true }
                }
                2 -> RequestsScreen(
                    role = role,
                    orders = partnerOrders,
                    loadBitmap = supplyViewModel::loadPreviewBitmap,
                    onCaptureDispatch = supplyViewModel::openDispatchCapture,
                    onCaptureReceipt = supplyViewModel::openReceiptCapture,
                    onInspectAudit = supplyViewModel::openAuditDialog
                )
                else -> AccountScreen(
                    account = account,
                    themePreference = themePreference,
                    onThemeChange = onThemeChange,
                    onSignOut = onSignOut
                )
            }
        }
    }

    if (showListSheet) {
        ListBatchSheet(
            onDismiss = { showListSheet = false },
            onSaved = { medicine, strength, form, quantity, expiry ->
                showListSheet = false
                supplyViewModel.submitBatch(
                    medicine = medicine,
                    strength = strength,
                    form = form,
                    quantity = quantity,
                    expiry = expiry,
                    account = account
                )
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_shield_check),
                    contentDescription = null,
                    tint = palette.ngoAccent
                )
            },
            title = { Text("Chain-of-custody protection") },
            text = {
                Text(
                    "Only sealed packs within 1–14 days before expiry are eligible. Manufacturers scan the carton seal with Google ML Kit and lock a live dispatch photo, and NGOs scan and upload a live receipt photo upon delivery."
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    captureSheetState?.let { sheetState ->
        PhotoCaptureSheet(
            state = sheetState,
            createDestinationUri = supplyViewModel::createCameraDestinationUri,
            createCameraFileAndUri = supplyViewModel::createCameraFileAndUri,
            loadBitmap = supplyViewModel::loadPreviewBitmap,
            onLiveScannerCaptured = supplyViewModel::onLiveScannerCaptured,
            onPhotoResult = supplyViewModel::onPhotoCaptured,
            onCameraLaunchFailed = supplyViewModel::onCameraLaunchFailed,
            onSelectSealCandidate = supplyViewModel::onSelectSealCandidate,
            onManualSealChanged = supplyViewModel::onManualSealChanged,
            onMatchesDispatchChanged = supplyViewModel::onMatchesDispatchChanged,
            onNotesChanged = supplyViewModel::onNotesChanged,
            onSubmit = { supplyViewModel.submitActiveProof(account) },
            onDismiss = supplyViewModel::dismissCaptureSheet
        )
    }

    auditOrder?.let { order ->
        CustodyAuditSheet(
            order = order,
            loadBitmap = supplyViewModel::loadPreviewBitmap,
            onDismiss = supplyViewModel::dismissAuditDialog
        )
    }
}

@Composable
private fun AppHeader(account: OrganisationAccount, onShowHelp: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    val roleAccent = if (account.role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent
    val onRoleAccent = if (account.role == UserRole.NGO) palette.onNgoAccent else palette.onManufacturerAccent

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(roleAccent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S",
                    color = onRoleAccent,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "SevaMeds",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${account.name} · ${account.role.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onShowHelp,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_help),
                    contentDescription = "Custody help",
                    tint = palette.mutedText
                )
            }
        }
        HorizontalDivider(color = palette.subtleDivider)
    }
}

@Composable
private fun HomeScreen(
    account: OrganisationAccount,
    offers: List<MedicineOffer>,
    batches: List<ManufacturerBatch>,
    pendingPhotoCount: Int,
    onRequest: (MedicineOffer) -> Unit,
    onBrowseOffers: () -> Unit,
    onListBatch: () -> Unit,
    onOpenPendingVerification: () -> Unit
) {
    val role = account.role
    val palette = SevaMedsThemeTokens.palette
    val roleAccent = if (role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent
    val onRoleAccent = if (role == UserRole.NGO) palette.onNgoAccent else palette.onManufacturerAccent
    val availableCount = offers.count { it.status == "Available" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (role == UserRole.NGO) {
                            "$availableCount verified near-expiry batches available"
                        } else {
                            "${batches.size} active batches in 1–14 day window"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
                Button(
                    onClick = if (role == UserRole.NGO) onBrowseOffers else onListBatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = roleAccent,
                        contentColor = onRoleAccent
                    )
                ) {
                    Text(
                        text = if (role == UserRole.NGO) "Browse available medicines" else "List a near-expiry batch",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (pendingPhotoCount > 0) {
            item {
                PendingCustodyBanner(
                    role = role,
                    pendingCount = pendingPhotoCount,
                    onClick = onOpenPendingVerification
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (role == UserRole.NGO) "Available near you" else "Your active listings",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onBrowseOffers,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("View all", color = roleAccent)
                }
            }
        }

        if (role == UserRole.NGO) {
            items(offers.take(2), key = { offer -> offer.id }) { offer ->
                OfferCard(offer, { onRequest(offer) })
            }
        } else {
            items(batches.take(2), key = { batch -> batch.id }) { batch ->
                BatchCard(batch)
            }
        }
    }
}

@Composable
private fun PendingCustodyBanner(
    role: UserRole,
    pendingCount: Int,
    onClick: () -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val accent = if (role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent
    val container = if (role == UserRole.NGO) palette.ngoContainer else palette.manufacturerContainer

    Surface(
        color = container,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_camera),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (role == UserRole.MANUFACTURER) {
                        "$pendingCount dispatch ${if (pendingCount == 1) "photo" else "photos"} needed"
                    } else {
                        "$pendingCount delivery awaiting receipt photo"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (role == UserRole.MANUFACTURER) {
                        "Capture sealed carton proof before pickup"
                    } else {
                        "Compare parcel and upload arrival photo"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = "Review pending custody",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Find medicine",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search medicine, strength, or city") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            tint = palette.mutedText
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Urgent", "Available").forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option) }
                        )
                    }
                }
            }
        }
        if (visibleOffers.isEmpty()) {
            item { EmptyState() }
        } else {
            items(visibleOffers, key = { offer -> offer.id }) { offer ->
                OfferCard(offer, { onRequest(offer) })
            }
        }
    }
}

@Composable
private fun OfferCard(offer: MedicineOffer, onRequest: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.subtleDivider)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${offer.name} ${offer.strength}".trim(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${offer.form} · ${offer.quantity} packs · ${offer.location}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    text = "${offer.daysLeft}d left",
                    color = if (offer.daysLeft <= 12) palette.warning else palette.ngoAccent
                )
            }

            Text(
                text = "${offer.supplier} · Exp ${offer.expiry} · ${offer.batchCode}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )

            if (offer.status == "Requested") {
                Surface(
                    color = palette.ngoContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shield_check),
                            contentDescription = null,
                            tint = palette.ngoAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Request sent",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.ngoAccent
                        )
                    }
                }
            } else {
                Button(
                    onClick = onRequest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ngoAccent,
                        contentColor = palette.onNgoAccent
                    )
                ) {
                    Text("Request batch", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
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

@Composable
private fun InventoryScreen(batches: List<ManufacturerBatch>, onListBatch: () -> Unit) {
    val palette = SevaMedsThemeTokens.palette
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Inventory",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Batches eligible within 1–14 days of expiry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText
                    )
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = onListBatch,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.manufacturerAccent,
                        contentColor = palette.onManufacturerAccent
                    )
                ) {
                    Text("Add batch", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        items(batches, key = { it.id }) { BatchCard(it) }
    }
}

@Composable
private fun BatchCard(batch: ManufacturerBatch) {
    val palette = SevaMedsThemeTokens.palette
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.subtleDivider)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = batch.medicine,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${batch.quantity} packs · Exp ${batch.expiry}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    text = batch.status,
                    color = if (batch.status == "Needs verification") palette.warning else palette.verified
                )
            }
            Text(
                text = "${batch.daysLeft}d left · ${batch.requests} requests · ${batch.batchCode}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
        }
    }
}

@Composable
private fun RequestsScreen(
    role: UserRole,
    orders: List<SupplyOrder>,
    loadBitmap: suspend (String?) -> android.graphics.Bitmap?,
    onCaptureDispatch: (SupplyOrder) -> Unit,
    onCaptureReceipt: (SupplyOrder) -> Unit,
    onInspectAudit: (SupplyOrder) -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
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
                        text = if (role == UserRole.NGO) "Supply custody" else "Custody queue",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (role == UserRole.MANUFACTURER) {
                            "Click a live dispatch photo before courier pickup."
                        } else {
                            "Compare the parcel and upload a live receipt photo."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    loadBitmap = loadBitmap,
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
    val palette = SevaMedsThemeTokens.palette
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.subtleDivider)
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
                color = palette.mutedText
            )
        }
    }
}

@Composable
private fun AccountScreen(
    account: OrganisationAccount,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onSignOut: () -> Unit
) {
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    val palette = SevaMedsThemeTokens.palette
    val accent = if (account.role == UserRole.NGO) palette.ngoAccent else palette.manufacturerAccent
    val cardContainer = if (account.role == UserRole.NGO) palette.ngoContainer else palette.manufacturerContainer

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Account",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = cardContainer),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(account.role.label, accent)
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${account.verificationLabel} · ${account.city}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.mutedText
                    )
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.mutedText
                    )
                }
            }
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.subtleDivider)
            ) {
                Column {
                    SettingRow("Verification status", "Verified", palette.verified)
                    HorizontalDivider(color = palette.subtleDivider)
                    SettingRow("Delivery partner", "SwiftRoute Logistics", MaterialTheme.colorScheme.onSurface)
                    HorizontalDivider(color = palette.subtleDivider)
                    SettingRow("Custody security", "Live photo + SHA-256", accent)
                    HorizontalDivider(color = palette.subtleDivider)
                    SettingRow("Safety standard", "Sealed packs only", MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    onClick = { showThemeDialog = true },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.subtleDivider)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.theme_setting),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = themePreference.label(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.subtleDivider)
            ) {
                Text("Sign out", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.theme_setting)) },
            text = {
                Column(Modifier.selectableGroup()) {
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

@Composable
private fun SettingRow(title: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor
        )
    }
}

@Composable
private fun EmptyState() {
    val palette = SevaMedsThemeTokens.palette
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.subtleDivider)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "No matching offers",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Try another medicine, strength, or city.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.mutedText
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListBatchSheet(
    onDismiss: () -> Unit,
    onSaved: (String, String, String, Int, String) -> Unit
) {
    val palette = SevaMedsThemeTokens.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current

    var medicine by rememberSaveable { mutableStateOf("") }
    var strength by rememberSaveable { mutableStateOf("") }
    var form by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf("") }
    var expiry by rememberSaveable { mutableStateOf("18 Dec 2026") }
    val parsedQty = quantity.trim().toIntOrNull() ?: 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "List near-expiry batch",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Eligible window: 1–14 days before expiry. Dispatch photo proof is required on pickup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.mutedText
                )
            }

            OutlinedTextField(
                value = medicine,
                onValueChange = { medicine = it },
                label = { Text("Medicine name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = strength,
                    onValueChange = { strength = it },
                    label = { Text("Strength") },
                    placeholder = { Text("500 mg") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Right) }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = form,
                    onValueChange = { form = it },
                    label = { Text("Form") },
                    placeholder = { Text("Capsules") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Packs") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Right) }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = expiry,
                    onValueChange = { expiry = it },
                    label = { Text("Expiry date") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = { onSaved(medicine, strength, form, parsedQty, expiry) },
                enabled = medicine.isNotBlank() && parsedQty > 0 && expiry.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.manufacturerAccent,
                    contentColor = palette.onManufacturerAccent
                )
            ) {
                Text("Submit for review", style = MaterialTheme.typography.labelLarge)
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = palette.mutedText)
            }
        }
    }
}
