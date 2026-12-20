package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import com.example.data.cloud.ClinicFeatureFlags
import com.example.data.cloud.CloudAuthHelper
import com.example.data.cloud.CloudBroadcastConfig
import com.example.data.cloud.CloudCentralRepository
import com.example.data.cloud.CloudRenewalConfig
import com.example.data.cloud.CloudSeatSessionState
import com.example.data.cloud.CloudSubscriptionCodeState
import com.example.data.cloud.CustomerSuperAdminConfig
import com.example.data.cloud.authStateFlow
import com.example.ui.components.AutoRenewalUpiDialog
import com.example.ui.components.CloudBroadcastBanner
import com.example.ui.components.VisitPhotoTimelineDialog
import com.example.ui.viewmodel.CloudCentralViewModel
import com.example.util.ClinicBackupManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.QrCode2
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ClinicProfileEditorSheet
import com.example.ui.screens.ClinicLoginScreen
import com.example.ui.screens.RxBuilderScreen
import com.example.ui.screens.RxPrintPreviewScreen
import com.example.ui.screens.SavedRecordsScreen
import com.example.ui.screens.SubscriptionLockScreen
import com.example.ui.screens.SubscriptionStatusDialog
import com.example.ui.screens.SuperAdminPanelScreen
import com.example.ui.screens.XRayAnalysisScreen
import com.example.ui.theme.MediRxTheme
import com.example.ui.viewmodel.MediRxTab
import com.example.ui.viewmodel.MediRxViewModel
import com.example.util.RxPrintHelper
import com.example.util.SubscriptionManager
import com.example.util.SubscriptionPlan
import com.example.util.configureAppCheck
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            MediRxTheme {
                MediRxApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediRxApp(
    viewModel: MediRxViewModel = viewModel(),
) {
    val clinicProfile by viewModel.clinicProfile.collectAsStateWithLifecycle()
    val allPrescriptions by viewModel.allPrescriptions.collectAsStateWithLifecycle()
    val savedMedicines by viewModel.savedMedicines.collectAsStateWithLifecycle()
    val protocolTemplates by viewModel.protocolTemplates.collectAsStateWithLifecycle()
    val returningPatientMatch by viewModel.returningPatientMatch.collectAsStateWithLifecycle()
    val filteredPrescriptions by viewModel.filteredPrescriptions.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val previewRecord by viewModel.previewRecord.collectAsStateWithLifecycle()
    val isClinicEditorOpen by viewModel.isClinicEditorOpen.collectAsStateWithLifecycle()
    val isJoinCodeDialogOpen by viewModel.isJoinCodeDialogOpen.collectAsStateWithLifecycle()
    val isMedicalCertificateOpen by viewModel.isMedicalCertificateOpen.collectAsStateWithLifecycle()
    val dietChartRequest by viewModel.dietChartRequest.collectAsStateWithLifecycle()
    val voiceDictationMode by viewModel.voiceDictationMode.collectAsStateWithLifecycle()
    val isPediatricCalculatorOpen by viewModel.isPediatricCalculatorOpen.collectAsStateWithLifecycle()
    val isSuperAdminOpen by viewModel.isSuperAdminOpen.collectAsStateWithLifecycle()
    val reportScanState by viewModel.reportScanState.collectAsStateWithLifecycle()
    val xrayWorkspaceState by viewModel.xrayWorkspaceState.collectAsStateWithLifecycle()
    val xrayScanState by viewModel.xrayScanState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(context) {
        com.example.util.AdminMasterStore.ensureInitialized(context)
        SubscriptionManager.ensureInitialized(context)
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            SubscriptionManager.refresh(context)
        }
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                SubscriptionManager.refresh(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val subscriptionFlow by SubscriptionManager.status.collectAsStateWithLifecycle()
    val subStatus = subscriptionFlow ?: remember(context) { SubscriptionManager.ensureInitialized(context) }

    val appBranding by com.example.util.AdminMasterStore.appBranding.collectAsStateWithLifecycle()
    val dietPresets by com.example.util.AdminMasterStore.dietPresets.collectAsStateWithLifecycle()
    val labTests by com.example.util.AdminMasterStore.labTests.collectAsStateWithLifecycle()
    val quickComplaints by com.example.util.AdminMasterStore.quickComplaints.collectAsStateWithLifecycle()
    val feePresets by com.example.util.AdminMasterStore.feePresets.collectAsStateWithLifecycle()
    val brandLogoBitmap = remember(appBranding.logoBase64) {
        com.example.util.AdminMasterStore.decodeLogoBitmap(appBranding.logoBase64)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var backupRefreshTick by remember { mutableIntStateOf(0) }
    val backupStatus = remember(allPrescriptions.size, backupRefreshTick) {
        ClinicBackupManager.getStatus(context, allPrescriptions.size)
    }
    val snapshotExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val json = ClinicBackupManager.buildSnapshotJson(
                clinic = clinicProfile,
                records = allPrescriptions,
                savedMedicines = savedMedicines,
                customTemplates = protocolTemplates,
            )
            val saved = ClinicBackupManager.writeSnapshotToUri(context, uri, json)
            backupRefreshTick++
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (saved) "Full clinic snapshot backed up safely!" else "Unable to save backup file",
                )
            }
        }
    }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentFirebaseUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser,
    )
    LaunchedEffect(context) {
        CloudAuthHelper.attemptAutoSignIn(context, credentialManager, this)
    }

    var cloudVm by remember { mutableStateOf<CloudCentralViewModel?>(null) }
    var cloudSession by remember { mutableStateOf<CloudSeatSessionState>(CloudSeatSessionState.SignedOut) }
    var cloudSuperAdminConfig by remember { mutableStateOf<CustomerSuperAdminConfig?>(null) }
    var cloudBroadcast by remember { mutableStateOf<CloudBroadcastConfig?>(null) }
    var cloudRenewal by remember { mutableStateOf<CloudRenewalConfig?>(null) }
    var cloudCodeState by remember { mutableStateOf<CloudSubscriptionCodeState?>(null) }

    val activeFirebaseUser = currentFirebaseUser
    if (activeFirebaseUser != null) {
        key(activeFirebaseUser.uid) {
            val app = context.applicationContext as Application
            val vm: CloudCentralViewModel = viewModel(
                key = activeFirebaseUser.uid,
                factory = viewModelFactory {
                    initializer {
                        CloudCentralViewModel(
                            repository = CloudCentralRepository(app),
                            currentUserId = activeFirebaseUser.uid,
                            currentUserEmail = activeFirebaseUser.email.orEmpty(),
                            currentEmailVerified = activeFirebaseUser.isEmailVerified,
                        )
                    }
                },
            )
            val liveSession by vm.sessionState.collectAsStateWithLifecycle()
            val liveSuperAdmin by vm.customerSuperAdminConfig.collectAsStateWithLifecycle()
            val liveBroadcast by vm.broadcastConfig.collectAsStateWithLifecycle()
            val liveRenewal by vm.renewalConfig.collectAsStateWithLifecycle()
            val liveCodeState by vm.activeCodeState.collectAsStateWithLifecycle()
            LaunchedEffect(vm, subStatus.activeCodeHash) {
                vm.setActiveCodeHash(subStatus.activeCodeHash)
            }
            LaunchedEffect(vm, liveSession, liveSuperAdmin, liveBroadcast, liveRenewal, liveCodeState) {
                cloudVm = vm
                cloudSession = liveSession
                cloudSuperAdminConfig = liveSuperAdmin
                cloudBroadcast = liveBroadcast
                cloudRenewal = liveRenewal
                cloudCodeState = liveCodeState
            }
        }
    } else {
        LaunchedEffect(Unit) {
            cloudVm = null
            cloudSession = CloudSeatSessionState.SignedOut
            cloudSuperAdminConfig = null
            cloudBroadcast = null
            cloudRenewal = null
            cloudCodeState = null
            SubscriptionManager.clearCodeControlOverride(context)
        }
    }

    val cloudUiPrefs = remember(context) {
        context.getSharedPreferences("medirx_cloud_ui_prefs", Context.MODE_PRIVATE)
    }
    var dismissedBroadcastRev by remember {
        mutableStateOf(cloudUiPrefs.getLong("dismissed_broadcast_rev", -1L))
    }
    var dismissedCodeNoticeSig by remember {
        mutableStateOf(cloudUiPrefs.getString("dismissed_code_notice_sig", "") ?: "")
    }
    var lastAppliedCodeBrandingSig by remember { mutableStateOf("") }
    var isRenewalUpiDialogOpen by remember { mutableStateOf(false) }

    LaunchedEffect(cloudCodeState, subStatus.installId, subStatus.activeCodeHash) {
        val codeState = cloudCodeState
        if (codeState == null || subStatus.activeCodeHash.isBlank()) {
            SubscriptionManager.clearCodeControlOverride(context)
            return@LaunchedEffect
        }
        val ctrl = codeState.parsedControl()
        val lockedReason = when {
            codeState.isRevoked -> "This subscription code has been revoked by Owner."
            codeState.targetHex == SubscriptionManager.UNIVERSAL_TARGET &&
                !codeState.activeInstallIds.contains(subStatus.installId) ->
                "This device slot was removed by Owner. Activate a valid code."
            else -> ""
        }
        SubscriptionManager.applyCodeControlOverride(
            context = context,
            codeHash = codeState.codeHash.ifBlank { codeState.id },
            lockedReason = lockedReason,
            overrideExpiresAtMs = ctrl.overrideExpiresAtMs,
        )
        val hasBranding = listOf(
            ctrl.appName,
            ctrl.clinicName,
            ctrl.doctorName,
            ctrl.qualification,
            ctrl.registrationNo,
            ctrl.contactNumber,
            ctrl.address,
        ).any { it.isNotBlank() }
        if (hasBranding) {
            val brandingSig = "${codeState.id}|${ctrl.appName}|${ctrl.clinicName}|${ctrl.doctorName}|${ctrl.qualification}|${ctrl.registrationNo}|${ctrl.contactNumber}|${ctrl.address}"
            if (brandingSig != lastAppliedCodeBrandingSig) {
                lastAppliedCodeBrandingSig = brandingSig
                viewModel.applyCodeBrandingOverride(context, ctrl)
            }
        }
    }

    LaunchedEffect(cloudRenewal, subStatus.isUnlocked, subStatus.isLifetime, subStatus.remainingDays) {
        val rn = cloudRenewal ?: return@LaunchedEffect
        if (!rn.enabled || rn.upiId.isBlank()) return@LaunchedEffect
        if (!subStatus.isUnlocked || subStatus.isLifetime) return@LaunchedEffect
        if (subStatus.remainingDays in 0..rn.daysBeforeExpiry) {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val lastShownDay = cloudUiPrefs.getString("renewal_popup_last_day", "")
            if (lastShownDay != todayKey) {
                cloudUiPrefs.edit().putString("renewal_popup_last_day", todayKey).apply()
                isRenewalUpiDialogOpen = true
            }
        }
    }

    var isClinicUnlocked by remember {
        mutableStateOf(!com.example.util.ClinicAuthManager.isConfigured(context))
    }
    var isSuperAdminUnlocked by remember { mutableStateOf(false) }
    var isSubscriptionDialogOpen by remember { mutableStateOf(false) }
    var visitPhotosTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastCloudAutoUnlockedUid by remember { mutableStateOf<String?>(null) }
    var lastAppliedOwnerSig by remember { mutableStateOf("") }
    var lastAppliedOwnerDataSig by remember { mutableStateOf("") }
    var lastPushedCustomerSig by remember { mutableStateOf("") }

    val featureFlags = remember(cloudSession, cloudCodeState) {
        val activeSeat = (cloudSession as? CloudSeatSessionState.ActiveCustomer)?.seat
        val seatFlags = if (activeSeat != null) ClinicFeatureFlags.fromJson(activeSeat.featuresJson)
        else ClinicFeatureFlags.ALL_ENABLED
        val codeFlags = cloudCodeState?.let { ClinicFeatureFlags.fromJson(it.featuresJson) }
            ?: ClinicFeatureFlags.ALL_ENABLED
        seatFlags.mergedWith(codeFlags)
    }

    val isSuperAdminAllowed = ((cloudSession !is CloudSeatSessionState.ActiveCustomer) ||
        (cloudSuperAdminConfig?.superAdminEnabled != false)) &&
        (cloudCodeState?.parsedControl()?.superAdminEnabled != false) &&
        featureFlags.superAdmin

    LaunchedEffect(isSuperAdminAllowed) {
        if (!isSuperAdminAllowed && (isSuperAdminOpen || isSuperAdminUnlocked)) {
            isSuperAdminUnlocked = false
            viewModel.closeSuperAdmin()
        }
    }

    LaunchedEffect(
        featureFlags,
        activeTab,
        isClinicEditorOpen,
        isJoinCodeDialogOpen,
        dietChartRequest,
        isPediatricCalculatorOpen,
        visitPhotosTarget,
    ) {
        if (activeTab == MediRxTab.XRAY_ANALYSIS && !featureFlags.xrayAi) {
            viewModel.selectTab(MediRxTab.RX_BUILDER)
        }
        if (activeTab == MediRxTab.SAVED_RECORDS && !featureFlags.savedRecords) {
            viewModel.selectTab(MediRxTab.RX_BUILDER)
        }
        if (isClinicEditorOpen && !featureFlags.clinicSettings) {
            viewModel.closeClinicEditor()
        }
        if (isJoinCodeDialogOpen && !featureFlags.cloudJoinSync) {
            viewModel.closeJoinCodeDialog()
        }
        if (dietChartRequest != null && !featureFlags.dietChart) {
            viewModel.closeDietChart()
        }
        if (isPediatricCalculatorOpen && !featureFlags.pediatricCalc) {
            viewModel.closePediatricCalculator()
        }
        if (visitPhotosTarget != null && !featureFlags.visitPhotos) {
            visitPhotosTarget = null
        }
    }

    LaunchedEffect(cloudSuperAdminConfig) {
        val cfg = cloudSuperAdminConfig ?: return@LaunchedEffect
        if (cfg.updatedBy == "owner") {
            val sig = "${cfg.updatedAt?.seconds ?: 0}:${cfg.updatedAt?.nanoseconds ?: 0}|${cfg.appName}|${cfg.clinicName}|${cfg.doctorName}|${cfg.qualification}|${cfg.registrationNo}|${cfg.contactNumber}|${cfg.address}|${cfg.mastersJson.hashCode()}"
            if (sig != lastAppliedOwnerSig) {
                lastAppliedOwnerSig = sig
                lastAppliedOwnerDataSig = "${cfg.appName.trim()}|${cfg.clinicName.trim()}|${cfg.doctorName.trim()}|${cfg.qualification.trim()}|${cfg.registrationNo.trim()}|${cfg.contactNumber.trim()}|${cfg.address.trim()}|${cfg.mastersJson}"
                viewModel.applyCloudSuperAdminConfig(context, cfg)
                viewModel.showAdminSnackbar("Clinic settings & masters synced from MediRx Central!")
            }
        }
    }

    val todayIsoForSync = remember { RxPrintHelper.todayIso() }
    LaunchedEffect(
        cloudVm,
        cloudSession,
        allPrescriptions,
        clinicProfile,
        appBranding.appName,
        savedMedicines,
        protocolTemplates,
        dietPresets,
        labTests,
        quickComplaints,
        feePresets,
    ) {
        val activeCustomer = cloudSession as? CloudSeatSessionState.ActiveCustomer ?: return@LaunchedEffect
        val vm = cloudVm ?: return@LaunchedEffect
        delay(1200L)
        val mastersJson = com.example.util.AdminMasterStore.exportMastersJson(
            savedMedicines = savedMedicines,
            protocolTemplates = protocolTemplates,
        )
        val cleanClinic = clinicProfile.clinicName.trim()
        val cleanDoc = clinicProfile.doctorName.trim()
        val cleanQual = clinicProfile.qualification.trim()
        val cleanReg = clinicProfile.registrationNo.trim()
        val cleanPhone = clinicProfile.contactNumber.trim()
        val cleanAddr = clinicProfile.address.trim()
        val cleanApp = appBranding.appName.trim()

        val ownerComparableSig = "$cleanApp|$cleanClinic|$cleanDoc|$cleanQual|$cleanReg|$cleanPhone|$cleanAddr|$mastersJson"
        if (ownerComparableSig == lastAppliedOwnerDataSig) {
            return@LaunchedEffect
        }

        val todayVisits = allPrescriptions.count { it.dateIso == todayIsoForSync }
        val totalFees = allPrescriptions.sumOf { it.consultationFee.toDouble().coerceAtLeast(0.0) }
        val fullSig = "$ownerComparableSig|${allPrescriptions.size}|$todayVisits|$totalFees|${dietPresets.size}|${labTests.size}|${quickComplaints.size}|${feePresets.size}"
        if (fullSig == lastPushedCustomerSig) {
            return@LaunchedEffect
        }
        lastPushedCustomerSig = fullSig

        vm.syncCustomerSuperAdmin(
            seatId = activeCustomer.seat.id,
            customerEmail = activeCustomer.email,
            config = CustomerSuperAdminConfig(
                seatId = activeCustomer.seat.id,
                customerEmail = activeCustomer.email,
                superAdminEnabled = cloudSuperAdminConfig?.superAdminEnabled ?: true,
                appName = cleanApp,
                clinicName = cleanClinic,
                doctorName = cleanDoc,
                qualification = cleanQual,
                registrationNo = cleanReg,
                contactNumber = cleanPhone,
                address = cleanAddr,
                totalPatients = allPrescriptions.size,
                todayVisits = todayVisits,
                totalFees = totalFees,
                medicinesCount = savedMedicines.size,
                templatesCount = protocolTemplates.size,
                dietsCount = dietPresets.size,
                labsCount = labTests.size,
                complaintsCount = quickComplaints.size,
                feesCount = feePresets.size,
                mastersJson = mastersJson,
                updatedBy = "customer",
                updatedByUid = activeCustomer.uid,
            ),
        )
    }

    LaunchedEffect(cloudSession) {
        when (val session = cloudSession) {
            is CloudSeatSessionState.OwnerMaster -> {
                SubscriptionManager.applyCloudLicenseOverride(
                    context = context,
                    email = session.email,
                    planCode = SubscriptionPlan.LIFETIME.code,
                    expiresAtMs = Long.MAX_VALUE,
                    isOwnerMaster = true,
                )
                if (lastCloudAutoUnlockedUid != session.uid) {
                    lastCloudAutoUnlockedUid = session.uid
                    isClinicUnlocked = true
                }
            }
            is CloudSeatSessionState.ActiveCustomer -> {
                SubscriptionManager.applyCloudLicenseOverride(
                    context = context,
                    email = session.email,
                    planCode = session.seat.planCode,
                    expiresAtMs = session.seat.expiresAtMillis,
                    isOwnerMaster = false,
                )
                if (lastCloudAutoUnlockedUid != session.uid) {
                    lastCloudAutoUnlockedUid = session.uid
                    isClinicUnlocked = true
                    val seatClinic = session.seat.clinicName.trim()
                    if (seatClinic.isNotBlank() &&
                        (clinicProfile.clinicName.isBlank() || clinicProfile.clinicName == "MediRx Care Clinic")
                    ) {
                        viewModel.saveClinicProfile(clinicProfile.copy(clinicName = seatClinic))
                    }
                }
            }
            is CloudSeatSessionState.LockedCustomer -> {
                SubscriptionManager.applyCloudLicenseOverride(
                    context = context,
                    email = session.email,
                    planCode = session.seat.planCode,
                    expiresAtMs = session.seat.expiresAtMillis,
                    isOwnerMaster = false,
                    lockedReason = session.reason,
                )
                lastCloudAutoUnlockedUid = null
            }
            CloudSeatSessionState.SignedOut,
            is CloudSeatSessionState.UnregisteredCustomer -> {
                SubscriptionManager.clearCloudLicenseOverride(context)
                lastCloudAutoUnlockedUid = null
            }
            is CloudSeatSessionState.Checking,
            is CloudSeatSessionState.Error -> Unit
        }
    }

    var lastTrialLedgerCheckedUid by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activeFirebaseUser?.uid, cloudSession) {
        val fbUser = activeFirebaseUser
        if (fbUser == null) {
            lastTrialLedgerCheckedUid = null
            return@LaunchedEffect
        }
        if (cloudSession !is CloudSeatSessionState.UnregisteredCustomer) return@LaunchedEffect
        if (lastTrialLedgerCheckedUid == fbUser.uid) return@LaunchedEffect
        lastTrialLedgerCheckedUid = fbUser.uid

        val currentSub = SubscriptionManager.ensureInitialized(context)
        val hasActivePaidLocalKey = currentSub.isUnlocked &&
            currentSub.plan != SubscriptionPlan.TRIAL &&
            currentSub.plan != SubscriptionPlan.EXPIRED
        if (hasActivePaidLocalKey) return@LaunchedEffect

        val devHash = SubscriptionManager.deviceFingerprintHash(context)
        val ledgerRes = CloudCentralRepository(context).claimOrRestoreTrialLedger(
            deviceHash = devHash,
            installId = currentSub.installId,
            localTrialStartedAtMs = if (currentSub.trialClaimRequired) 0L else currentSub.trialStartedAtMs,
            localExpiresAtMs = if (currentSub.trialClaimRequired) 0L else currentSub.expiresAtMs,
        )
        if (ledgerRes.success) {
            val shouldApply = currentSub.trialClaimRequired ||
                currentSub.trialStartedAtMs <= 0L ||
                ledgerRes.trialStartedAtMs < currentSub.trialStartedAtMs ||
                ledgerRes.expiresAtMs < currentSub.expiresAtMs
            if (shouldApply) {
                val updated = SubscriptionManager.applyCloudTrialLedger(
                    context = context,
                    trialStartedAtMs = ledgerRes.trialStartedAtMs,
                    expiresAtMs = ledgerRes.expiresAtMs,
                    ledgerMessage = ledgerRes.message,
                )
                if (updated.isUnlocked) {
                    viewModel.showAdminSnackbar("7-Day Free Trial verified (${updated.remainingDays}d active)!")
                } else if (ledgerRes.message.isNotBlank()) {
                    viewModel.showAdminSnackbar(ledgerRes.message)
                }
            }
        } else if (ledgerRes.message.isNotBlank()) {
            SubscriptionManager.setTrialLedgerMessage(context, ledgerRes.message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val pushWorkspaceToCloud: (() -> Unit)? = remember(cloudVm, cloudSession, clinicProfile.clinicName, allPrescriptions.size) {
        val vm = cloudVm
        when (val session = cloudSession) {
            is CloudSeatSessionState.ActiveCustomer -> {
                {
                    coroutineScope.launch {
                        val json = viewModel.exportWorkspaceSnapshotJson()
                        vm?.pushWorkspace(
                            seatId = session.seat.id,
                            customerEmail = session.email,
                            clinicName = session.seat.clinicName.ifBlank { clinicProfile.clinicName },
                            backupJson = json,
                            recordCount = allPrescriptions.size,
                        ) { _, msg ->
                            viewModel.showAdminSnackbar(msg)
                        }
                    }
                }
            }
            is CloudSeatSessionState.OwnerMaster -> {
                {
                    coroutineScope.launch {
                        val json = viewModel.exportWorkspaceSnapshotJson()
                        vm?.pushWorkspace(
                            seatId = "owner_${session.uid}",
                            customerEmail = session.email,
                            clinicName = clinicProfile.clinicName,
                            backupJson = json,
                            recordCount = allPrescriptions.size,
                        ) { _, msg ->
                            viewModel.showAdminSnackbar(msg)
                        }
                    }
                }
            }
            else -> null
        }
    }

    val pullWorkspaceFromCloud: (() -> Unit)? = remember(cloudVm, cloudSession) {
        val vm = cloudVm
        when (val session = cloudSession) {
            is CloudSeatSessionState.ActiveCustomer -> {
                {
                    vm?.pullWorkspace(session.seat.id) { ok, json, msg ->
                        if (ok && !json.isNullOrBlank()) {
                            coroutineScope.launch {
                                val res = viewModel.importWorkspaceSnapshotJson(json)
                                viewModel.showAdminSnackbar(
                                    if (res.isSuccess) "Restored ${res.getOrDefault(0)} Rx records from Cloud!"
                                    else res.exceptionOrNull()?.localizedMessage ?: "Import failed",
                                )
                            }
                        } else {
                            viewModel.showAdminSnackbar(msg)
                        }
                    }
                }
            }
            is CloudSeatSessionState.OwnerMaster -> {
                {
                    vm?.pullWorkspace("owner_${session.uid}") { ok, json, msg ->
                        if (ok && !json.isNullOrBlank()) {
                            coroutineScope.launch {
                                val res = viewModel.importWorkspaceSnapshotJson(json)
                                viewModel.showAdminSnackbar(
                                    if (res.isSuccess) "Restored ${res.getOrDefault(0)} Rx records from Owner Cloud!"
                                    else res.exceptionOrNull()?.localizedMessage ?: "Import failed",
                                )
                            }
                        } else {
                            viewModel.showAdminSnackbar(msg)
                        }
                    }
                }
            }
            else -> null
        }
    }

    if (isSuperAdminAllowed && isSuperAdminOpen && isSuperAdminUnlocked) {
        SuperAdminPanelScreen(
            clinicProfile = clinicProfile,
            allPrescriptions = allPrescriptions,
            savedMedicines = savedMedicines,
            protocolTemplates = protocolTemplates,
            onClose = {
                isSuperAdminUnlocked = false
                viewModel.closeSuperAdmin()
            },
            onLockClinic = {
                isSuperAdminUnlocked = false
                viewModel.closeSuperAdmin()
                isClinicUnlocked = false
            },
            onSaveClinicProfile = viewModel::saveClinicProfile,
            onEditPrescription = { rec ->
                isSuperAdminUnlocked = false
                viewModel.closeSuperAdmin()
                viewModel.editRecord(rec)
            },
            onPreviewPrescription = { rec ->
                isSuperAdminUnlocked = false
                viewModel.closeSuperAdmin()
                viewModel.openPrintPreview(rec)
            },
            onDeletePrescription = viewModel::deleteRecord,
            onClearAllPrescriptions = viewModel::clearAllPrescriptions,
            onSaveMedicine = viewModel::saveAdminMedicine,
            onDeleteMedicine = viewModel::deleteAdminMedicine,
            onSaveTemplate = viewModel::saveAdminProtocolTemplate,
            onDeleteTemplate = viewModel::deleteAdminProtocolTemplate,
            onRestoreStarterTemplates = viewModel::restoreDefaultProtocolTemplates,
            onOpenJoinCodeSync = {
                isSuperAdminUnlocked = false
                viewModel.closeSuperAdmin()
                viewModel.openJoinCodeDialog()
            },
            onNotify = viewModel::showAdminSnackbar,
        )
        return
    }

    // 7-day trial expired or clock tampered -> auto-lock the workspace
    if (!subStatus.isUnlocked) {
        Box(modifier = Modifier.fillMaxSize()) {
            SubscriptionLockScreen(
                clinicName = clinicProfile.clinicName,
                status = subStatus,
                onActivated = { _, msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onExportBackupSnapshot = {
                    snapshotExportLauncher.launch(ClinicBackupManager.defaultSnapshotFileName())
                },
                cloudSession = cloudSession,
                signedInEmail = activeFirebaseUser?.email,
                onNotify = viewModel::showAdminSnackbar,
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
        return
    }

    if (!isClinicUnlocked) {
        Box(modifier = Modifier.fillMaxSize()) {
            ClinicLoginScreen(
                clinicName = clinicProfile.clinicName,
                onAuthenticated = {
                    isSuperAdminUnlocked = false
                    isClinicUnlocked = true
                },
                cloudSession = cloudSession,
                signedInEmail = activeFirebaseUser?.email,
                onNotify = viewModel::showAdminSnackbar,
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
        return
    }

    val todayIso = remember { RxPrintHelper.todayIso() }
    val todayRecords = remember(allPrescriptions, todayIso) {
        allPrescriptions.filter { it.dateIso == todayIso }
    }
    val todayCount = todayRecords.size
    val todayCashTotal = remember(todayRecords) {
        todayRecords
            .filter { it.paymentMode == com.example.data.model.PaymentMode.CASH }
            .sumOf { it.consultationFee }
    }
    val todayUpiTotal = remember(todayRecords) {
        todayRecords
            .filter { it.paymentMode == com.example.data.model.PaymentMode.UPI }
            .sumOf { it.consultationFee }
    }
    val todayCollectionTotal = todayCashTotal + todayUpiTotal

    // Super Admin Panel is already handled at the top level of MediRxApp (including when expired).

    if (isSuperAdminAllowed && isSuperAdminOpen && !isSuperAdminUnlocked) {
        com.example.ui.components.SuperAdminPinGateDialog(
            onDismiss = {
                isSuperAdminUnlocked = false
                viewModel.closeSuperAdmin()
            },
            onUnlocked = {
                isSuperAdminUnlocked = true
            },
        )
    }

    // Full-screen A4 Print Preview overlay
    val currentPreview = previewRecord
    if (currentPreview != null) {
        RxPrintPreviewScreen(
            clinicProfile = clinicProfile,
            record = currentPreview,
            featureFlags = featureFlags,
            onTogglePrintHeader = viewModel::togglePrintHeader,
            onTogglePrintFooter = viewModel::togglePrintFooter,
            onClose = viewModel::closePrintPreview,
            onPrintError = { err ->
                coroutineScope.launch { snackbarHostState.showSnackbar(err) }
            },
        )
        return
    }

    BackHandler(enabled = activeTab != MediRxTab.RX_BUILDER) {
        viewModel.selectTab(MediRxTab.RX_BUILDER)
    }

    val activePatientContextSummary = remember(
        formState.patientName,
        formState.ageValue,
        formState.ageUnit,
        formState.gender,
        formState.complaints,
    ) {
        buildList {
            if (formState.patientName.isNotBlank()) add(formState.patientName.trim())
            if (formState.ageValue.isNotBlank()) add("${formState.ageValue.trim()} ${formState.ageUnit.label}")
            val complaints = formState.complaints.mapNotNull { it.text.trim().takeIf(String::isNotEmpty) }
            if (complaints.isNotEmpty()) add(complaints.take(2).joinToString(", "))
        }.joinToString(" · ")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useSplitPane = maxWidth >= 900.dp
        val useNavigationRail = maxWidth >= 600.dp && !useSplitPane

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (brandLogoBitmap != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = brandLogoBitmap.asImageBitmap(),
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            Column {
                                val primaryTitle = if (appBranding.appName.isNotBlank() &&
                                    appBranding.appName != com.example.util.AppBranding.DEFAULT_APP_NAME
                                ) {
                                    appBranding.appName
                                } else {
                                    clinicProfile.clinicName.ifBlank { appBranding.appName }
                                }
                                Text(
                                    text = primaryTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                val cleanDocName = clinicProfile.doctorName.trim().let { name ->
                                    when {
                                        name.isEmpty() -> ""
                                        name.startsWith("dr.", ignoreCase = true) || name.startsWith("dr ", ignoreCase = true) -> name
                                        else -> "Dr. $name"
                                    }
                                }
                                val subtitleText = listOf(cleanDocName, clinicProfile.qualification.trim())
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        if (featureFlags.cloudJoinSync) {
                            FilledTonalButton(
                                onClick = viewModel::openJoinCodeDialog,
                                modifier = Modifier.padding(end = 4.dp).testTag("top_bar_join_code_button"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudSync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cloud Sync", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (isSuperAdminAllowed) {
                            IconButton(
                                onClick = viewModel::openSuperAdmin,
                                modifier = Modifier.testTag("top_bar_super_admin_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = stringResource(R.string.cd_super_admin),
                                )
                            }
                        }
                        if (featureFlags.clinicSettings) {
                            IconButton(
                                onClick = viewModel::openClinicEditor,
                                modifier = Modifier.testTag("top_bar_edit_clinic_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Business,
                                    contentDescription = stringResource(R.string.edit_clinic_info),
                                )
                            }
                        }
                        IconButton(
                            onClick = { isClinicUnlocked = false },
                            modifier = Modifier.testTag("top_bar_lock_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = stringResource(R.string.cd_lock_clinic),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                val showNavTabs = featureFlags.xrayAi || featureFlags.savedRecords
                if (!useNavigationRail && !useSplitPane && showNavTabs) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        NavigationBarItem(
                            selected = activeTab == MediRxTab.RX_BUILDER,
                            onClick = { viewModel.selectTab(MediRxTab.RX_BUILDER) },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == MediRxTab.RX_BUILDER) {
                                        Icons.Filled.EditNote
                                    } else {
                                        Icons.Outlined.EditNote
                                    },
                                    contentDescription = stringResource(R.string.nav_rx_builder),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_rx_builder)) },
                            modifier = Modifier.testTag("nav_tab_rx_builder"),
                        )
                        if (featureFlags.xrayAi) {
                            NavigationBarItem(
                                selected = activeTab == MediRxTab.XRAY_ANALYSIS,
                                onClick = { viewModel.selectTab(MediRxTab.XRAY_ANALYSIS) },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == MediRxTab.XRAY_ANALYSIS) {
                                            Icons.Filled.Biotech
                                        } else {
                                            Icons.Outlined.Biotech
                                        },
                                        contentDescription = stringResource(R.string.nav_xray_ai),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_xray_ai)) },
                                modifier = Modifier.testTag("nav_tab_xray_ai"),
                            )
                        }
                        if (featureFlags.savedRecords) {
                            NavigationBarItem(
                                selected = activeTab == MediRxTab.SAVED_RECORDS,
                                onClick = { viewModel.selectTab(MediRxTab.SAVED_RECORDS) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (allPrescriptions.isNotEmpty()) {
                                                Badge { Text(allPrescriptions.size.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (activeTab == MediRxTab.SAVED_RECORDS) {
                                                Icons.Filled.FolderShared
                                            } else {
                                                Icons.Outlined.FolderShared
                                            },
                                            contentDescription = stringResource(R.string.nav_saved_records),
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_saved_records)) },
                                modifier = Modifier.testTag("nav_tab_saved_records"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Live 7-Day Trial / Pro Subscription Status Strip
                val isTrialUrgent = subStatus.plan == SubscriptionPlan.TRIAL && subStatus.remainingDays <= 2
                Surface(
                    onClick = { isSubscriptionDialogOpen = true },
                    color = when {
                        isTrialUrgent -> MaterialTheme.colorScheme.tertiaryContainer
                        subStatus.plan == SubscriptionPlan.TRIAL -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isTrialUrgent) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subscription_status_strip"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (subStatus.plan == SubscriptionPlan.TRIAL) Icons.Filled.Schedule else Icons.Filled.Verified,
                            contentDescription = null,
                            tint = if (isTrialUrgent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = subStatus.statusTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        val canShowQuickRenew = cloudRenewal?.let { it.enabled && it.upiId.isNotBlank() } == true && !subStatus.isLifetime
                        if (canShowQuickRenew) {
                            Surface(
                                onClick = { isRenewalUpiDialogOpen = true },
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFD97706),
                                modifier = Modifier.testTag("strip_renew_upi_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.QrCode2,
                                        contentDescription = "Renew via UPI",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Renew UPI",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (subStatus.plan == SubscriptionPlan.TRIAL) "Activate Key" else "Pro Status",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
                val activeBroadcast = cloudBroadcast
                if (activeBroadcast != null &&
                    activeBroadcast.appliesToEmail(activeFirebaseUser?.email) &&
                    activeBroadcast.revision != dismissedBroadcastRev
                ) {
                    CloudBroadcastBanner(
                        broadcast = activeBroadcast,
                        onActionClick = { actionTarget ->
                            if (actionTarget.equals("RENEWAL_POPUP", ignoreCase = true)) {
                                if (cloudRenewal?.upiId?.isNotBlank() == true) {
                                    isRenewalUpiDialogOpen = true
                                } else {
                                    isSubscriptionDialogOpen = true
                                }
                            } else {
                                try {
                                    val url = if (actionTarget.startsWith("http://") || actionTarget.startsWith("https://")) {
                                        actionTarget
                                    } else {
                                        "https://$actionTarget"
                                    }
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                } catch (_: Exception) {
                                    viewModel.showAdminSnackbar("Unable to open link.")
                                }
                            }
                        },
                        onDismiss = {
                            dismissedBroadcastRev = activeBroadcast.revision
                            cloudUiPrefs.edit().putLong("dismissed_broadcast_rev", activeBroadcast.revision).apply()
                        },
                    )
                }
                val activeCodeCtrl = cloudCodeState?.parsedControl()
                val codeNoticeSig = if (activeCodeCtrl != null &&
                    activeCodeCtrl.codeNoticeActive &&
                    (activeCodeCtrl.codeNoticeTitle.isNotBlank() || activeCodeCtrl.codeNoticeMessage.isNotBlank())
                ) {
                    "${cloudCodeState?.id}|${activeCodeCtrl.codeNoticeTitle}|${activeCodeCtrl.codeNoticeMessage}"
                } else {
                    ""
                }
                if (activeCodeCtrl != null && codeNoticeSig.isNotEmpty() && codeNoticeSig != dismissedCodeNoticeSig) {
                    Surface(
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("cloud_code_notice_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Code Notice",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(20.dp).padding(top = 2.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeCodeCtrl.codeNoticeTitle.ifBlank { "License Code Notice" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                )
                                if (activeCodeCtrl.codeNoticeMessage.isNotBlank()) {
                                    Text(
                                        text = activeCodeCtrl.codeNoticeMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF334155),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    dismissedCodeNoticeSig = codeNoticeSig
                                    cloudUiPrefs.edit().putString("dismissed_code_notice_sig", codeNoticeSig).apply()
                                },
                                modifier = Modifier.size(32.dp).testTag("code_notice_dismiss_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss Code Notice",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                if (backupStatus.isDue && featureFlags.backupExport) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_backup_reminder_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (backupStatus.daysSinceLastBackup == null) {
                                        "Clinic Data Backup Recommended (${allPrescriptions.size} Rx)"
                                    } else {
                                        "Weekly Backup Due (${backupStatus.daysSinceLastBackup} days since last backup)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = "1-tap full snapshot (patients, templates & clinic settings)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Button(
                                onClick = {
                                    snapshotExportLauncher.launch(ClinicBackupManager.defaultSnapshotFileName())
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("one_tap_backup_now_button"),
                            ) {
                                Text("Backup", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = {
                                    ClinicBackupManager.snoozeReminder(context)
                                    backupRefreshTick++
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("snooze_backup_reminder_button"),
                            ) {
                                Text("Later", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val showNavRailTabs = featureFlags.xrayAi || featureFlags.savedRecords
                if (useNavigationRail && showNavRailTabs) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NavigationRailItem(
                            selected = activeTab == MediRxTab.RX_BUILDER,
                            onClick = { viewModel.selectTab(MediRxTab.RX_BUILDER) },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == MediRxTab.RX_BUILDER) {
                                        Icons.Filled.EditNote
                                    } else {
                                        Icons.Outlined.EditNote
                                    },
                                    contentDescription = stringResource(R.string.nav_rx_builder),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_rx_builder)) },
                            modifier = Modifier.testTag("nav_rail_rx_builder"),
                        )
                        if (featureFlags.xrayAi) {
                            NavigationRailItem(
                                selected = activeTab == MediRxTab.XRAY_ANALYSIS,
                                onClick = { viewModel.selectTab(MediRxTab.XRAY_ANALYSIS) },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == MediRxTab.XRAY_ANALYSIS) {
                                            Icons.Filled.Biotech
                                        } else {
                                            Icons.Outlined.Biotech
                                        },
                                        contentDescription = stringResource(R.string.nav_xray_ai),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_xray_ai)) },
                                modifier = Modifier.testTag("nav_rail_xray_ai"),
                            )
                        }
                        if (featureFlags.savedRecords) {
                            NavigationRailItem(
                                selected = activeTab == MediRxTab.SAVED_RECORDS,
                                onClick = { viewModel.selectTab(MediRxTab.SAVED_RECORDS) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (allPrescriptions.isNotEmpty()) {
                                                Badge { Text(allPrescriptions.size.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (activeTab == MediRxTab.SAVED_RECORDS) {
                                                Icons.Filled.FolderShared
                                            } else {
                                                Icons.Outlined.FolderShared
                                            },
                                            contentDescription = stringResource(R.string.nav_saved_records),
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_saved_records)) },
                                modifier = Modifier.testTag("nav_rail_saved_records"),
                            )
                        }
                    }
                }

                if (useSplitPane) {
                    if (activeTab == MediRxTab.XRAY_ANALYSIS && featureFlags.xrayAi) {
                        Box(modifier = Modifier.weight(1.35f)) {
                            XRayAnalysisScreen(
                                clinicProfile = clinicProfile,
                                currentPatientName = formState.patientName,
                                currentPatientSummary = activePatientContextSummary,
                                selectedUri = xrayWorkspaceState.selectedUri,
                                selectedFileName = xrayWorkspaceState.selectedFileName,
                                selectedRegion = xrayWorkspaceState.selectedRegion,
                                clinicalNotes = xrayWorkspaceState.clinicalNotes,
                                scanState = xrayScanState,
                                onSelectXRayFile = viewModel::selectXRayFile,
                                onClearXRay = viewModel::clearXRaySelection,
                                onSelectRegion = viewModel::selectXRayRegion,
                                onClinicalNotesChange = viewModel::updateXRayClinicalNotes,
                                onAnalyzeXRay = viewModel::analyzeSelectedXRay,
                                onApplyResultToRx = viewModel::applyXRayResultToRx,
                                onNotify = viewModel::showAdminSnackbar,
                            )
                        }
                    } else {
                    Box(modifier = Modifier.weight(1.35f)) {
                        RxBuilderScreen(
                            clinicProfile = clinicProfile,
                            formState = formState,
                            savedMedicines = savedMedicines,
                            protocolTemplates = protocolTemplates,
                            returningPatientMatch = returningPatientMatch,
                            reportScanState = reportScanState,
                            onAddAttachments = viewModel::addAndAnalyzeAttachments,
                            onRemoveAttachment = viewModel::removeAttachedReport,
                            onReanalyzeAttachments = viewModel::analyzeAllAttachedReports,
                            onClearAttachments = viewModel::clearAttachedReports,
                            onDismissReportScan = viewModel::dismissReportScanState,
                            onAddReportFindingToRx = viewModel::applyReportFindingToRx,
                            onReapplyReportToRx = viewModel::reapplyLastReportToRx,
                            onAttachReportSummaryToRx = viewModel::attachReportSummaryToRx,
                            onAnalyzeManualReportText = viewModel::analyzeManualReportText,
                            onEditClinicClick = viewModel::openClinicEditor,
                            onToggleHideHeader = viewModel::toggleWorkspaceHeader,
                            onRxIdChange = viewModel::updateRxId,
                            onDateIsoChange = viewModel::updateDateIso,
                            onFollowUpDateIsoChange = viewModel::updateFollowUpDateIso,
                            onSetFollowUpAfterDays = viewModel::setFollowUpAfterDays,
                            onPatientNameChange = viewModel::updatePatientName,
                            onAgeValueChange = viewModel::updateAgeValue,
                            onAgeUnitChange = viewModel::updateAgeUnit,
                            onGenderChange = viewModel::updateGender,
                            onPhoneChange = viewModel::updatePhone,
                            onAddressChange = viewModel::updateAddress,
                            onBloodPressureChange = viewModel::updateBloodPressure,
                            onWeightChange = viewModel::updateWeight,
                            onPulseChange = viewModel::updatePulse,
                            onSpo2Change = viewModel::updateSpo2,
                            onAddComplaint = viewModel::addComplaintRow,
                            onRemoveComplaint = viewModel::removeComplaintRow,
                            onUpdateComplaint = viewModel::updateComplaint,
                            onAddQuickComplaint = viewModel::addQuickComplaint,
                            onDiagnosisChange = viewModel::updateDiagnosis,
                            onToggleLabTest = viewModel::toggleLabTest,
                            onCustomLabTestInputChange = viewModel::updateCustomLabTestInput,
                            onAddCustomLabTest = viewModel::addCustomLabTest,
                            onRemoveLabTest = viewModel::removeLabTest,
                            onAutoSuggestLabTests = viewModel::autoSuggestLabTests,
                            onClearLabTests = viewModel::clearLabTests,
                            onAddMedicine = viewModel::addMedicineRow,
                            onRemoveMedicine = viewModel::removeMedicineRow,
                            onUpdateMedicine = viewModel::updateMedicine,
                            onAddSavedMedicineChip = viewModel::addSavedMedicineChip,
                            onApplyQuickTemplate = viewModel::applyQuickTemplate,
                            onSaveAsProtocolTemplate = viewModel::saveCurrentFormAsProtocolTemplate,
                            onApplyProtocolTemplate = viewModel::applyProtocolTemplate,
                            onDeleteProtocolTemplate = viewModel::deleteProtocolTemplate,
                            onRepeatReturningPatient = viewModel::repeatLastVisitForReturningPatient,
                            onAutoGenerateRx = viewModel::autoGeneratePrescription,
                            onRegenerateRxId = viewModel::regenerateRxId,
                            onConsultationFeeTextChange = viewModel::updateConsultationFeeText,
                            onSelectFeePreset = viewModel::selectConsultationFeePreset,
                            onPaymentModeChange = viewModel::updatePaymentMode,
                            onSaveClick = { viewModel.savePrescription(openPrintPreviewAfterSave = false) },
                            onSaveAndPrintClick = { viewModel.savePrescription(openPrintPreviewAfterSave = true) },
                            onResetClick = viewModel::resetForm,
                            onConvertToHindi = viewModel::convertProblemAndTimingToHindi,
                            onRevertHindi = viewModel::revertHindiConversion,
                            onOpenDietChart = { viewModel.openDietChart() },
                            onApplyVoiceParsed = viewModel::applyVoiceParsedRx,
                            voiceDictationMode = voiceDictationMode,
                            onSetVoiceDictationMode = viewModel::setVoiceDictationMode,
                            onToggleAllergy = viewModel::toggleAllergy,
                            onCustomAllergiesChange = viewModel::onCustomAllergiesChange,
                            onPregnantLactatingChange = viewModel::onPregnantLactatingChange,
                            onOpenPediatricCalculator = viewModel::openPediatricCalculator,
                            onOpenXRayAnalysis = { viewModel.selectTab(MediRxTab.XRAY_ANALYSIS) },
                            onOpenVisitPhotos = {
                                if (formState.patientName.isBlank() && formState.phone.isBlank()) {
                                    viewModel.showAdminSnackbar("Enter patient name or phone first to open Visit Photos.")
                                } else {
                                    visitPhotosTarget = formState.patientName to formState.phone
                                }
                            },
                            featureFlags = featureFlags,
                        )
                    }
                    }
                    if (featureFlags.savedRecords) {
                        Box(modifier = Modifier.weight(1f)) {
                            SavedRecordsScreen(
                                allCount = allPrescriptions.size,
                                todayCount = todayCount,
                                todayCollectionTotal = todayCollectionTotal,
                                todayCashTotal = todayCashTotal,
                                todayUpiTotal = todayUpiTotal,
                                records = filteredPrescriptions,
                                searchQuery = searchQuery,
                                dateFilter = dateFilter,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onDateFilterChange = viewModel::updateDateFilter,
                                onEditRecord = viewModel::editRecord,
                                onPrintViewRecord = viewModel::openPrintPreview,
                                onWhatsAppShareRecord = { record ->
                                    RxPrintHelper.openWhatsAppRxShare(
                                        context = context,
                                        clinic = clinicProfile,
                                        record = record,
                                        onError = { err ->
                                            coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                                        },
                                    )
                                },
                                onDuplicateRecord = viewModel::duplicateForFollowUp,
                                onDeleteRecord = viewModel::deleteRecord,
                                onCreateFirstRx = { viewModel.selectTab(MediRxTab.RX_BUILDER) },
                                onOpenJoinCodeDialog = viewModel::openJoinCodeDialog,
                                onOpenMedicalCertificateDialog = viewModel::openMedicalCertificate,
                                onOpenDietChart = { rec ->
                                    viewModel.openDietChart(
                                        patientName = rec?.patientName.orEmpty(),
                                        diagnosis = rec?.diagnosis.orEmpty(),
                                        complaintsText = rec?.diagnosis.orEmpty(),
                                    )
                                },
                                onOpenVisitPhotos = { rec ->
                                    visitPhotosTarget = rec.patientName to rec.phone
                                },
                                featureFlags = featureFlags,
                            )
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f)) {
                        val effectiveTab = when {
                            activeTab == MediRxTab.XRAY_ANALYSIS && !featureFlags.xrayAi -> MediRxTab.RX_BUILDER
                            activeTab == MediRxTab.SAVED_RECORDS && !featureFlags.savedRecords -> MediRxTab.RX_BUILDER
                            else -> activeTab
                        }
                        when (effectiveTab) {
                            MediRxTab.RX_BUILDER -> {
                                RxBuilderScreen(
                                    clinicProfile = clinicProfile,
                                    formState = formState,
                                    savedMedicines = savedMedicines,
                                    protocolTemplates = protocolTemplates,
                                    returningPatientMatch = returningPatientMatch,
                                    reportScanState = reportScanState,
                                    onAddAttachments = viewModel::addAndAnalyzeAttachments,
                                    onRemoveAttachment = viewModel::removeAttachedReport,
                                    onReanalyzeAttachments = viewModel::analyzeAllAttachedReports,
                                    onClearAttachments = viewModel::clearAttachedReports,
                                    onDismissReportScan = viewModel::dismissReportScanState,
                                    onAddReportFindingToRx = viewModel::applyReportFindingToRx,
                                    onReapplyReportToRx = viewModel::reapplyLastReportToRx,
                                    onAttachReportSummaryToRx = viewModel::attachReportSummaryToRx,
                                    onAnalyzeManualReportText = viewModel::analyzeManualReportText,
                                    onEditClinicClick = viewModel::openClinicEditor,
                                    onToggleHideHeader = viewModel::toggleWorkspaceHeader,
                                    onRxIdChange = viewModel::updateRxId,
                                    onDateIsoChange = viewModel::updateDateIso,
                                    onFollowUpDateIsoChange = viewModel::updateFollowUpDateIso,
                                    onSetFollowUpAfterDays = viewModel::setFollowUpAfterDays,
                                    onPatientNameChange = viewModel::updatePatientName,
                                    onAgeValueChange = viewModel::updateAgeValue,
                                    onAgeUnitChange = viewModel::updateAgeUnit,
                                    onGenderChange = viewModel::updateGender,
                                    onPhoneChange = viewModel::updatePhone,
                                    onAddressChange = viewModel::updateAddress,
                                    onBloodPressureChange = viewModel::updateBloodPressure,
                                    onWeightChange = viewModel::updateWeight,
                                    onPulseChange = viewModel::updatePulse,
                                    onSpo2Change = viewModel::updateSpo2,
                                    onAddComplaint = viewModel::addComplaintRow,
                                    onRemoveComplaint = viewModel::removeComplaintRow,
                                    onUpdateComplaint = viewModel::updateComplaint,
                                    onAddQuickComplaint = viewModel::addQuickComplaint,
                                    onDiagnosisChange = viewModel::updateDiagnosis,
                                    onToggleLabTest = viewModel::toggleLabTest,
                                    onCustomLabTestInputChange = viewModel::updateCustomLabTestInput,
                                    onAddCustomLabTest = viewModel::addCustomLabTest,
                                    onRemoveLabTest = viewModel::removeLabTest,
                                    onAutoSuggestLabTests = viewModel::autoSuggestLabTests,
                                    onClearLabTests = viewModel::clearLabTests,
                                    onAddMedicine = viewModel::addMedicineRow,
                                    onRemoveMedicine = viewModel::removeMedicineRow,
                                    onUpdateMedicine = viewModel::updateMedicine,
                                    onAddSavedMedicineChip = viewModel::addSavedMedicineChip,
                                    onApplyQuickTemplate = viewModel::applyQuickTemplate,
                                    onSaveAsProtocolTemplate = viewModel::saveCurrentFormAsProtocolTemplate,
                                    onApplyProtocolTemplate = viewModel::applyProtocolTemplate,
                                    onDeleteProtocolTemplate = viewModel::deleteProtocolTemplate,
                                    onRepeatReturningPatient = viewModel::repeatLastVisitForReturningPatient,
                                    onAutoGenerateRx = viewModel::autoGeneratePrescription,
                                    onRegenerateRxId = viewModel::regenerateRxId,
                                    onConsultationFeeTextChange = viewModel::updateConsultationFeeText,
                                    onSelectFeePreset = viewModel::selectConsultationFeePreset,
                                    onPaymentModeChange = viewModel::updatePaymentMode,
                                    onSaveClick = { viewModel.savePrescription(openPrintPreviewAfterSave = false) },
                                    onSaveAndPrintClick = { viewModel.savePrescription(openPrintPreviewAfterSave = true) },
                                    onResetClick = viewModel::resetForm,
                                    onConvertToHindi = viewModel::convertProblemAndTimingToHindi,
                                    onRevertHindi = viewModel::revertHindiConversion,
                                    onOpenDietChart = { viewModel.openDietChart() },
                                    onApplyVoiceParsed = viewModel::applyVoiceParsedRx,
                                    voiceDictationMode = voiceDictationMode,
                                    onSetVoiceDictationMode = viewModel::setVoiceDictationMode,
                                    onToggleAllergy = viewModel::toggleAllergy,
                                    onCustomAllergiesChange = viewModel::onCustomAllergiesChange,
                                    onPregnantLactatingChange = viewModel::onPregnantLactatingChange,
                                    onOpenPediatricCalculator = viewModel::openPediatricCalculator,
                                    onOpenXRayAnalysis = { viewModel.selectTab(MediRxTab.XRAY_ANALYSIS) },
                                    onOpenVisitPhotos = {
                                        if (formState.patientName.isBlank() && formState.phone.isBlank()) {
                                            viewModel.showAdminSnackbar("Enter patient name or phone first to open Visit Photos.")
                                        } else {
                                            visitPhotosTarget = formState.patientName to formState.phone
                                        }
                                    },
                                    featureFlags = featureFlags,
                                )
                            }

                            MediRxTab.XRAY_ANALYSIS -> {
                                XRayAnalysisScreen(
                                    clinicProfile = clinicProfile,
                                    currentPatientName = formState.patientName,
                                    currentPatientSummary = activePatientContextSummary,
                                    selectedUri = xrayWorkspaceState.selectedUri,
                                    selectedFileName = xrayWorkspaceState.selectedFileName,
                                    selectedRegion = xrayWorkspaceState.selectedRegion,
                                    clinicalNotes = xrayWorkspaceState.clinicalNotes,
                                    scanState = xrayScanState,
                                    onSelectXRayFile = viewModel::selectXRayFile,
                                    onClearXRay = viewModel::clearXRaySelection,
                                    onSelectRegion = viewModel::selectXRayRegion,
                                    onClinicalNotesChange = viewModel::updateXRayClinicalNotes,
                                    onAnalyzeXRay = viewModel::analyzeSelectedXRay,
                                    onApplyResultToRx = viewModel::applyXRayResultToRx,
                                    onNotify = viewModel::showAdminSnackbar,
                                )
                            }

                            MediRxTab.SAVED_RECORDS -> {
                                SavedRecordsScreen(
                                    allCount = allPrescriptions.size,
                                    todayCount = todayCount,
                                    todayCollectionTotal = todayCollectionTotal,
                                    todayCashTotal = todayCashTotal,
                                    todayUpiTotal = todayUpiTotal,
                                    records = filteredPrescriptions,
                                    searchQuery = searchQuery,
                                    dateFilter = dateFilter,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onDateFilterChange = viewModel::updateDateFilter,
                                    onEditRecord = viewModel::editRecord,
                                    onPrintViewRecord = viewModel::openPrintPreview,
                                    onWhatsAppShareRecord = { record ->
                                        RxPrintHelper.openWhatsAppRxShare(
                                            context = context,
                                            clinic = clinicProfile,
                                            record = record,
                                            onError = { err ->
                                                coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                                            },
                                        )
                                    },
                                    onDuplicateRecord = viewModel::duplicateForFollowUp,
                                    onDeleteRecord = viewModel::deleteRecord,
                                    onCreateFirstRx = { viewModel.selectTab(MediRxTab.RX_BUILDER) },
                                    onOpenJoinCodeDialog = viewModel::openJoinCodeDialog,
                                    onOpenMedicalCertificateDialog = viewModel::openMedicalCertificate,
                                    onOpenDietChart = { rec ->
                                        viewModel.openDietChart(
                                            patientName = rec?.patientName.orEmpty(),
                                            diagnosis = rec?.diagnosis.orEmpty(),
                                            complaintsText = rec?.diagnosis.orEmpty(),
                                        )
                                    },
                                    onOpenVisitPhotos = { rec ->
                                        visitPhotosTarget = rec.patientName to rec.phone
                                    },
                                    featureFlags = featureFlags,
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (isClinicEditorOpen && featureFlags.clinicSettings) {
        ClinicProfileEditorSheet(
            currentProfile = clinicProfile,
            onDismiss = viewModel::closeClinicEditor,
            onSave = viewModel::saveClinicProfile,
        )
    }

    if (isJoinCodeDialogOpen && featureFlags.cloudJoinSync) {
        com.example.ui.components.JoinCodeSyncDialog(
            isOpen = isJoinCodeDialogOpen,
            onDismiss = viewModel::closeJoinCodeDialog,
            onPublish = viewModel::publishJoinCode,
            onJoinAndSync = viewModel::joinAndSyncClinic,
        )
    }

    if (isMedicalCertificateOpen) {
        com.example.ui.components.MedicalCertificateDialog(
            isOpen = isMedicalCertificateOpen,
            clinicProfile = clinicProfile,
            onDismiss = viewModel::closeMedicalCertificate,
            onPrintError = { err ->
                coroutineScope.launch { snackbarHostState.showSnackbar(err) }
            },
        )
    }

    val currentDietRequest = dietChartRequest
    if (currentDietRequest != null && featureFlags.dietChart) {
        com.example.ui.components.PatientDietChartDialog(
            isOpen = true,
            clinicProfile = clinicProfile,
            patientName = currentDietRequest.patientName,
            diagnosis = currentDietRequest.diagnosis,
            complaintsText = currentDietRequest.complaintsText,
            onDismiss = viewModel::closeDietChart,
            onPrintError = { err ->
                coroutineScope.launch { snackbarHostState.showSnackbar(err) }
            },
        )
    }

    if (isPediatricCalculatorOpen && featureFlags.pediatricCalc) {
        com.example.ui.components.PediatricDoseCalculatorDialog(
            isOpen = isPediatricCalculatorOpen,
            initialWeightText = formState.weight,
            patientName = formState.patientName,
            onDismiss = viewModel::closePediatricCalculator,
            onAddMedicineToRx = { medicine, weightKg ->
                viewModel.addCalculatedPediatricMedicine(medicine, weightKg)
            },
        )
    }

    if (isSubscriptionDialogOpen) {
        SubscriptionStatusDialog(
            status = subStatus,
            onDismiss = { isSubscriptionDialogOpen = false },
            onActivated = { _, msg ->
                isSubscriptionDialogOpen = false
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            },
            cloudSession = cloudSession,
            signedInEmail = activeFirebaseUser?.email,
            onPushWorkspaceToCloud = pushWorkspaceToCloud,
            onPullWorkspaceFromCloud = pullWorkspaceFromCloud,
            onNotify = viewModel::showAdminSnackbar,
        )
    }

    val activeRenewalCfg = cloudRenewal
    if (isRenewalUpiDialogOpen && activeRenewalCfg != null && activeRenewalCfg.upiId.isNotBlank()) {
        AutoRenewalUpiDialog(
            renewalConfig = activeRenewalCfg,
            remainingDays = subStatus.remainingDays,
            currentPlanLabel = subStatus.plan.displayName,
            clinicName = clinicProfile.clinicName,
            customerEmail = activeFirebaseUser?.email.orEmpty(),
            installId = subStatus.installId,
            onDismiss = { isRenewalUpiDialogOpen = false },
            onNotify = viewModel::showAdminSnackbar,
        )
    }

    val activeVisitPhotos = visitPhotosTarget
    if (activeVisitPhotos != null && featureFlags.visitPhotos) {
        VisitPhotoTimelineDialog(
            patientName = activeVisitPhotos.first,
            patientPhone = activeVisitPhotos.second,
            onDismiss = { visitPhotosTarget = null },
            onNotify = viewModel::showAdminSnackbar,
        )
    }
}
