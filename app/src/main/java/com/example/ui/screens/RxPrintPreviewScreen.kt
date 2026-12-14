package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.cloud.ClinicFeatureFlags
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
import com.example.data.model.RxCatalog
import com.example.ui.components.findMatchingDietPreset
import com.example.ui.theme.HairlineSlate
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SourceSerifFontFamily
import com.example.ui.theme.SurgicalTeal
import com.example.util.BluetoothThermalPrinterHelper
import com.example.util.PairedPrintersResult
import com.example.util.RxPrintHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RxPrintPreviewScreen(
    clinicProfile: ClinicProfile,
    record: PrescriptionRecord,
    onTogglePrintHeader: () -> Unit,
    onTogglePrintFooter: () -> Unit,
    onClose: () -> Unit,
    onPrintError: (String) -> Unit,
    featureFlags: ClinicFeatureFlags = ClinicFeatureFlags.ALL_ENABLED,
) {
    val context = LocalContext.current
    var isHindiPreview by remember(record.rxId, record.diagnosis, record.medicines) {
        mutableStateOf(false)
    }
    var printMode by remember { mutableStateOf(0) } // 0: A4, 1: 80mm, 2: 58mm
    var showBluetoothDialog by remember { mutableStateOf(false) }
    var bluetoothRefreshTick by remember { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(featureFlags.printModes, featureFlags.hindiConvert) {
        if (!featureFlags.printModes && printMode != 0) printMode = 0
        if (!featureFlags.hindiConvert && isHindiPreview) isHindiPreview = false
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        bluetoothRefreshTick += 1
        showBluetoothDialog = true
    }

    fun requestBluetoothAndOpenPicker() {
        val needed = BluetoothThermalPrinterHelper.requiredPermissions()
        if (needed.isNotEmpty() && !BluetoothThermalPrinterHelper.hasBluetoothConnectPermission(context)) {
            bluetoothPermissionLauncher.launch(needed)
        } else {
            bluetoothRefreshTick += 1
            showBluetoothDialog = true
        }
    }

    val effectiveRecord = remember(record, isHindiPreview) {
        if (isHindiPreview) RxCatalog.convertRecordToHindi(record) else record
    }

    BackHandler(onBack = onClose)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when (printMode) {
                                1 -> "80mm Thermal Preview"
                                2 -> "58mm Thermal Preview"
                                else -> "A4 Prescription Preview"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${effectiveRecord.rxId} · ${effectiveRecord.patientName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("preview_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            RxPrintHelper.sharePrescriptionSummary(context, clinicProfile, effectiveRecord)
                        },
                        modifier = Modifier.testTag("share_rx_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.share_rx_summary),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (featureFlags.whatsappShare) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    RxPrintHelper.openWhatsAppRxShare(
                                        context = context,
                                        clinic = clinicProfile,
                                        record = effectiveRecord,
                                        onError = onPrintError,
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF15803D),
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("whatsapp_share_preview_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.send_whatsapp_rx),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Button(
                                onClick = {
                                    RxPrintHelper.openWhatsAppFollowUpReminder(
                                        context = context,
                                        clinic = clinicProfile,
                                        record = effectiveRecord,
                                        onError = onPrintError,
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0D9488),
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("whatsapp_followup_reminder_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "💬 Follow-up",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    if (printMode > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { requestBluetoothAndOpenPicker() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1D4ED8),
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("bluetooth_thermal_print_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "🛜 Bluetooth Thermal",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = {
                                    if (printMode == 1) {
                                        RxPrintHelper.printPrescriptionThermal80mm(context, clinicProfile, effectiveRecord, onPrintError)
                                    } else {
                                        RxPrintHelper.printPrescriptionThermal58mm(context, clinicProfile, effectiveRecord, onPrintError)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0D9488),
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("system_thermal_print_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "🖨️ System Thermal",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                RxPrintHelper.printPrescriptionA4(
                                    context = context,
                                    clinic = clinicProfile,
                                    record = effectiveRecord,
                                    onError = onPrintError,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("launch_print_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.print_rx_pdf),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Print Layout Quick Toggles (Hindi Mode, Header & Footer visibility)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = printMode == 0,
                    onClick = { printMode = 0 },
                    label = { Text("📄 A4 Sheet", style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("print_mode_a4"),
                )
                if (featureFlags.printModes) {
                    FilterChip(
                        selected = printMode == 1,
                        onClick = { printMode = 1 },
                        label = { Text("🖨️ 80mm Thermal", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("print_mode_80mm"),
                    )
                    FilterChip(
                        selected = printMode == 2,
                        onClick = { printMode = 2 },
                        label = { Text("🧾 58mm (2-Inch)", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("print_mode_58mm"),
                    )
                }
                if (featureFlags.hindiConvert) {
                    FilterChip(
                        selected = isHindiPreview,
                        onClick = { isHindiPreview = !isHindiPreview },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    if (isHindiPreview) R.string.preview_hindi_active else R.string.preview_hindi_me
                                ),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFFF7ED),
                            selectedLabelColor = Color(0xFF9A3412),
                            selectedLeadingIconColor = Color(0xFFEA580C),
                        ),
                        modifier = Modifier.testTag("toggle_preview_hindi_button"),
                    )
                }
                FilterChip(
                    selected = clinicProfile.hideHeaderOnPrint,
                    onClick = onTogglePrintHeader,
                    leadingIcon = {
                        Icon(
                            imageVector = if (clinicProfile.hideHeaderOnPrint) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = if (clinicProfile.hideHeaderOnPrint) "Header Hidden" else "Hide Header",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    modifier = Modifier.testTag("toggle_preview_header_button"),
                )
                FilterChip(
                    selected = clinicProfile.hideFooterOnPrint,
                    onClick = onTogglePrintFooter,
                    leadingIcon = {
                        Icon(
                            imageVector = if (clinicProfile.hideFooterOnPrint) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = if (clinicProfile.hideFooterOnPrint) "Footer Hidden" else "Hide Footer",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    modifier = Modifier.testTag("toggle_preview_footer_button"),
                )
            }

            // Crisp Paper-White A4 Prescription Sheet Preview
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("a4_prescription_sheet"),
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, HairlineSlate),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    // 1. Clinic Letterhead (or Pre-Printed Pad Margin Spacer when hidden)
                    if (clinicProfile.hideHeaderOnPrint) {
                        Surface(
                            color = Color(0xFFF8FAFA),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HairlineSlate),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (printMode > 0) {
                                        "Header Hidden (Clinic header will be omitted on Thermal & Bluetooth print)"
                                    } else {
                                        "Header Hidden (Blank margin reserved for pre-printed clinic pad)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Text(
                                    text = clinicProfile.clinicName,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = SourceSerifFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = SurgicalTeal,
                                )
                                if (clinicProfile.address.isNotBlank()) {
                                    Text(
                                        text = clinicProfile.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate,
                                    )
                                }
                                if (clinicProfile.contactNumber.isNotBlank()) {
                                    Text(
                                        text = "Tel: ${clinicProfile.contactNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text(
                                    text = clinicProfile.doctorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkCharcoal,
                                    textAlign = TextAlign.End,
                                )
                                if (clinicProfile.qualification.isNotBlank()) {
                                    Text(
                                        text = clinicProfile.qualification,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = SurgicalTeal,
                                        textAlign = TextAlign.End,
                                    )
                                }
                                if (clinicProfile.registrationNo.isNotBlank()) {
                                    Text(
                                        text = clinicProfile.registrationNo,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate,
                                        textAlign = TextAlign.End,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(SurgicalTeal)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Rx ID & Date Strip
                    Surface(
                        color = Color(0xFFF3F7F7),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, HairlineSlate),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Rx ID: ${record.rxId}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = SurgicalTeal,
                            )
                            Text(
                                text = "Date: ${RxPrintHelper.formatDisplayDate(record.dateIso)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkCharcoal,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 3. Patient Demographics
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PaperField("PATIENT NAME", record.patientName, Modifier.weight(1.4f))
                        PaperField("AGE / GENDER", "${record.formattedAge} / ${record.gender.label}", Modifier.weight(1f))
                    }
                    if (record.phone.isNotBlank() || record.address.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (record.phone.isNotBlank()) {
                                PaperField("PHONE", record.phone, Modifier.weight(1f))
                            }
                            if (record.address.isNotBlank()) {
                                PaperField("ADDRESS", record.address, Modifier.weight(1.4f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 4. Vitals 4-Column Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PaperVitalBox("BP", record.bloodPressure.ifBlank { "—" }, Modifier.weight(1f))
                        PaperVitalBox("WEIGHT", record.weight.ifBlank { "—" }, Modifier.weight(1f))
                        PaperVitalBox("PULSE", record.pulse.ifBlank { "—" }, Modifier.weight(1f))
                        PaperVitalBox("SpO2", record.spo2.ifBlank { "—" }, Modifier.weight(1f))
                    }

                    // 5. Diagnosis
                    if (effectiveRecord.diagnosis.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = Color(0xFFF8FAFA),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HairlineSlate),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "DIAGNOSIS / CHIEF COMPLAINTS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SurgicalTeal,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = effectiveRecord.diagnosis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkCharcoal,
                                )
                            }
                        }
                    }

                    // 5b. Advised Investigations / Lab Tests
                    if (record.labTests.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = Color(0xFFF0F9FF),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_lab_tests_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.advised_labs_title),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF0369A1),
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    record.labTests.forEach { testName ->
                                        Surface(
                                            color = Color(0xFFE0F2FE),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                                        ) {
                                            Text(
                                                text = testName,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = Color(0xFF0C4A6E),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // 6. Rx Symbol + Prescribed Medicines Table
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "℞",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = SourceSerifFontFamily,
                                fontSize = 34.sp,
                            ),
                            color = SurgicalTeal,
                        )
                        Text(
                            text = "PRESCRIBED MEDICINES",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            ),
                            color = MutedSlate,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Table Header
                    Surface(
                        color = SurgicalTeal,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "#",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.width(22.dp),
                            )
                            Text(
                                text = "MEDICINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.weight(1.7f),
                            )
                            Text(
                                text = "DOSE / TIMING",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.weight(1.2f),
                            )
                            Text(
                                text = "DAYS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.7f),
                            )
                        }
                    }

                    if (effectiveRecord.medicines.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No medicines listed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate,
                            )
                        }
                    } else {
                        effectiveRecord.medicines.forEachIndexed { idx, med ->
                            val rowBg = if (idx % 2 == 1) Color(0xFFFAFCFC) else Color.White
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MutedSlate,
                                    modifier = Modifier.width(22.dp),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1.7f)
                                        .padding(end = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = med.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = InkCharcoal,
                                    )
                                    val visual = remember(med.doseFrequency, med.timingInstructions, med.hindiInstruction) {
                                        com.example.util.MedicineVisualSchedule.parse(med)
                                    }
                                    if (visual.hasAnySlot) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            if (visual.isSos && visual.morning == null && visual.afternoon == null && visual.night == null) {
                                                SchedulePill("🆘 SOS · ज़रूरत पर", Color(0xFFFEE2E2), Color(0xFF991B1B))
                                            } else {
                                                visual.morning?.let {
                                                    SchedulePill("☀️ सुबह $it", Color(0xFFFEF3C7), Color(0xFF92400E))
                                                }
                                                visual.afternoon?.let {
                                                    SchedulePill("🌤️ दोपहर $it", Color(0xFFFFEDD5), Color(0xFF9A3412))
                                                }
                                                visual.night?.let {
                                                    SchedulePill("🌙 रात $it", Color(0xFFE0E7FF), Color(0xFF312E81))
                                                }
                                            }
                                            if (visual.mealTiming != com.example.util.MedicineVisualSchedule.MealTiming.NONE) {
                                                SchedulePill(
                                                    "${visual.mealTiming.icon} ${visual.mealTiming.hindiLabel}",
                                                    Color(0xFFF1F5F9),
                                                    Color(0xFF334155),
                                                )
                                            }
                                        }
                                    }
                                    if (med.hindiInstruction.isNotBlank()) {
                                        Text(
                                            text = med.hindiInstruction,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            color = SurgicalTeal,
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .padding(end = 6.dp),
                                ) {
                                    if (med.doseFrequency.isNotBlank()) {
                                        Text(
                                            text = med.doseFrequency,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = SurgicalTeal,
                                        )
                                    }
                                    if (med.timingInstructions.isNotBlank()) {
                                        Text(
                                            text = med.timingInstructions,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSlate,
                                        )
                                    }
                                }
                                Text(
                                    text = med.duration.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = InkCharcoal,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.7f),
                                )
                            }
                            HorizontalDivider(color = Color(0xFFE6EFEF))
                        }
                    }

                    // Auto-matched Diet & Lifestyle Advice on Prescription Sheet
                    val matchedDiet = remember(record.diagnosis) {
                        findMatchingDietPreset(record.diagnosis)
                    }
                    if (matchedDiet != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = Color(0xFFF0FDF4),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_diet_advice_card"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "🥗 आहार एवं दिनचर्या सलाह (डाइट चार्ट) — ${matchedDiet.conditionHindi}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF166534),
                                )
                                Text(
                                    text = "🟢 क्या खाएं: ${matchedDiet.foodsToEat}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = Color(0xFF14532D),
                                )
                                Text(
                                    text = "🔴 परहेज (क्या न खाएं): ${matchedDiet.foodsToAvoid}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = Color(0xFF991B1B),
                                )
                                Text(
                                    text = "🏃 दिनचर्या: ${matchedDiet.lifestyleAdvice}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = Color(0xFF1E3A8A),
                                )
                            }
                        }
                    }

                    if (record.followUpDateIso.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = Color(0xFFF0FDFA),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SurgicalTeal.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_followup_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "NEXT VISIT / FOLLOW-UP DATE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SurgicalTeal,
                                )
                                Text(
                                    text = RxPrintHelper.formatDisplayDate(record.followUpDateIso),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkCharcoal,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // 7. Doctor Signature Footer (optional)
                    if (clinicProfile.hideFooterOnPrint) {
                        Surface(
                            color = Color(0xFFF8FAFA),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HairlineSlate),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Footer Hidden on Print (Omitted on A4 sheet)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        HorizontalDivider(color = HairlineSlate)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = "Generated digitally via MediRx Pro.\nBring this prescription on follow-up.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                color = MutedSlate,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.widthIn(min = 140.dp),
                            ) {
                                Spacer(modifier = Modifier.height(18.dp))
                                Box(
                                    modifier = Modifier
                                        .width(140.dp)
                                        .height(1.2.dp)
                                        .background(InkCharcoal)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = clinicProfile.doctorName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = InkCharcoal,
                                )
                                if (clinicProfile.registrationNo.isNotBlank()) {
                                    Text(
                                        text = clinicProfile.registrationNo,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MutedSlate,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBluetoothDialog) {
        val printerResult = remember(bluetoothRefreshTick) {
            BluetoothThermalPrinterHelper.getPairedPrintersSafe(context)
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBluetoothDialog = false },
            title = { Text("Bluetooth Thermal Printer") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Hide Clinic Header",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Omit clinic name, doctor & address on slip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                androidx.compose.material3.Switch(
                                    checked = clinicProfile.hideHeaderOnPrint,
                                    onCheckedChange = { onTogglePrintHeader() },
                                    modifier = Modifier.testTag("bluetooth_hide_header_switch"),
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Hide Footer",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Omit bottom thank-you message",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                androidx.compose.material3.Switch(
                                    checked = clinicProfile.hideFooterOnPrint,
                                    onCheckedChange = { onTogglePrintFooter() },
                                    modifier = Modifier.testTag("bluetooth_hide_footer_switch"),
                                )
                            }
                        }
                    }

                    when (printerResult) {
                        PairedPrintersResult.NotSupported -> {
                            Text(
                                text = "Bluetooth is not available on this device. Please use 'System Thermal' to print via Android Print Service.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        PairedPrintersResult.PermissionRequired -> {
                            Text(
                                text = "Bluetooth (Nearby Devices) permission is required to list and connect to your paired thermal printer.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(
                                onClick = {
                                    val needed = BluetoothThermalPrinterHelper.requiredPermissions()
                                    if (needed.isNotEmpty()) {
                                        bluetoothPermissionLauncher.launch(needed)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bluetooth_grant_permission_button"),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("Allow Bluetooth Permission")
                            }
                        }
                        PairedPrintersResult.BluetoothDisabled -> {
                            Text(
                                text = "Bluetooth is currently OFF. Please turn ON Bluetooth and pair your 58mm/80mm thermal printer.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                    } catch (_: Exception) {
                                        onPrintError("Please open Android Bluetooth Settings manually.")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bluetooth_open_settings_button"),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("Open Bluetooth Settings")
                            }
                        }
                        is PairedPrintersResult.Ready -> {
                            if (printerResult.printers.isEmpty()) {
                                Text(
                                    text = "No paired Bluetooth printers found. Please pair your 58mm/80mm thermal printer in Android Bluetooth Settings first, then tap Refresh.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                androidx.compose.material3.OutlinedButton(
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                        } catch (_: Exception) {
                                            onPrintError("Please open Android Bluetooth Settings manually.")
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bluetooth_open_settings_button"),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text("Open Bluetooth Settings")
                                }
                            } else {
                                Text(
                                    text = "Select your paired Bluetooth thermal printer:",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                printerResult.printers.forEach { printer ->
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = {
                                            showBluetoothDialog = false
                                            BluetoothThermalPrinterHelper.printViaBluetooth(
                                                context = context,
                                                device = printer.device,
                                                clinic = clinicProfile,
                                                record = effectiveRecord,
                                                is58mm = (printMode == 2),
                                                hideHeader = clinicProfile.hideHeaderOnPrint,
                                                hideFooter = clinicProfile.hideFooterOnPrint,
                                                dietLookupDiagnosis = record.diagnosis,
                                                onError = { err -> onPrintError("Bluetooth Error: $err") },
                                                onSuccess = { onPrintError("Successfully printed via Bluetooth!") },
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.Start,
                                        ) {
                                            Text(
                                                text = printer.name,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (printer.address.isNotBlank()) {
                                                Text(
                                                    text = printer.address,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { bluetoothRefreshTick += 1 },
                    modifier = Modifier.testTag("bluetooth_refresh_button"),
                ) {
                    Text("Refresh")
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showBluetoothDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun PaperField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = MutedSlate,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = InkCharcoal,
        )
    }
}

@Composable
private fun PaperVitalBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xFFF9FBFB),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, HairlineSlate),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MutedSlate,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = InkCharcoal,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SchedulePill(
    label: String,
    bgColor: Color,
    textColor: Color,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.8.dp, textColor.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = textColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
