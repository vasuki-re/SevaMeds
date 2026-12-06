package vasuki.sevameds

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.UserRole
import vasuki.sevameds.ui.account.AccountScreen
import vasuki.sevameds.ui.auth.AuthPortalScreen
import vasuki.sevameds.ui.auth.AuthViewModel
import vasuki.sevameds.ui.auth.ManufacturerLoginScreen
import vasuki.sevameds.ui.auth.NgoLoginScreen
import vasuki.sevameds.ui.custody.CustodyAuditSheet
import vasuki.sevameds.ui.custody.PhotoCaptureSheet
import vasuki.sevameds.ui.custody.RequestsScreen
import vasuki.sevameds.ui.home.HomeScreen
import vasuki.sevameds.ui.inventory.InventoryScreen
import vasuki.sevameds.ui.inventory.ListBatchSheet
import vasuki.sevameds.ui.offers.OffersScreen
import vasuki.sevameds.ui.supply.SupplyViewModel
import vasuki.sevameds.ui.theme.SevamedsTheme
import vasuki.sevameds.ui.components.AppHeading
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedApp(
    account: OrganisationAccount,
    supplyViewModel: SupplyViewModel,
    snackbarHostState: SnackbarHostState,
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    onSignOut: () -> Unit
) {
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
    val roleAccent = MaterialTheme.colorScheme.primary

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

    BackHandler(enabled = selectedTab != 0 && !showListSheet && !showHelpDialog && captureSheetState == null && auditOrder == null) { selectedTab = 0 }

    val secondTabLabel = if (role == UserRole.NGO) stringResource(R.string.nav_offers) else stringResource(R.string.nav_inventory)
    val secondTabIcon = if (role == UserRole.NGO) R.drawable.ic_search else R.drawable.ic_inventory
    val navTabs = listOf(
        stringResource(R.string.nav_home) to R.drawable.ic_home,
        secondTabLabel to secondTabIcon,
        stringResource(R.string.nav_custody) to R.drawable.ic_shield_check,
        stringResource(R.string.nav_account) to R.drawable.ic_person
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppHeader(
                title = navTabs[selectedTab].first,
                showHelp = selectedTab == 2 || selectedTab == 3,
                onShowHelp = { showHelpDialog = true }
            )
        },
        bottomBar = {
            Column {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp
                ) {
                    navTabs.forEachIndexed { index, (label, iconRes) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = {
                                if (index == 2 && pendingPhotoCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = roleAccent,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Text(pendingPhotoCount.toString())
                                            }
                                        }
                                    ) {
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        painter = painterResource(iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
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
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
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
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.custody_help_title)) },
            text = {
                Text(
                    stringResource(R.string.custody_help_description)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppHeader(title: String, showHelp: Boolean, onShowHelp: () -> Unit) {
    TopAppBar(
        title = { AppHeading(title, style = MaterialTheme.typography.headlineSmall) },
        actions = {
            if (showHelp) {
                IconButton(onClick = onShowHelp) {
                    Icon(painterResource(R.drawable.ic_help), contentDescription = stringResource(R.string.custody_help))
                }
            }
        }
    )
}
