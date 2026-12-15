package com.example.admin

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.admin.data.AdminCloudAuthHelper
import com.example.admin.data.AdminCloudRepository
import com.example.admin.data.AdminGateState
import com.example.admin.data.AdminNavTab
import com.example.admin.data.authStateFlow
import com.example.admin.data.AdminSeatsUiState
import com.example.admin.theme.MediRxAdminTheme
import com.example.admin.ui.AdminGateScreen
import com.example.admin.ui.AdminViewModel
import com.example.admin.ui.BroadcastRenewalScreen
import com.example.admin.ui.ClientFeaturesDialog
import com.example.admin.ui.CodeControlPanelDialog
import com.example.admin.ui.CustomerSeatsScreen
import com.example.admin.ui.CustomerSuperAdminDialog
import com.example.admin.ui.OfflineKeyGeneratorScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MediRxAdminTheme {
                MediRxCentralApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediRxCentralApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentFirebaseUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser,
    )

    LaunchedEffect(context) {
        AdminCloudAuthHelper.attemptAutoSignIn(context, credentialManager, this)
    }

    val notify: (String) -> Unit = remember(snackbarHostState, scope) {
        { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
        }
    }

    val activeUser = currentFirebaseUser
    if (activeUser == null) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                AdminGateScreen(gateState = AdminGateState.SignedOut, onNotify = notify)
            }
        }
        return
    }

    key(activeUser.uid) {
        val app = context.applicationContext as Application
        val vm: AdminViewModel = viewModel(
            key = activeUser.uid,
            factory = viewModelFactory {
                initializer {
                    AdminViewModel(
                        repository = AdminCloudRepository(app),
                        currentUserId = activeUser.uid,
                        currentUserEmail = activeUser.email.orEmpty(),
                        currentEmailVerified = activeUser.isEmailVerified,
                    )
                }
            },
        )
        val gateState by vm.gateState.collectAsStateWithLifecycle()

        if (gateState !is AdminGateState.Authorized) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AdminGateScreen(gateState = gateState, onNotify = notify)
                }
            }
        } else {
            val authorizedGate = gateState as AdminGateState.Authorized
            val activeTab by vm.activeTab.collectAsStateWithLifecycle()
            val seatsState by vm.seatsState.collectAsStateWithLifecycle()
            val superAdminBySeatId by vm.superAdminBySeatId.collectAsStateWithLifecycle()
            val selectedSuperAdminSeat by vm.selectedSuperAdminSeat.collectAsStateWithLifecycle()
            val selectedFeaturesSeat by vm.selectedFeaturesSeat.collectAsStateWithLifecycle()
            val selectedControlCodeId by vm.selectedControlCodeId.collectAsStateWithLifecycle()
            val subscriptionCodes by vm.subscriptionCodes.collectAsStateWithLifecycle()
            val broadcastConfig by vm.broadcastConfig.collectAsStateWithLifecycle()
            val renewalConfig by vm.renewalConfig.collectAsStateWithLifecycle()
            val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
            val selectedFilter by vm.seatFilter.collectAsStateWithLifecycle()
            val workspaceInspector by vm.workspaceInspector.collectAsStateWithLifecycle()

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = authorizedGate.email,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        AdminCloudAuthHelper.signOut(credentialManager, scope) {
                                            notify("Signed out of MediRx Central")
                                        }
                                    },
                                    modifier = Modifier.testTag("admin_top_sign_out_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Logout,
                                        contentDescription = stringResource(R.string.cd_sign_out),
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                NavigationBarItem(
                                    selected = activeTab == AdminNavTab.CUSTOMERS,
                                    onClick = { vm.selectTab(AdminNavTab.CUSTOMERS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == AdminNavTab.CUSTOMERS) Icons.Filled.Cloud else Icons.Outlined.Cloud,
                                            contentDescription = stringResource(R.string.nav_customers),
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_customers)) },
                                    modifier = Modifier.testTag("admin_nav_customers"),
                                )
                                NavigationBarItem(
                                    selected = activeTab == AdminNavTab.KEYS,
                                    onClick = { vm.selectTab(AdminNavTab.KEYS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == AdminNavTab.KEYS) Icons.Filled.Key else Icons.Outlined.Key,
                                            contentDescription = stringResource(R.string.nav_keys),
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_keys)) },
                                    modifier = Modifier.testTag("admin_nav_keys"),
                                )
                                NavigationBarItem(
                                    selected = activeTab == AdminNavTab.BROADCAST,
                                    onClick = { vm.selectTab(AdminNavTab.BROADCAST) },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == AdminNavTab.BROADCAST) Icons.Filled.Campaign else Icons.Outlined.Campaign,
                                            contentDescription = stringResource(R.string.nav_broadcast),
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_broadcast)) },
                                    modifier = Modifier.testTag("admin_nav_broadcast"),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                NavigationRailItem(
                                    selected = activeTab == AdminNavTab.CUSTOMERS,
                                    onClick = { vm.selectTab(AdminNavTab.CUSTOMERS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == AdminNavTab.CUSTOMERS) Icons.Filled.Cloud else Icons.Outlined.Cloud,
                                            contentDescription = stringResource(R.string.nav_customers),
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_customers)) },
                                )
                                NavigationRailItem(
                                    selected = activeTab == AdminNavTab.KEYS,
                                    onClick = { vm.selectTab(AdminNavTab.KEYS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == AdminNavTab.KEYS) Icons.Filled.Key else Icons.Outlined.Key,
                                            contentDescription = stringResource(R.string.nav_keys),
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_keys)) },
                                )
                                NavigationRailItem(
                                    selected = activeTab == AdminNavTab.BROADCAST,
                                    onClick = { vm.selectTab(AdminNavTab.BROADCAST) },
                                    icon = {
                                        Icon(
                                            imageVector = if (activeTab == AdminNavTab.BROADCAST) Icons.Filled.Campaign else Icons.Outlined.Campaign,
                                            contentDescription = stringResource(R.string.nav_broadcast),
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_broadcast)) },
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (activeTab) {
                                AdminNavTab.CUSTOMERS -> CustomerSeatsScreen(
                                    seatsState = seatsState,
                                    superAdminBySeatId = superAdminBySeatId,
                                    searchQuery = searchQuery,
                                    selectedFilter = selectedFilter,
                                    workspaceInspector = workspaceInspector,
                                    onSearchQueryChange = vm::updateSearchQuery,
                                    onSelectFilter = vm::selectFilter,
                                    onSaveSeat = { existing, email, name, clinic, phone, planCode, status, expiresAt, notes, onComplete ->
                                        vm.saveCustomerSeat(
                                            existingSeat = existing,
                                            customerEmail = email,
                                            customerName = name,
                                            clinicName = clinic,
                                            phone = phone,
                                            planCode = planCode,
                                            status = status,
                                            expiresAtMillis = expiresAt,
                                            notes = notes,
                                        ) { ok, msg ->
                                            notify(msg)
                                            onComplete(ok)
                                        }
                                    },
                                    onExtendSeat = { seat, plan ->
                                        vm.extendCustomerSeat(seat, plan) { _, msg -> notify(msg) }
                                    },
                                    onToggleSeatStatus = { seat ->
                                        vm.toggleSeatStatus(seat) { _, msg -> notify(msg) }
                                    },
                                    onDeleteSeat = { seat ->
                                        vm.deleteCustomerSeat(seat) { _, msg -> notify(msg) }
                                    },
                                    onInspectWorkspace = vm::openWorkspaceInspector,
                                    onOpenCustomerSuperAdmin = vm::openCustomerSuperAdmin,
                                    onOpenSeatFeatures = vm::openSeatFeatures,
                                    onCloseInspector = vm::closeWorkspaceInspector,
                                    onNotify = notify,
                                )

                                AdminNavTab.KEYS -> OfflineKeyGeneratorScreen(
                                    subscriptionCodes = subscriptionCodes,
                                    onCreateSubscriptionCode = { plan, targetId, universal, maxDevices, label, onComplete ->
                                        vm.createSubscriptionCode(
                                            plan = plan,
                                            targetInstallId = targetId,
                                            universal = universal,
                                            maxDevices = maxDevices,
                                            label = label,
                                        ) { ok, code, msg ->
                                            notify(msg)
                                            onComplete(ok, code)
                                        }
                                    },
                                    onIncrementMaxDevices = { code ->
                                        vm.incrementSubscriptionCodeDevices(code) { msg -> notify(msg) }
                                    },
                                    onDecrementMaxDevices = { code ->
                                        vm.decrementSubscriptionCodeDevices(code) { msg -> notify(msg) }
                                    },
                                    onOpenControlPanel = vm::openCodeControlPanel,
                                    onToggleCodeStatus = { code ->
                                        vm.toggleSubscriptionCodeStatus(code) { msg -> notify(msg) }
                                    },
                                    onFreeDeviceSlot = { code, installId ->
                                        vm.freeSubscriptionCodeSlot(code, installId) { msg -> notify(msg) }
                                    },
                                    onDeleteCode = { code ->
                                        vm.deleteSubscriptionCode(code) { msg -> notify(msg) }
                                    },
                                    onNotify = notify,
                                )

                                AdminNavTab.BROADCAST -> BroadcastRenewalScreen(
                                    seats = (seatsState as? AdminSeatsUiState.Success)?.seats.orEmpty(),
                                    broadcastConfig = broadcastConfig,
                                    renewalConfig = renewalConfig,
                                    onSaveBroadcast = { cfg, onDone ->
                                        vm.saveBroadcastConfig(cfg) { _, msg ->
                                            onDone()
                                            notify(msg)
                                        }
                                    },
                                    onSaveRenewal = { cfg, onDone ->
                                        vm.saveRenewalConfig(cfg) { _, msg ->
                                            onDone()
                                            notify(msg)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    val activeSuperAdminSeat = selectedSuperAdminSeat
                    if (activeSuperAdminSeat != null) {
                        CustomerSuperAdminDialog(
                            seat = activeSuperAdminSeat,
                            initialConfig = superAdminBySeatId[activeSuperAdminSeat.id],
                            onDismiss = vm::closeCustomerSuperAdmin,
                            onSave = { config, onComplete ->
                                vm.saveCustomerSuperAdmin(activeSuperAdminSeat, config) { _, msg ->
                                    onComplete()
                                    notify(msg)
                                }
                            },
                        )
                    }

                    val activeFeaturesSeat = selectedFeaturesSeat
                    if (activeFeaturesSeat != null) {
                        ClientFeaturesDialog(
                            seat = activeFeaturesSeat,
                            onDismiss = vm::closeSeatFeatures,
                            onSave = { flags, onComplete ->
                                vm.saveSeatFeatures(activeFeaturesSeat, flags) { _, msg ->
                                    onComplete()
                                    notify(msg)
                                }
                            },
                        )
                    }

                    val activeControlCode = selectedControlCodeId?.let { targetId ->
                        subscriptionCodes.firstOrNull { it.id == targetId }
                    }
                    if (activeControlCode != null) {
                        CodeControlPanelDialog(
                            record = activeControlCode,
                            onDismiss = vm::closeCodeControlPanel,
                            onFreeSlot = { installId ->
                                vm.freeSubscriptionCodeSlot(activeControlCode, installId) { msg -> notify(msg) }
                            },
                            onFreeAllSlots = {
                                vm.freeAllSubscriptionCodeSlots(activeControlCode) { msg -> notify(msg) }
                            },
                            onSave = { label, maxDevices, active, flags, ctrlCfg, onComplete ->
                                vm.saveSubscriptionCodeControlPanel(
                                    record = activeControlCode,
                                    label = label,
                                    maxDevices = maxDevices,
                                    active = active,
                                    featureFlags = flags,
                                    controlConfig = ctrlCfg,
                                ) { _, msg ->
                                    onComplete()
                                    notify(msg)
                                }
                            },
                            onNotify = notify,
                        )
                    }
                }
            }
        }
    }
}
