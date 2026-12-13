package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ClinicProfile
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.PrescriptionRecord
import com.example.data.model.SavedMedicine
import com.example.ui.components.AdminChangePinDialog
import com.example.ui.components.AdminChangeSuperAdminPinDialog
import com.example.ui.components.AdminDietEditorDialog
import com.example.ui.components.AdminMedicineEditorDialog
import com.example.ui.components.AdminSimpleItemDialog
import com.example.ui.components.AdminTemplateEditorDialog
import com.example.ui.components.ClinicalDietPreset
import com.example.util.AdminMasterStore
import com.example.util.ClinicAuthManager
import com.example.util.RxPrintHelper
import com.example.util.SubscriptionManager
import com.example.util.SubscriptionPlan

enum class SuperAdminSection(val title: String) {
    OVERVIEW("Overview"),
    SUBSCRIPTION("Subscription"),
    CLINIC("Branding & Clinic"),
    PATIENTS("Patients"),
    MEDICINES("Medicines"),
    TEMPLATES("Templates"),
    DIET("Diet Plans"),
    LABS("Lab Tests"),
    COMPLAINTS_FEES("Complaints & Fees"),
    SECURITY("Security & Reset"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminPanelScreen(
    clinicProfile: ClinicProfile,
    allPrescriptions: List<PrescriptionRecord>,
    savedMedicines: List<SavedMedicine>,
    protocolTemplates: List<CustomProtocolTemplate>,
    onClose: () -> Unit,
    onLockClinic: () -> Unit,
    onSaveClinicProfile: (ClinicProfile) -> Unit,
    onEditPrescription: (PrescriptionRecord) -> Unit,
    onPreviewPrescription: (PrescriptionRecord) -> Unit,
    onDeletePrescription: (Long) -> Unit,
    onClearAllPrescriptions: () -> Unit,
    onSaveMedicine: (oldKey: String?, fullName: String, dose: String, timing: String, duration: String, hindi: String) -> Unit,
    onDeleteMedicine: (String) -> Unit,
    onSaveTemplate: (CustomProtocolTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onRestoreStarterTemplates: () -> Unit,
    onOpenJoinCodeSync: () -> Unit,
    onNotify: (String) -> Unit,
    initialSection: SuperAdminSection = SuperAdminSection.OVERVIEW,
    onSubscriptionChanged: () -> Unit = {},
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val appBranding by AdminMasterStore.appBranding.collectAsStateWithLifecycle()
    val dietPresets by AdminMasterStore.dietPresets.collectAsStateWithLifecycle()
    val labTests by AdminMasterStore.labTests.collectAsStateWithLifecycle()
    val quickComplaints by AdminMasterStore.quickComplaints.collectAsStateWithLifecycle()
    val feePresets by AdminMasterStore.feePresets.collectAsStateWithLifecycle()
    val subscriptionStateFlow by SubscriptionManager.status.collectAsStateWithLifecycle()
    val subStatus = subscriptionStateFlow ?: remember(context) { SubscriptionManager.ensureInitialized(context) }

    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }
    var searchText by remember { mutableStateOf("") }
    var genPlan by remember { mutableStateOf(SubscriptionPlan.YEARLY_1Y) }
    var genTargetInstallId by remember(subStatus.installId) { mutableStateOf(subStatus.installId) }
    var genUniversal by remember { mutableStateOf(false) }
    var generatedKey by remember { mutableStateOf("") }

    // App Branding form state
    var appNameDraft by remember(appBranding) { mutableStateOf(appBranding.appName) }
    var appLogoBase64Draft by remember(appBranding) { mutableStateOf(appBranding.logoBase64) }
    val draftLogoBitmap = remember(appLogoBase64Draft) {
        AdminMasterStore.decodeLogoBitmap(appLogoBase64Draft)
    }
    val headerLogoBitmap = remember(appBranding.logoBase64) {
        AdminMasterStore.decodeLogoBitmap(appBranding.logoBase64)
    }
    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = AdminMasterStore.encodeImageUriToLogoBase64(context, uri)
            if (encoded != null) {
                appLogoBase64Draft = encoded
                AdminMasterStore.saveAppBranding(context, appNameDraft, encoded)
                onNotify("App logo updated!")
            } else {
                onNotify("Could not read selected image. Please try PNG or JPG.")
            }
        }
    }

    // Modal states
    var editingMedicine by remember { mutableStateOf<Pair<Boolean, SavedMedicine?>>(false to null) }
    var editingTemplate by remember { mutableStateOf<Pair<Boolean, CustomProtocolTemplate?>>(false to null) }
    var editingDiet by remember { mutableStateOf<Triple<Boolean, Int?, ClinicalDietPreset?>>(Triple(false, null, null)) }
    var editingLab by remember { mutableStateOf<Pair<Boolean, String?>>(false to null) }
    var editingComplaint by remember { mutableStateOf<Pair<Boolean, String?>>(false to null) }
    var editingFee by remember { mutableStateOf<Pair<Boolean, Int?>>(false to null) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showChangeSuperAdminPinDialog by remember { mutableStateOf(false) }
    var confirmDangerAction by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    // Clinic form state
    var clinicName by remember(clinicProfile) { mutableStateOf(clinicProfile.clinicName) }
    var doctorName by remember(clinicProfile) { mutableStateOf(clinicProfile.doctorName) }
    var qualification by remember(clinicProfile) { mutableStateOf(clinicProfile.qualification) }
    var regNo by remember(clinicProfile) { mutableStateOf(clinicProfile.registrationNo) }
    var address by remember(clinicProfile) { mutableStateOf(clinicProfile.address) }
    var contact by remember(clinicProfile) { mutableStateOf(clinicProfile.contactNumber) }
    var hideHeaderOnPrint by remember(clinicProfile) { mutableStateOf(clinicProfile.hideHeaderOnPrint) }
    var hideFooterOnPrint by remember(clinicProfile) { mutableStateOf(clinicProfile.hideFooterOnPrint) }

    val todayIso = remember { RxPrintHelper.todayIso() }
    val todayVisits = remember(allPrescriptions, todayIso) { allPrescriptions.count { it.dateIso == todayIso } }
    val totalCollection = remember(allPrescriptions) { allPrescriptions.sumOf { it.consultationFee } }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("super_admin_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (headerLogoBitmap != null) {
                            Image(
                                bitmap = headerLogoBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${appBranding.appName} · Super Admin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Add • Edit • Delete All Clinic Modules",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onLockClinic,
                        modifier = Modifier.testTag("super_admin_lock_button"),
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Section Navigation Bar
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SuperAdminSection.entries) { section ->
                    val badgeCount = when (section) {
                        SuperAdminSection.PATIENTS -> allPrescriptions.size
                        SuperAdminSection.MEDICINES -> savedMedicines.size
                        SuperAdminSection.TEMPLATES -> protocolTemplates.size
                        SuperAdminSection.DIET -> dietPresets.size
                        SuperAdminSection.LABS -> labTests.size
                        SuperAdminSection.COMPLAINTS_FEES -> quickComplaints.size + feePresets.size
                        else -> null
                    }
                    FilterChip(
                        selected = activeSection == section,
                        onClick = {
                            activeSection = section
                            searchText = ""
                        },
                        label = {
                            Text(
                                text = if (badgeCount != null) "${section.title} ($badgeCount)" else section.title,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier.testTag("super_admin_tab_${section.name.lowercase()}"),
                    )
                }
            }

            HorizontalDivider()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeSection) {
                    SuperAdminSection.OVERVIEW -> {
                        item {
                            Text(
                                text = "Clinic Control Center",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AdminKpiTile("Patients / Rx", "${allPrescriptions.size}", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.PATIENTS
                                }
                                AdminKpiTile("Today's Visits", "$todayVisits", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.PATIENTS
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AdminKpiTile("Total Fees (₹)", "₹$totalCollection", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.PATIENTS
                                }
                                AdminKpiTile("Medicines Master", "${savedMedicines.size}", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.MEDICINES
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AdminKpiTile("Rx Templates", "${protocolTemplates.size}", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.TEMPLATES
                                }
                                AdminKpiTile("Hindi Diet Plans", "${dietPresets.size}", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.DIET
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AdminKpiTile("Lab Tests Master", "${labTests.size}", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.LABS
                                }
                                AdminKpiTile("Complaints & Fees", "${quickComplaints.size} / ${feePresets.size}", Modifier.weight(1f)) {
                                    activeSection = SuperAdminSection.COMPLAINTS_FEES
                                }
                            }
                        }
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Quick Actions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilledTonalButton(
                                            onClick = { editingMedicine = true to null },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("+ Medicine") }
                                        FilledTonalButton(
                                            onClick = { editingDiet = Triple(true, null, null) },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("+ Diet Plan") }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilledTonalButton(
                                            onClick = { activeSection = SuperAdminSection.CLINIC },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("App Logo & Name") }
                                        FilledTonalButton(
                                            onClick = { activeSection = SuperAdminSection.SUBSCRIPTION },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("Subscription Keys") }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilledTonalButton(
                                            onClick = onOpenJoinCodeSync,
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) { Text("Cloud Sync") }
                                    }
                                }
                            }
                        }
                    }

                    SuperAdminSection.SUBSCRIPTION -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Subscription & 7-Day Trial Status",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (subStatus.isUnlocked) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = subStatus.statusTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (subStatus.isUnlocked) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                },
                                            )
                                            Text(
                                                text = "Install ID: ${subStatus.installId} · Mode: ${subStatus.compactBadgeLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = if (subStatus.isUnlocked) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                } else {
                                                    MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                                },
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilledTonalButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(subStatus.installId))
                                                onNotify("Copied Install ID: ${subStatus.installId}")
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy Install ID")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "Owner License Key Generator",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = "Generate offline signed keys (compatible with Android & Web) for any clinic device or universal use.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val plans = listOf(
                                            SubscriptionPlan.TRIAL to "+7d Trial",
                                            SubscriptionPlan.MONTHLY_1M to "1 Month",
                                            SubscriptionPlan.QUARTERLY_3M to "3 Months",
                                            SubscriptionPlan.YEARLY_1Y to "1 Year",
                                            SubscriptionPlan.LIFETIME to "Lifetime",
                                        )
                                        items(plans) { (plan, label) ->
                                            FilterChip(
                                                selected = genPlan == plan,
                                                onClick = { genPlan = plan },
                                                label = { Text(label) },
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Universal Key (Works on Any Clinic)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Off = Locked to target Install ID below", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(
                                            checked = genUniversal,
                                            onCheckedChange = { genUniversal = it },
                                        )
                                    }
                                    if (!genUniversal) {
                                        OutlinedTextField(
                                            value = genTargetInstallId,
                                            onValueChange = { genTargetInstallId = it.uppercase() },
                                            label = { Text("Target Clinic Install ID") },
                                            placeholder = { Text("MRX-XXXX-XXXX") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("admin_sub_target_id_input"),
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            generatedKey = SubscriptionManager.generateActivationKey(
                                                plan = genPlan,
                                                targetInstallId = genTargetInstallId,
                                                universal = genUniversal,
                                            )
                                            onNotify("Signed ${genPlan.displayName} key generated!")
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_sub_generate_key_button"),
                                    ) {
                                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Generate Signed License Key", fontWeight = FontWeight.Bold)
                                    }

                                    if (generatedKey.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = generatedKey,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.testTag("admin_sub_generated_key_text"),
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                    FilledTonalButton(
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(generatedKey))
                                                            onNotify("License key copied to clipboard!")
                                                        },
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                    ) {
                                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Copy Key")
                                                    }
                                                    Button(
                                                        onClick = {
                                                            val res = SubscriptionManager.activateWithKey(context, generatedKey)
                                                            onSubscriptionChanged()
                                                            onNotify(res.message)
                                                        },
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_sub_activate_now_button"),
                                                    ) {
                                                        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Activate Here")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "7-Day Auto-Lock Testing Controls",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Test the automatic lock screen immediately without waiting 7 days.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            SubscriptionManager.simulateTrialExpiredForTest(context)
                                            onSubscriptionChanged()
                                            onNotify("7-day expiry simulated — closing Super Admin will show Subscription Lock.")
                                            onClose()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_sub_simulate_expire_button"),
                                    ) {
                                        Text("Simulate 7-Day Expiry (Test Auto-Lock)")
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            SubscriptionManager.resetFresh7DayTrialForTest(context)
                                            onSubscriptionChanged()
                                            onNotify("Fresh 7-day trial restored!")
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_sub_reset_trial_button"),
                                    ) {
                                        Text("Reset Fresh 7-Day Trial")
                                    }
                                }
                            }
                        }
                    }

                    SuperAdminSection.CLINIC -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "App Branding (App Name & Logo)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.size(64.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (draftLogoBitmap != null) {
                                                    Image(
                                                        bitmap = draftLogoBitmap.asImageBitmap(),
                                                        contentDescription = stringResource(R.string.cd_app_logo),
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(RoundedCornerShape(16.dp)),
                                                    )
                                                } else {
                                                    Text(
                                                        text = "℞",
                                                        style = MaterialTheme.typography.headlineMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            FilledTonalButton(
                                                onClick = {
                                                    logoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_pick_logo_button"),
                                            ) {
                                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (draftLogoBitmap != null) "Change App Logo" else "Upload App Logo")
                                            }
                                            if (draftLogoBitmap != null) {
                                                TextButton(
                                                    onClick = {
                                                        appLogoBase64Draft = ""
                                                        AdminMasterStore.saveAppBranding(context, appNameDraft, "")
                                                        onNotify("App logo removed.")
                                                    },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("admin_remove_logo_button"),
                                                ) {
                                                    Text("Remove Custom Logo", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = appNameDraft,
                                        onValueChange = { appNameDraft = it.take(30) },
                                        label = { Text("App Name (max 30 chars)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_app_name_input"),
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                AdminMasterStore.saveAppBranding(context, appNameDraft, appLogoBase64Draft)
                                                onNotify("App branding updated!")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_save_branding_button"),
                                        ) {
                                            Text("Save Branding")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                AdminMasterStore.resetAppBranding(context)
                                                appNameDraft = com.example.util.AppBranding.DEFAULT_APP_NAME
                                                appLogoBase64Draft = ""
                                                onNotify("Default app logo & name restored.")
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_reset_branding_button"),
                                        ) {
                                            Text("Default")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Clinic Header & Print Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(value = clinicName, onValueChange = { clinicName = it }, label = { Text("Clinic Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = doctorName, onValueChange = { doctorName = it }, label = { Text("Doctor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = qualification, onValueChange = { qualification = it }, label = { Text("Qualification") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = regNo, onValueChange = { regNo = it }, label = { Text("Registration No.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Clinic Address") }, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Hide Clinic Header on Print (Pre-printed Pad)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = hideHeaderOnPrint, onCheckedChange = { hideHeaderOnPrint = it })
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Hide Footer on Print", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = hideFooterOnPrint, onCheckedChange = { hideFooterOnPrint = it })
                                    }

                                    Button(
                                        onClick = {
                                            onSaveClinicProfile(
                                                clinicProfile.copy(
                                                    clinicName = clinicName.trim().ifBlank { clinicProfile.clinicName },
                                                    doctorName = doctorName.trim().ifBlank { clinicProfile.doctorName },
                                                    qualification = qualification.trim(),
                                                    registrationNo = regNo.trim(),
                                                    address = address.trim(),
                                                    contactNumber = contact.trim(),
                                                    hideHeaderOnPrint = hideHeaderOnPrint,
                                                    hideFooterOnPrint = hideFooterOnPrint,
                                                )
                                            )
                                            onNotify("Clinic profile updated.")
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_save_clinic_button"),
                                    ) {
                                        Text("Save Clinic Profile")
                                    }
                                }
                            }
                        }
                    }

                    SuperAdminSection.PATIENTS -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Patient Records (${allPrescriptions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (allPrescriptions.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            confirmDangerAction = Triple(
                                                "Delete All Patient Records?",
                                                "This permanently removes all ${allPrescriptions.size} prescriptions on this device.",
                                                onClearAllPrescriptions,
                                            )
                                        },
                                    ) {
                                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = searchText,
                                onValueChange = { searchText = it },
                                label = { Text("Search patient, Rx ID, phone...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        val filtered = allPrescriptions.filter { rec ->
                            val q = searchText.trim().lowercase()
                            q.isEmpty() || rec.patientName.lowercase().contains(q) ||
                                rec.rxId.lowercase().contains(q) || rec.phone.lowercase().contains(q)
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Text("No patient records found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(filtered, key = { it.localId }) { rec ->
                                AdminItemCard(
                                    title = "${rec.patientName} (${rec.rxId})",
                                    subtitle = "${RxPrintHelper.formatDisplayDate(rec.dateIso)} · ${rec.medicines.size} meds · ₹${rec.consultationFee}",
                                    onEdit = {
                                        onClose()
                                        onEditPrescription(rec)
                                    },
                                    onExtraAction = {
                                        onClose()
                                        onPreviewPrescription(rec)
                                    },
                                    extraActionIcon = Icons.Filled.Print,
                                    extraActionCd = "Print preview",
                                    onDelete = {
                                        confirmDangerAction = Triple(
                                            "Delete Prescription?",
                                            "Delete ${rec.patientName} (${rec.rxId}) permanently?",
                                        ) { onDeletePrescription(rec.localId) }
                                    },
                                )
                            }
                        }
                    }

                    SuperAdminSection.MEDICINES -> {
                        item {
                            AdminSectionHeader(
                                title = "Saved Medicines Master (${savedMedicines.size})",
                                addLabel = "+ Add Medicine",
                                onAdd = { editingMedicine = true to null },
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = searchText,
                                onValueChange = { searchText = it },
                                label = { Text("Search medicines...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        val filteredMeds = savedMedicines.filter {
                            searchText.isBlank() || it.fullName.contains(searchText.trim(), ignoreCase = true)
                        }
                        items(filteredMeds, key = { it.normalizedKey }) { med ->
                            AdminItemCard(
                                title = med.fullName,
                                subtitle = "${med.defaultDoseFrequency} · ${med.defaultTiming} · ${med.defaultDuration}" +
                                    if (med.defaultHindiInstruction.isNotBlank()) "\n${med.defaultHindiInstruction}" else "",
                                onEdit = { editingMedicine = true to med },
                                onDelete = {
                                    confirmDangerAction = Triple(
                                        "Delete Medicine?",
                                        "Remove '${med.fullName}' from saved medicines master?",
                                    ) { onDeleteMedicine(med.normalizedKey) }
                                },
                            )
                        }
                    }

                    SuperAdminSection.TEMPLATES -> {
                        item {
                            AdminSectionHeader(
                                title = "Protocol Templates (${protocolTemplates.size})",
                                addLabel = "+ Add Template",
                                onAdd = { editingTemplate = true to null },
                                onReset = onRestoreStarterTemplates,
                            )
                        }
                        items(protocolTemplates, key = { it.id }) { tpl ->
                            AdminItemCard(
                                title = tpl.name,
                                subtitle = "${tpl.medicines.size} meds · ${tpl.labTests.size} labs · ${tpl.complaints.joinToString { it.text }}",
                                onEdit = { editingTemplate = true to tpl },
                                onDelete = {
                                    confirmDangerAction = Triple(
                                        "Delete Template?",
                                        "Delete protocol template '${tpl.name}'?",
                                    ) { onDeleteTemplate(tpl.id) }
                                },
                            )
                        }
                    }

                    SuperAdminSection.DIET -> {
                        item {
                            AdminSectionHeader(
                                title = "Hindi Diet Plans (${dietPresets.size})",
                                addLabel = "+ Add Diet Plan",
                                onAdd = { editingDiet = Triple(true, null, null) },
                                onReset = {
                                    AdminMasterStore.resetDietPresets(context)
                                    onNotify("Default Hindi diet plans restored.")
                                },
                            )
                        }
                        itemsIndexed(dietPresets) { idx, diet ->
                            AdminItemCard(
                                title = diet.conditionHindi,
                                subtitle = "Chip: ${diet.condition}\n🟢 ${diet.foodsToEat.take(90)}...",
                                onEdit = { editingDiet = Triple(true, idx, diet) },
                                onDelete = {
                                    confirmDangerAction = Triple(
                                        "Delete Diet Plan?",
                                        "Remove '${diet.conditionHindi}' from Diet Plans?",
                                    ) {
                                        AdminMasterStore.deleteDietPreset(context, idx)
                                        onNotify("Diet plan deleted.")
                                    }
                                },
                            )
                        }
                    }

                    SuperAdminSection.LABS -> {
                        item {
                            AdminSectionHeader(
                                title = "Lab Tests Master (${labTests.size})",
                                addLabel = "+ Add Lab Test",
                                onAdd = { editingLab = true to null },
                                onReset = {
                                    AdminMasterStore.resetLabTests(context)
                                    onNotify("Default lab tests restored.")
                                },
                            )
                        }
                        items(labTests) { testName ->
                            AdminItemCard(
                                title = testName,
                                subtitle = "Quick-tap lab test in Rx Builder",
                                onEdit = { editingLab = true to testName },
                                onDelete = {
                                    AdminMasterStore.deleteLabTest(context, testName)
                                    onNotify("Deleted lab test: $testName")
                                },
                            )
                        }
                    }

                    SuperAdminSection.COMPLAINTS_FEES -> {
                        item {
                            AdminSectionHeader(
                                title = "Consultation Fee Presets (${feePresets.size})",
                                addLabel = "+ Add Fee ₹",
                                onAdd = { editingFee = true to null },
                                onReset = {
                                    AdminMasterStore.resetFeePresets(context)
                                    onNotify("Default fee presets restored.")
                                },
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(feePresets) { fee ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        ) {
                                            Text("₹$fee", fontWeight = FontWeight.Bold)
                                            IconButton(onClick = { editingFee = true to fee }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit fee", modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = {
                                                AdminMasterStore.deleteFeePreset(context, fee)
                                                onNotify("Removed ₹$fee preset.")
                                            }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete fee", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            AdminSectionHeader(
                                title = "Quick Complaints Master (${quickComplaints.size})",
                                addLabel = "+ Add Complaint",
                                onAdd = { editingComplaint = true to null },
                                onReset = {
                                    AdminMasterStore.resetComplaints(context)
                                    onNotify("Default quick complaints restored.")
                                },
                            )
                        }
                        items(quickComplaints) { complaint ->
                            AdminItemCard(
                                title = complaint,
                                subtitle = "Quick-tap symptom chip in Rx Builder",
                                onEdit = { editingComplaint = true to complaint },
                                onDelete = {
                                    AdminMasterStore.deleteComplaint(context, complaint)
                                    onNotify("Removed complaint: $complaint")
                                },
                            )
                        }
                    }

                    SuperAdminSection.SECURITY -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text("Login & Security Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Active Doctor User ID: ${ClinicAuthManager.getSavedUserId(context).ifBlank { "Not configured" }}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = { showChangeSuperAdminPinDialog = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_open_change_sa_pin_button"),
                                    ) {
                                        Text("Change Super Admin 6-Digit PIN")
                                    }
                                    FilledTonalButton(
                                        onClick = { showChangePinDialog = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_open_change_pin_button"),
                                    ) {
                                        Text("Change Doctor User ID / PIN")
                                    }
                                    FilledTonalButton(
                                        onClick = onLockClinic,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Text("Lock & Logout Now")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            confirmDangerAction = Triple(
                                                "Restore All Master Lists?",
                                                "Resets Diet Plans, Lab Tests, Quick Complaints, Fee Presets, and Starter Templates to defaults. Patient records stay safe.",
                                            ) {
                                                AdminMasterStore.resetAllMasters(context)
                                                onRestoreStarterTemplates()
                                                onNotify("All master catalogs restored to defaults.")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Text("Restore All Master Lists to Defaults")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            confirmDangerAction = Triple(
                                                "Reset Super Admin 6-Digit PIN?",
                                                "Clears only your 6-digit Super Admin PIN so you can set a new one next time. Patient records stay safe.",
                                            ) {
                                                ClinicAuthManager.resetSuperAdminPin(context)
                                                onNotify("Super Admin 6-digit PIN cleared.")
                                                onClose()
                                            }
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_reset_sa_pin_button"),
                                    ) {
                                        Text("Reset Super Admin 6-Digit PIN")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            confirmDangerAction = Triple(
                                                "Reset Local Login Lock?",
                                                "Clears your saved User ID & PIN and returns to First-Time Setup. Patient records stay safe.",
                                            ) {
                                                ClinicAuthManager.resetCredentials(context)
                                                onLockClinic()
                                            }
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Text("Reset Local Login Lock")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- DIALOGS ----
    if (editingMedicine.first) {
        AdminMedicineEditorDialog(
            initial = editingMedicine.second,
            onDismiss = { editingMedicine = false to null },
            onSave = { oldKey, name, dose, timing, dur, hindi ->
                onSaveMedicine(oldKey, name, dose, timing, dur, hindi)
                editingMedicine = false to null
            },
        )
    }

    if (editingTemplate.first) {
        AdminTemplateEditorDialog(
            initial = editingTemplate.second,
            onDismiss = { editingTemplate = false to null },
            onSave = { tpl ->
                onSaveTemplate(tpl)
                editingTemplate = false to null
            },
        )
    }

    if (editingDiet.first) {
        AdminDietEditorDialog(
            initial = editingDiet.third,
            onDismiss = { editingDiet = Triple(false, null, null) },
            onSave = { updated ->
                AdminMasterStore.upsertDietPreset(context, editingDiet.second, updated)
                onNotify("Hindi diet plan saved.")
                editingDiet = Triple(false, null, null)
            },
        )
    }

    if (editingLab.first) {
        AdminSimpleItemDialog(
            title = if (editingLab.second == null) "Add Lab Test" else "Edit Lab Test",
            label = "Lab Test Name (e.g. HbA1c, Vitamin B12)",
            initialValue = editingLab.second ?: "",
            onDismiss = { editingLab = false to null },
            onSave = { newName ->
                AdminMasterStore.addOrUpdateLabTest(context, editingLab.second, newName)
                onNotify("Lab test saved: $newName")
                editingLab = false to null
            },
        )
    }

    if (editingComplaint.first) {
        AdminSimpleItemDialog(
            title = if (editingComplaint.second == null) "Add Quick Complaint" else "Edit Quick Complaint",
            label = "Symptom / Complaint Label",
            initialValue = editingComplaint.second ?: "",
            onDismiss = { editingComplaint = false to null },
            onSave = { newLabel ->
                AdminMasterStore.addOrUpdateComplaint(context, editingComplaint.second, newLabel)
                onNotify("Quick complaint saved: $newLabel")
                editingComplaint = false to null
            },
        )
    }

    if (editingFee.first) {
        AdminSimpleItemDialog(
            title = if (editingFee.second == null) "Add Fee Preset (₹)" else "Edit Fee Preset (₹)",
            label = "Amount in ₹ (e.g. 250)",
            initialValue = editingFee.second?.toString() ?: "",
            isNumeric = true,
            onDismiss = { editingFee = false to null },
            onSave = { rawAmt ->
                val amount = rawAmt.toIntOrNull()
                if (amount != null) {
                    AdminMasterStore.addOrUpdateFeePreset(context, editingFee.second, amount)
                    onNotify("Fee preset ₹$amount saved.")
                }
                editingFee = false to null
            },
        )
    }

    if (showChangePinDialog) {
        AdminChangePinDialog(
            onDismiss = { showChangePinDialog = false },
            onUpdated = { msg ->
                showChangePinDialog = false
                onNotify(msg)
            },
        )
    }

    if (showChangeSuperAdminPinDialog) {
        AdminChangeSuperAdminPinDialog(
            onDismiss = { showChangeSuperAdminPinDialog = false },
            onUpdated = { msg ->
                showChangeSuperAdminPinDialog = false
                onNotify(msg)
            },
        )
    }

    confirmDangerAction?.let { (title, body, action) ->
        AlertDialog(
            onDismissRequest = { confirmDangerAction = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDangerAction = null
                        action()
                    },
                ) {
                    Text("Confirm", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDangerAction = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AdminKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AdminSectionHeader(
    title: String,
    addLabel: String,
    onAdd: () -> Unit,
    onReset: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onAdd,
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_section_add_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(addLabel)
            }
            if (onReset != null) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Defaults")
                }
            }
        }
    }
}

@Composable
private fun AdminItemCard(
    title: String,
    subtitle: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onExtraAction: (() -> Unit)? = null,
    extraActionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    extraActionCd: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onExtraAction != null && extraActionIcon != null) {
                    IconButton(onClick = onExtraAction) {
                        Icon(extraActionIcon, contentDescription = extraActionCd)
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit $title", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete $title", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
