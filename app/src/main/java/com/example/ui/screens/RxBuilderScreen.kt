package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.cloud.ClinicFeatureFlags
import com.example.data.model.AgeUnit
import com.example.data.model.ClinicProfile
import com.example.data.model.ComplaintItem
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.Gender
import com.example.data.model.MedicineItem
import com.example.data.model.PaymentMode
import com.example.data.model.PrescriptionRecord
import com.example.data.model.RxAutoGenerator
import com.example.data.model.RxCatalog
import com.example.data.model.RxQuickTemplate
import com.example.data.model.SavedMedicine
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.DeleteOutline
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.example.util.ClinicalSafetyEngine
import com.example.util.EmergencyTriageEngine
import com.example.util.ParsedVoiceRx
import com.example.util.VitalUnitFormatter
import com.example.util.VoiceRxParser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.InputChip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.ai.AttachmentKind
import com.example.data.ai.ReportAttachment
import com.example.data.ai.ReportProblemFinding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.ui.components.ApplyTemplateConfirmDialog
import com.example.ui.components.ClinicHeaderCard
import com.example.ui.components.EmergencyRedFlagBanner
import com.example.ui.components.LastVisitPreviewDialog
import com.example.ui.components.MedicineRowEditor
import com.example.ui.components.PatientCareLeafletsDialog
import com.example.ui.components.ProtocolTemplatesBar
import com.example.ui.components.ReportAnalysisBreakdownCard
import com.example.ui.components.ReturningPatientBannerCard
import com.example.ui.components.SaveProtocolTemplateDialog
import com.example.ui.components.findMatchingDietPreset
import com.example.ui.theme.EditBannerContainerDark
import com.example.ui.theme.EditBannerContainerLight
import com.example.ui.theme.EditBannerTextDark
import com.example.ui.theme.EditBannerTextLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SourceSerifFontFamily
import com.example.ui.viewmodel.ReportScanUiState
import com.example.ui.viewmodel.RxFormState
import com.example.ui.viewmodel.VoiceDictationMode
import java.text.SimpleDateFormat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.util.AdminMasterStore
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RxBuilderScreen(
    clinicProfile: ClinicProfile,
    formState: RxFormState,
    savedMedicines: List<SavedMedicine>,
    protocolTemplates: List<CustomProtocolTemplate>,
    returningPatientMatch: PrescriptionRecord?,
    reportScanState: ReportScanUiState,
    onAddAttachments: (List<ReportAttachment>) -> Unit,
    onRemoveAttachment: (Uri) -> Unit,
    onReanalyzeAttachments: () -> Unit,
    onClearAttachments: () -> Unit,
    onDismissReportScan: () -> Unit,
    onAddReportFindingToRx: (ReportProblemFinding) -> Unit = {},
    onReapplyReportToRx: () -> Unit = {},
    onAttachReportSummaryToRx: () -> Unit = {},
    onAnalyzeManualReportText: (String) -> Unit = {},
    onEditClinicClick: () -> Unit,
    onToggleHideHeader: () -> Unit,
    onRxIdChange: (String) -> Unit,
    onDateIsoChange: (String) -> Unit,
    onFollowUpDateIsoChange: (String) -> Unit,
    onSetFollowUpAfterDays: (Int) -> Unit,
    onPatientNameChange: (String) -> Unit,
    onAgeValueChange: (String) -> Unit,
    onAgeUnitChange: (AgeUnit) -> Unit,
    onGenderChange: (Gender) -> Unit,
    onPhoneChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onBloodPressureChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
    onPulseChange: (String) -> Unit,
    onSpo2Change: (String) -> Unit,
    onAddComplaint: () -> Unit,
    onRemoveComplaint: (String) -> Unit,
    onUpdateComplaint: (String, (ComplaintItem) -> ComplaintItem) -> Unit,
    onAddQuickComplaint: (String) -> Unit,
    onDiagnosisChange: (String) -> Unit,
    onToggleLabTest: (String) -> Unit,
    onCustomLabTestInputChange: (String) -> Unit,
    onAddCustomLabTest: () -> Unit,
    onRemoveLabTest: (String) -> Unit,
    onAutoSuggestLabTests: () -> Unit,
    onClearLabTests: () -> Unit,
    onAddMedicine: () -> Unit,
    onRemoveMedicine: (String) -> Unit,
    onUpdateMedicine: (String, (MedicineItem) -> MedicineItem) -> Unit,
    onAddSavedMedicineChip: (SavedMedicine) -> Unit,
    onApplyQuickTemplate: (RxQuickTemplate) -> Unit,
    onSaveAsProtocolTemplate: (String) -> Unit,
    onApplyProtocolTemplate: (CustomProtocolTemplate, Boolean) -> Unit,
    onDeleteProtocolTemplate: (CustomProtocolTemplate) -> Unit,
    onRepeatReturningPatient: (PrescriptionRecord) -> Unit,
    onAutoGenerateRx: (String?) -> Unit,
    onRegenerateRxId: () -> Unit,
    onConsultationFeeTextChange: (String) -> Unit,
    onSelectFeePreset: (Int) -> Unit,
    onPaymentModeChange: (PaymentMode) -> Unit,
    onSaveClick: () -> Unit,
    onSaveAndPrintClick: () -> Unit,
    onResetClick: () -> Unit,
    onConvertToHindi: () -> Unit,
    onRevertHindi: () -> Unit,
    onOpenDietChart: () -> Unit,
    onApplyVoiceParsed: (ParsedVoiceRx) -> Unit,
    voiceDictationMode: VoiceDictationMode = VoiceDictationMode.AUTO,
    onSetVoiceDictationMode: (VoiceDictationMode) -> Unit = {},
    onToggleAllergy: (String) -> Unit = {},
    onCustomAllergiesChange: (String) -> Unit = {},
    onPregnantLactatingChange: (Boolean) -> Unit = {},
    onOpenPediatricCalculator: () -> Unit = {},
    onOpenXRayAnalysis: () -> Unit = {},
    onOpenVisitPhotos: () -> Unit = {},
    featureFlags: ClinicFeatureFlags = ClinicFeatureFlags.ALL_ENABLED,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val liveLabTests by AdminMasterStore.labTests.collectAsStateWithLifecycle()
    val liveQuickComplaints by AdminMasterStore.quickComplaints.collectAsStateWithLifecycle()
    val liveFeePresets by AdminMasterStore.feePresets.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showFollowUpPicker by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var pendingTemplateConfirm by remember { mutableStateOf<CustomProtocolTemplate?>(null) }
    var lastVisitPreviewRecord by remember { mutableStateOf<PrescriptionRecord?>(null) }
    var showManualReportEntry by remember { mutableStateOf(false) }
    var manualReportText by remember { mutableStateOf("") }

    val speechRecognitionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenList = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = spokenList?.firstOrNull().orEmpty().trim()
            if (spokenText.isNotBlank()) {
                val parsed = VoiceRxParser.parseSpokenClinicalText(spokenText)
                onApplyVoiceParsed(parsed)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak complaints, vitals (BP/weight), or medicines...")
            }
            try {
                speechRecognitionLauncher.launch(intent)
            } catch (_: Exception) {
                Toast.makeText(context, "Voice recognition not available on this device", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(context, "Audio permission needed for Voice-to-Rx", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestVoiceDictation() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak complaints, vitals (BP/weight), or medicines...")
            }
            try {
                speechRecognitionLauncher.launch(intent)
            } catch (_: Exception) {
                Toast.makeText(context, "Voice recognition not available on this device", Toast.LENGTH_LONG).show()
            }
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun resolveDisplayName(uri: Uri, fallback: String): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    val multiReportPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                val items = uris.mapIndexed { i, uri ->
                    ReportAttachment(
                        uri = uri,
                        displayName = resolveDisplayName(uri, "Report Photo ${i + 1}"),
                        kind = AttachmentKind.LAB_REPORT,
                    )
                }
                onAddAttachments(items)
            }
        },
    )

    val multiDiseasePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                val items = uris.mapIndexed { i, uri ->
                    ReportAttachment(
                        uri = uri,
                        displayName = resolveDisplayName(uri, "Condition Photo ${i + 1}"),
                        kind = AttachmentKind.DISEASE_PHOTO,
                    )
                }
                onAddAttachments(items)
            }
        },
    )

    val multiPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                val items = uris.mapIndexed { i, uri ->
                    ReportAttachment(
                        uri = uri,
                        displayName = resolveDisplayName(uri, "Report File ${i + 1}"),
                        kind = AttachmentKind.LAB_REPORT,
                    )
                }
                onAddAttachments(items)
            }
        },
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onDateIsoChange(sdf.format(Date(millis)))
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showFollowUpPicker) {
        val followUpPickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showFollowUpPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        followUpPickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onFollowUpDateIsoChange(sdf.format(Date(millis)))
                        }
                        showFollowUpPicker = false
                    },
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFollowUpPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = followUpPickerState)
        }
    }

    if (showSaveTemplateDialog && featureFlags.protocolTemplates) {
        val suggestedName = formState.complaints
            .firstOrNull { it.text.isNotBlank() }
            ?.text
            ?.trim()
            ?.take(28)
            ?: ""
        SaveProtocolTemplateDialog(
            initialSuggestedName = suggestedName,
            onDismiss = { showSaveTemplateDialog = false },
            onSave = { name ->
                onSaveAsProtocolTemplate(name)
                showSaveTemplateDialog = false
            },
        )
    }

    pendingTemplateConfirm?.let { tpl ->
        ApplyTemplateConfirmDialog(
            template = tpl,
            onReplaceExisting = {
                onApplyProtocolTemplate(tpl, false)
                pendingTemplateConfirm = null
            },
            onAppendMedicines = {
                onApplyProtocolTemplate(tpl, true)
                pendingTemplateConfirm = null
            },
            onDismiss = { pendingTemplateConfirm = null },
        )
    }

    var showCareLeafletsDialog by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(featureFlags.careLeaflets, featureFlags.protocolTemplates) {
        if (!featureFlags.careLeaflets && showCareLeafletsDialog) showCareLeafletsDialog = false
        if (!featureFlags.protocolTemplates && showSaveTemplateDialog) showSaveTemplateDialog = false
    }

    if (showCareLeafletsDialog && featureFlags.careLeaflets) {
        val clinicalContext = buildString {
            formState.complaints.forEach { if (it.text.isNotBlank()) append(it.text).append(' ') }
            if (formState.diagnosis.isNotBlank()) append(formState.diagnosis)
        }
        PatientCareLeafletsDialog(
            clinicProfile = clinicProfile,
            patientName = formState.patientName,
            patientPhone = formState.phone,
            clinicalContextText = clinicalContext,
            onDismiss = { showCareLeafletsDialog = false },
            onShowMessage = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
        )
    }

    lastVisitPreviewRecord?.let { rec ->
        LastVisitPreviewDialog(
            record = rec,
            onDismiss = { lastVisitPreviewRecord = null },
            onRepeatFollowUpRx = { onRepeatReturningPatient(rec) },
        )
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Clinic Header Card (with Hide/Show Header support)
            item(key = "clinic_header") {
                ClinicHeaderCard(
                    profile = clinicProfile,
                    onEditClick = onEditClinicClick,
                    onToggleHideHeader = onToggleHideHeader,
                    showEditButton = featureFlags.clinicSettings,
                )
            }

            // 2. Editing Mode Indicator Banner
            item(key = "editing_banner") {
                val isDark = isSystemInDarkTheme()
                AnimatedVisibility(
                    visible = formState.isEditing,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        color = if (isDark) EditBannerContainerDark else EditBannerContainerLight,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            (if (isDark) EditBannerTextDark else EditBannerTextLight).copy(alpha = 0.35f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editing_mode_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EditNote,
                                    contentDescription = null,
                                    tint = if (isDark) EditBannerTextDark else EditBannerTextLight,
                                )
                                Column {
                                    Text(
                                        text = "${stringResource(R.string.editing_mode_banner)} · ${formState.rxId}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isDark) EditBannerTextDark else EditBannerTextLight,
                                    )
                                    Text(
                                        text = "Saving will update this existing patient prescription.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = (if (isDark) EditBannerTextDark else EditBannerTextLight).copy(alpha = 0.85f),
                                    )
                                }
                            }
                            TextButton(
                                onClick = onResetClick,
                                modifier = Modifier.testTag("cancel_edit_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.cancel_edit))
                            }
                        }
                    }
                }
            }

            // 2b. Upload Multiple Reports, X-Ray & Disease Photos Card
            if (featureFlags.reportOcr || featureFlags.xrayAi) {
            item(key = "upload_report_card") {
                SectionCard(title = "Upload Reports, X-Ray & Disease Photos (Auto-Fill Rx)") {
                    Text(
                        text = "Add lab reports (Photo/PDF), upload a photo of any visible illness, or open AI X-Ray Analysis to inspect chest/bone/dental radiographs & auto-fill Rx.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (featureFlags.reportOcr) {
                            Button(
                                onClick = {
                                    multiReportPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = reportScanState !is ReportScanUiState.Loading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upload_report_photo_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("+ Report Photos", maxLines = 1)
                            }
                        }

                        if (featureFlags.xrayAi) {
                            FilledTonalButton(
                                onClick = onOpenXRayAnalysis,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_xray_analysis_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Biotech,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("X-Ray Analysis", maxLines = 1)
                            }
                        }

                        if (featureFlags.reportOcr) {
                            FilledTonalButton(
                                onClick = {
                                    multiDiseasePhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = reportScanState !is ReportScanUiState.Loading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upload_disease_photo_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Healing,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("+ Disease Photo", maxLines = 1)
                            }

                            FilledTonalButton(
                                onClick = {
                                    multiPdfLauncher.launch(arrayOf("application/pdf", "image/*"))
                                },
                                enabled = reportScanState !is ReportScanUiState.Loading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upload_report_pdf_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("+ PDFs / Files", maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = { showManualReportEntry = !showManualReportEntry },
                                enabled = reportScanState !is ReportScanUiState.Loading,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("toggle_manual_report_entry_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EditNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (showManualReportEntry) "Hide Manual Entry" else "Paste / Enter Values", maxLines = 1)
                            }
                        }
                    }

                    AnimatedVisibility(visible = featureFlags.reportOcr && showManualReportEntry) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = manualReportText,
                                onValueChange = { manualReportText = it },
                                label = { Text("Paste Lab Report Text or Enter Values") },
                                placeholder = {
                                    Text("e.g. Name: Anita Verma, Age: 32 Female, Hb 9.2, RBC 4.4, MCV 68, MCH 22, WBC 12500, Neutrophils 78%, Lymphocytes 18%, SGOT 62, SGPT 40, Creatinine 1.3, TSH 7.4")
                                },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_report_text_input"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = {
                                        onAnalyzeManualReportText(manualReportText)
                                        showManualReportEntry = false
                                    },
                                    enabled = manualReportText.isNotBlank(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("analyze_manual_report_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analyze Values", maxLines = 1)
                                }
                                TextButton(
                                    onClick = {
                                        manualReportText = "Name: Anita Verma, Age: 32 Female, Hb: 9.2 g/dL, RBC: 4.5, MCV: 68 fL, MCH: 22 pg, WBC: 12400, Neutrophils: 78%, Lymphocytes: 16%, Platelets: 1.9 Lakh, SGOT: 64, SGPT: 42, Albumin: 3.8, Globulin: 3.4, Creatinine: 1.1, FBS: 138, HbA1c: 6.9, TSH: 7.2, Free T4: 0.7"
                                    },
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Sample Lab")
                                }
                            }
                        }
                    }

                    if (featureFlags.reportOcr && formState.attachedReports.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Attached (${formState.attachedReports.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = onReanalyzeAttachments,
                                    enabled = reportScanState !is ReportScanUiState.Loading,
                                ) {
                                    Text("Re-Analyze All")
                                }
                                TextButton(
                                    onClick = onClearAttachments,
                                    enabled = reportScanState !is ReportScanUiState.Loading,
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            formState.attachedReports.forEach { att ->
                                val isDisease = att.kind == AttachmentKind.DISEASE_PHOTO
                                InputChip(
                                    selected = isDisease,
                                    onClick = {},
                                    label = {
                                        Text(
                                            text = if (isDisease) "Photo: ${att.displayName}" else att.displayName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 170.dp),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isDisease) Icons.Filled.Healing else Icons.Filled.DocumentScanner,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { onRemoveAttachment(att.uri) },
                                            modifier = Modifier.size(20.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove ${att.displayName}",
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }

                    when (reportScanState) {
                        is ReportScanUiState.Idle -> Unit
                        is ReportScanUiState.Loading -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("report_scan_loading_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.5.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Analyzing ${reportScanState.label}...",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = "Detecting patient details, clinical findings & matching medicines.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        is ReportScanUiState.Success -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("report_scan_success_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "Auto-filled: ${reportScanState.summary}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = onDismissReportScan) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Dismiss report summary",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            reportScanState.result?.let { analysisResult ->
                                Spacer(modifier = Modifier.height(10.dp))
                                ReportAnalysisBreakdownCard(
                                    result = analysisResult,
                                    onAddFindingToRx = onAddReportFindingToRx,
                                    onReapplyAllToRx = onReapplyReportToRx,
                                    clinicProfile = clinicProfile,
                                    patientPhoneFallback = formState.phone,
                                    onAttachSummaryToRx = onAttachReportSummaryToRx,
                                )
                            }
                        }

                        is ReportScanUiState.Error -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("report_scan_error_banner"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DocumentScanner,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        Text(
                                            text = reportScanState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(onClick = onDismissReportScan) {
                                            Text("Dismiss")
                                        }
                                        if (reportScanState.canRetry && formState.attachedReports.isNotEmpty()) {
                                            TextButton(onClick = onReanalyzeAttachments) {
                                                Text("Retry")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            // 3. Auto-Generated Rx ID & Date Card
            item(key = "rx_meta_card") {
                SectionCard(title = "Prescription Info") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = formState.rxId,
                            onValueChange = onRxIdChange,
                            label = { Text(stringResource(R.string.rx_id_label)) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            trailingIcon = {
                                if (!formState.isEditing) {
                                    IconButton(
                                        onClick = onRegenerateRxId,
                                        modifier = Modifier.testTag("regenerate_rx_id_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Auto-generate next Rx ID",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rx_id_input"),
                        )

                        OutlinedTextField(
                            value = formState.dateIso,
                            onValueChange = onDateIsoChange,
                            label = { Text(stringResource(R.string.rx_date_label)) },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.testTag("pick_date_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = stringResource(R.string.cd_pick_date),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rx_date_input"),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Next Visit / Follow-up Quick Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.next_followup_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (formState.followUpDateIso.isNotBlank()) {
                                TextButton(
                                    onClick = { onFollowUpDateIsoChange("") },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("clear_followup_date_button"),
                                ) {
                                    Text("Clear (${com.example.util.RxPrintHelper.formatDisplayDate(formState.followUpDateIso)})")
                                }
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(3, 5, 7, 15).forEach { days ->
                                val targetIso = com.example.util.RxPrintHelper.addDaysToIso(formState.dateIso, days)
                                val selected = formState.followUpDateIso == targetIso
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (selected) onFollowUpDateIsoChange("") else onSetFollowUpAfterDays(days)
                                    },
                                    label = { Text("$days Days") },
                                    modifier = Modifier.testTag("followup_days_$days"),
                                )
                            }
                            FilterChip(
                                selected = formState.followUpDateIso.isNotBlank() &&
                                    listOf(3, 5, 7, 15).none {
                                        com.example.util.RxPrintHelper.addDaysToIso(formState.dateIso, it) == formState.followUpDateIso
                                    },
                                onClick = { showFollowUpPicker = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        if (formState.followUpDateIso.isNotBlank()) {
                                            com.example.util.RxPrintHelper.formatDisplayDate(formState.followUpDateIso)
                                        } else {
                                            "Pick Date"
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("pick_followup_date_button"),
                            )
                        }
                    }
                }
            }

            // 4. Patient Details Card
            item(key = "patient_details_card") {
                SectionCard(title = stringResource(R.string.section_patient_details)) {
                    OutlinedTextField(
                        value = formState.patientName,
                        onValueChange = onPatientNameChange,
                        label = { Text(stringResource(R.string.patient_name_label)) },
                        leadingIcon = { Icon(Icons.Outlined.PersonOutline, contentDescription = null) },
                        isError = formState.patientNameError,
                        supportingText = if (formState.patientNameError) {
                            { Text(stringResource(R.string.patient_name_required)) }
                        } else null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("patient_name_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Age + Years/Months selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = formState.ageValue,
                            onValueChange = onAgeValueChange,
                            label = { Text(stringResource(R.string.age_label)) },
                            placeholder = { Text("34") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("patient_age_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AgeUnit.entries.forEach { unit ->
                                FilterChip(
                                    selected = formState.ageUnit == unit,
                                    onClick = { onAgeUnitChange(unit) },
                                    label = { Text(unit.label) },
                                    modifier = Modifier.testTag("age_unit_${unit.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Gender selector chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.gender_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Gender.entries.forEach { gender ->
                                FilterChip(
                                    selected = formState.gender == gender,
                                    onClick = { onGenderChange(gender) },
                                    label = { Text(gender.label) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("gender_chip_${gender.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = formState.phone,
                        onValueChange = onPhoneChange,
                        label = { Text(stringResource(R.string.phone_label)) },
                        placeholder = { Text("Optional — for quick search") },
                        leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("patient_phone_input"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = formState.address,
                        onValueChange = onAddressChange,
                        label = { Text(stringResource(R.string.address_label)) },
                        leadingIcon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("patient_address_input"),
                    )
                }
            }

            if (returningPatientMatch != null) {
                item(key = "returning_patient_banner") {
                    ReturningPatientBannerCard(
                        lastRecord = returningPatientMatch,
                        onRepeatFollowUpRx = { onRepeatReturningPatient(returningPatientMatch) },
                        onViewLastRx = { lastVisitPreviewRecord = returningPatientMatch },
                    )
                }
            }

            // 5. Vitals Section (Responsive 4-Column on wide screens / 2x2 Grid on compact phones)
            item(key = "vitals_card") {
                val emergencyTriage = remember(
                    formState.bloodPressure,
                    formState.pulse,
                    formState.spo2,
                    formState.complaints,
                    formState.diagnosis,
                    formState.gender,
                    formState.isPregnantLactating,
                ) {
                    EmergencyTriageEngine.evaluate(
                        bloodPressure = formState.bloodPressure,
                        pulse = formState.pulse,
                        spo2 = formState.spo2,
                        complaints = formState.complaints,
                        diagnosis = formState.diagnosis,
                        isFemale = formState.gender == Gender.FEMALE,
                        isPregnantLactating = formState.isPregnantLactating,
                    )
                }
                val bpStatus = emergencyTriage.vitalStatuses[EmergencyTriageEngine.VitalFieldType.BP]
                val pulseStatus = emergencyTriage.vitalStatuses[EmergencyTriageEngine.VitalFieldType.PULSE]
                val spo2Status = emergencyTriage.vitalStatuses[EmergencyTriageEngine.VitalFieldType.SPO2]

                SectionCard(title = stringResource(R.string.section_vitals)) {
                    val focusManager = LocalFocusManager.current
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            VitalField(
                                value = formState.bloodPressure,
                                onValueChange = onBloodPressureChange,
                                label = stringResource(R.string.vital_bp_label),
                                placeholder = "120/80 mmHg",
                                unitSuffix = "mmHg",
                                formatOnBlur = VitalUnitFormatter::formatBp,
                                imeAction = ImeAction.Next,
                                onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                                icon = Icons.Outlined.MonitorHeart,
                                testTag = "vital_bp_input",
                                vitalStatus = bpStatus,
                                modifier = Modifier.weight(1f),
                            )
                            VitalField(
                                value = formState.weight,
                                onValueChange = onWeightChange,
                                label = stringResource(R.string.vital_weight_label),
                                placeholder = "65 kg",
                                unitSuffix = "kg",
                                formatOnBlur = VitalUnitFormatter::formatWeight,
                                imeAction = ImeAction.Next,
                                onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                                icon = Icons.Outlined.Scale,
                                testTag = "vital_weight_input",
                                modifier = Modifier.weight(1f),
                            )
                            VitalField(
                                value = formState.pulse,
                                onValueChange = onPulseChange,
                                label = stringResource(R.string.vital_pulse_label),
                                placeholder = "78 bpm",
                                unitSuffix = "bpm",
                                formatOnBlur = VitalUnitFormatter::formatPulse,
                                imeAction = ImeAction.Next,
                                onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                                icon = Icons.Outlined.FavoriteBorder,
                                testTag = "vital_pulse_input",
                                vitalStatus = pulseStatus,
                                modifier = Modifier.weight(1f),
                            )
                            VitalField(
                                value = formState.spo2,
                                onValueChange = onSpo2Change,
                                label = stringResource(R.string.vital_spo2_label),
                                placeholder = "99%",
                                unitSuffix = "%",
                                formatOnBlur = VitalUnitFormatter::formatSpo2,
                                imeAction = ImeAction.Done,
                                onImeAction = { focusManager.clearFocus() },
                                icon = Icons.Outlined.Air,
                                testTag = "vital_spo2_input",
                                vitalStatus = spo2Status,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                VitalField(
                                    value = formState.bloodPressure,
                                    onValueChange = onBloodPressureChange,
                                    label = stringResource(R.string.vital_bp_label),
                                    placeholder = "120/80 mmHg",
                                    unitSuffix = "mmHg",
                                    formatOnBlur = VitalUnitFormatter::formatBp,
                                    imeAction = ImeAction.Next,
                                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                                    icon = Icons.Outlined.MonitorHeart,
                                    testTag = "vital_bp_input",
                                    vitalStatus = bpStatus,
                                    modifier = Modifier.weight(1f),
                                )
                                VitalField(
                                    value = formState.weight,
                                    onValueChange = onWeightChange,
                                    label = stringResource(R.string.vital_weight_label),
                                    placeholder = "65 kg",
                                    unitSuffix = "kg",
                                    formatOnBlur = VitalUnitFormatter::formatWeight,
                                    imeAction = ImeAction.Next,
                                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                                    icon = Icons.Outlined.Scale,
                                    testTag = "vital_weight_input",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                VitalField(
                                    value = formState.pulse,
                                    onValueChange = onPulseChange,
                                    label = stringResource(R.string.vital_pulse_label),
                                    placeholder = "78 bpm",
                                    unitSuffix = "bpm",
                                    formatOnBlur = VitalUnitFormatter::formatPulse,
                                    imeAction = ImeAction.Next,
                                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                                    icon = Icons.Outlined.FavoriteBorder,
                                    testTag = "vital_pulse_input",
                                    vitalStatus = pulseStatus,
                                    modifier = Modifier.weight(1f),
                                )
                                VitalField(
                                    value = formState.spo2,
                                    onValueChange = onSpo2Change,
                                    label = stringResource(R.string.vital_spo2_label),
                                    placeholder = "99%",
                                    unitSuffix = "%",
                                    formatOnBlur = VitalUnitFormatter::formatSpo2,
                                    imeAction = ImeAction.Done,
                                    onImeAction = { focusManager.clearFocus() },
                                    icon = Icons.Outlined.Air,
                                    testTag = "vital_spo2_input",
                                    vitalStatus = spo2Status,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    if (emergencyTriage.hasAlerts) {
                        Spacer(modifier = Modifier.height(12.dp))
                        EmergencyRedFlagBanner(
                            triage = emergencyTriage,
                            onAddEmergencyNoteToRx = { note ->
                                val existing = formState.diagnosis.trim()
                                val updated = when {
                                    existing.isBlank() -> note
                                    existing.contains("URGENT ER / HOSPITAL REFERRAL", ignoreCase = true) -> existing
                                    else -> "$existing\n$note"
                                }
                                onDiagnosisChange(updated)
                                Toast.makeText(
                                    context,
                                    "Emergency referral note added to Diagnosis",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        )
                    }
                }
            }

            // 5b. Patient Safety Profile (Allergies, Pregnancy Guard & Pediatric Weight-Based Dose Calculator)
            if (featureFlags.pediatricCalc || featureFlags.safetyAlerts) {
            item(key = "patient_safety_profile_card") {
                val isPediatric = remember(formState.ageValue, formState.ageUnit) {
                    RxAutoGenerator.isPediatricPatient(formState.ageValue, formState.ageUnit)
                }
                val parsedWeightKg = remember(formState.weight) {
                    ClinicalSafetyEngine.parseWeightKg(formState.weight)
                }
                val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val allergyAccent = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                val pregBg = if (isDark) Color(0xFF3B1228) else Color(0xFFFDF2F8)
                val pregBorder = if (isDark) Color(0xFFEC4899).copy(alpha = 0.55f) else Color(0xFFF9A8D4)
                val pregText = if (isDark) Color(0xFFF9A8D4) else Color(0xFF9D174D)

                SectionCard(title = "Safety Guard & Pediatric Dose (एलर्जी / बच्चों का डोज)") {
                    // Pediatric Dose Calculator Quick Strip
                    if (featureFlags.pediatricCalc) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPediatric) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            1.dp,
                            if (isPediatric) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ChildCare,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = "Pediatric Weight Dose Calculator",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (parsedWeightKg != null) {
                                            "Weight ${parsedWeightKg} kg → Exact ml syrup dose 1-tap add"
                                        } else {
                                            "बच्चे का वजन (kg) डालकर सटीक ml सिरप डोज निकालें"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onOpenPediatricCalculator,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("open_pediatric_calc_button"),
                            ) {
                                Text(
                                    text = "ml Calc",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    }

                    if (featureFlags.visitPhotos) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Compare,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Visit Timeline & Before/After Photos",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Skin, Dental, Ortho follow-up photo compare slider",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onOpenVisitPhotos,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("open_visit_photos_button"),
                                ) {
                                    Text(
                                        text = "Photos",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if ((featureFlags.pediatricCalc || featureFlags.visitPhotos) && featureFlags.safetyAlerts) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (featureFlags.safetyAlerts) {
                    // Known Drug Allergies Selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HealthAndSafety,
                            contentDescription = null,
                            tint = allergyAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Known Drug Allergies (मरीज की दवाई एलर्जी):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ClinicalSafetyEngine.commonAllergies.forEach { allergy ->
                            val selected = formState.knownAllergies.any { it.equals(allergy, ignoreCase = true) }
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleAllergy(allergy) },
                                label = {
                                    Text(
                                        text = if (selected) "⚠️ $allergy" else allergy,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                modifier = Modifier.testTag("allergy_chip_${allergy.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = formState.customAllergiesText,
                        onValueChange = onCustomAllergiesChange,
                        label = { Text("Other Allergy (optional)") },
                        placeholder = { Text("e.g., Ibuprofen, Egg, Latex...") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_allergy_input"),
                    )

                    // Pregnant / Lactating Guard (shown when Female)
                    if (formState.gender == Gender.FEMALE) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (formState.isPregnantLactating) pregBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                1.dp,
                                if (formState.isPregnantLactating) pregBorder else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pregnant / Lactating (गर्भवती / स्तनपान)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (formState.isPregnantLactating) pregText else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Auto-warns on NSAIDs, Quinolones, Tetracyclines, Statins, ARBs",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                androidx.compose.material3.Switch(
                                    checked = formState.isPregnantLactating,
                                    onCheckedChange = onPregnantLactatingChange,
                                    modifier = Modifier.testTag("pregnant_lactating_switch"),
                                )
                            }
                        }
                    }
                    }
                }
            }
            }

            // 6. Multiple Chief Complaints & Diagnosis Card + Smart Auto-Generate Rx
            item(key = "diagnosis_card") {
                var showConditionMenu by remember { mutableStateOf(false) }
                val isPediatric = remember(formState.ageValue, formState.ageUnit) {
                    RxAutoGenerator.isPediatricPatient(formState.ageValue, formState.ageUnit)
                }

                SectionCard(title = "Chief Complaints & Diagnosis") {
                    if (featureFlags.protocolTemplates) {
                        ProtocolTemplatesBar(
                            templates = protocolTemplates,
                            onSelectTemplate = { template ->
                                val hasMedicinesEntered = formState.medicines.any { it.name.isNotBlank() }
                                if (hasMedicinesEntered) {
                                    pendingTemplateConfirm = template
                                } else {
                                    onApplyProtocolTemplate(template, false)
                                }
                            },
                            onDeleteTemplate = onDeleteProtocolTemplate,
                        )
                        if (protocolTemplates.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    // Smart Voice & Diet Tools Strip
                    if (featureFlags.voiceRx || featureFlags.dietChart || featureFlags.careLeaflets) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_diet_clinical_assistant_strip"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Voice-to-Rx & Auto Diet (बोलकर Rx व डाइट)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Speak clinical symptoms in Hindi/English with Auto or Manual mode.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Mode Selector (Auto vs Manual)
                            if (featureFlags.voiceRx) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Mode:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = voiceDictationMode == VoiceDictationMode.AUTO,
                                        onClick = { onSetVoiceDictationMode(VoiceDictationMode.AUTO) },
                                        label = {
                                            Text(
                                                text = "⚡ Auto (ऑटो)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (voiceDictationMode == VoiceDictationMode.AUTO) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("mode_auto_chip"),
                                    )
                                    FilterChip(
                                        selected = voiceDictationMode == VoiceDictationMode.MANUAL,
                                        onClick = { onSetVoiceDictationMode(VoiceDictationMode.MANUAL) },
                                        label = {
                                            Text(
                                                text = "✍️ Manual (मैन्युअल)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (voiceDictationMode == VoiceDictationMode.MANUAL) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("mode_manual_chip"),
                                    )
                                }
                            }

                            // Mode explanation badge
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (voiceDictationMode == VoiceDictationMode.AUTO) {
                                        "⚡ Auto Mode ON: लक्षण बोलते ही ऑटोमैटिक दवाइयां Rx में जुड़ जाएंगी और डाइट चार्ट तैयार होकर खुल जाएगा।"
                                    } else {
                                        "✍️ Manual Mode ON: सिर्फ वही दवाइयां और नोट्स लिखे जाएंगे जो आप स्पष्ट रूप से बोलेंगे।"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (voiceDictationMode == VoiceDictationMode.AUTO) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                            }

                            if (featureFlags.voiceRx || featureFlags.dietChart) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (featureFlags.voiceRx) {
                                    Button(
                                        onClick = { requestVoiceDictation() },
                                        modifier = Modifier
                                            .weight(1.1f)
                                            .height(48.dp)
                                            .testTag("voice_to_rx_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    ) {
                                        Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (voiceDictationMode == VoiceDictationMode.AUTO) "Speak (Auto)" else "Speak (Manual)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                if (featureFlags.dietChart) {
                                    FilledTonalButton(
                                        onClick = onOpenDietChart,
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .height(48.dp)
                                            .testTag("auto_diet_chart_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Diet Chart",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            }

                            if (featureFlags.careLeaflets) {
                                OutlinedButton(
                                    onClick = { showCareLeafletsDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("open_care_leaflets_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "📖 Disease Care Leaflets (रोग देखभाल गाइड — Print / WhatsApp)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Quick 1-Tap Complaint Chips
                    Text(
                        text = "Quick Add Complaints (tap multiple)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        liveQuickComplaints.forEach { complaintLabel ->
                            val isSelected = formState.complaints.any {
                                it.text.equals(complaintLabel, ignoreCase = true)
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onAddQuickComplaint(complaintLabel) },
                                label = { Text(complaintLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("quick_complaint_${complaintLabel.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Multiple Dynamic Complaint Rows
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        formState.complaints.forEachIndexed { idx, complaint ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = complaint.text,
                                    onValueChange = { updated ->
                                        onUpdateComplaint(complaint.id) { it.copy(text = updated) }
                                    },
                                    label = { Text("Complaint #${idx + 1}", maxLines = 1) },
                                    placeholder = { Text("e.g., Fever, Dry cough") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .testTag("complaint_text_input_$idx"),
                                )

                                OutlinedTextField(
                                    value = complaint.duration,
                                    onValueChange = { updated ->
                                        onUpdateComplaint(complaint.id) { it.copy(duration = updated) }
                                    },
                                    label = { Text("Since", maxLines = 1) },
                                    placeholder = { Text("3 days") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .testTag("complaint_duration_input_$idx"),
                                )

                                IconButton(
                                    onClick = { onRemoveComplaint(complaint.id) },
                                    enabled = formState.complaints.size > 1 || complaint.text.isNotBlank(),
                                    modifier = Modifier.testTag("remove_complaint_button_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remove complaint",
                                        tint = if (formState.complaints.size > 1 || complaint.text.isNotBlank()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                    )
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = onAddComplaint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("add_complaint_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Another Complaint", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = formState.diagnosis,
                        onValueChange = onDiagnosisChange,
                        label = { Text("Diagnosis / Clinical Notes (Optional)") },
                        placeholder = { Text("Additional clinical findings, advice or follow-up...") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null) },
                        trailingIcon = if (featureFlags.voiceRx) {
                            {
                                IconButton(
                                    onClick = { requestVoiceDictation() },
                                    modifier = Modifier.testTag("mic_diagnosis_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = "Speak clinical notes",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        } else null,
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diagnosis_input"),
                    )

                    if (featureFlags.autoGenerateRx) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { onAutoGenerateRx(null) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("auto_generate_rx_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPediatric) "Auto-Generate Pediatric Rx" else "Auto-Generate Rx",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }

                        Box {
                            FilledTonalButton(
                                onClick = { showConditionMenu = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("condition_picker_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Conditions", style = MaterialTheme.typography.labelMedium)
                                Icon(
                                    imageVector = Icons.Filled.ExpandMore,
                                    contentDescription = "Choose clinical condition",
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = showConditionMenu,
                                onDismissRequest = { showConditionMenu = false },
                            ) {
                                RxAutoGenerator.availableConditions.forEach { condition ->
                                    DropdownMenuItem(
                                        text = { Text(condition, style = MaterialTheme.typography.bodyMedium) },
                                        onClick = {
                                            showConditionMenu = false
                                            onAutoGenerateRx(condition)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    }

                    if (featureFlags.hindiConvert || featureFlags.dietChart) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (featureFlags.hindiConvert) {
                            FilledTonalButton(
                                onClick = onConvertToHindi,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("one_click_hindi_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.one_click_hindi_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (formState.canRevertHindi) {
                                OutlinedButton(
                                    onClick = onRevertHindi,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("revert_hindi_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Restore original English text",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.revert_english_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (featureFlags.dietChart) {
                            FilledTonalButton(
                                onClick = onOpenDietChart,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("smart_row_diet_chart_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restaurant,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Diet",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    }
                }
            }

            // 6b. Recommended Lab Tests / Investigations Card (Right above Prescribed Medicines)
            if (featureFlags.labTests) {
            item(key = "recommended_labs_card") {
                val customTests = remember(formState.labTests) {
                    formState.labTests.filter { test ->
                        liveLabTests.none { it.equals(test, ignoreCase = true) }
                    }
                }
                SectionCard(title = stringResource(R.string.section_lab_tests)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tap any investigation chip or auto-suggest from problems",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (formState.labTests.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = "${formState.labTests.size} selected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(
                            onClick = onAutoSuggestLabTests,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("auto_suggest_labs_button"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = "Auto-Suggest Labs",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Auto-Suggest Labs",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        if (formState.labTests.isNotEmpty()) {
                            TextButton(
                                onClick = onClearLabTests,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("clear_lab_tests_button"),
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        liveLabTests.forEach { testName ->
                            val isSelected = formState.labTests.any {
                                it.equals(testName, ignoreCase = true)
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onToggleLabTest(testName) },
                                label = {
                                    Text(
                                        text = testName,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag(
                                    "lab_chip_${testName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                                ),
                            )
                        }
                    }

                    if (customTests.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            customTests.forEach { customTest ->
                                InputChip(
                                    selected = true,
                                    onClick = { onRemoveLabTest(customTest) },
                                    label = {
                                        Text(
                                            text = customTest,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove $customTest",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag(
                                        "custom_lab_chip_${customTest.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = formState.customLabTestInput,
                            onValueChange = onCustomLabTestInputChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.custom_lab_test_hint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_lab_test_input"),
                        )
                        FilledTonalButton(
                            onClick = onAddCustomLabTest,
                            enabled = formState.customLabTestInput.isNotBlank(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_custom_lab_test_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", maxLines = 1)
                        }
                    }
                }
            }
            }

            // 7. Medicines Header
            item(key = "medicines_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "℞",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = SourceSerifFontFamily,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = stringResource(R.string.section_medicines),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "Tap a dosage form or type for smart drug suggestions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (featureFlags.hindiConvert) {
                            FilledTonalButton(
                                onClick = onConvertToHindi,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("meds_one_click_hindi_button"),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Translate,
                                    contentDescription = "Convert medicine timing to Hindi",
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.dawai_timing_hindi_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "${formState.medicines.size} row${if (formState.medicines.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // 7a-safety. Live Clinical Safety Alerts (Allergy, Pregnancy, Drug-Drug Interactions, Duplicate Salts)
            if (featureFlags.safetyAlerts) {
            item(key = "clinical_safety_alerts_banner") {
                val safetyAlerts = remember(
                    formState.medicines,
                    formState.knownAllergies,
                    formState.customAllergiesText,
                    formState.gender,
                    formState.isPregnantLactating,
                ) {
                    ClinicalSafetyEngine.evaluateSafety(
                        medicines = formState.medicines,
                        selectedAllergies = formState.knownAllergies,
                        customAllergiesText = formState.customAllergiesText,
                        isFemale = formState.gender == Gender.FEMALE,
                        isPregnantLactating = formState.isPregnantLactating,
                    )
                }

                if (safetyAlerts.isNotEmpty()) {
                    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val criticalAlerts = safetyAlerts.filter { it.severity == ClinicalSafetyEngine.AlertSeverity.CRITICAL }
                    val warningAlerts = safetyAlerts.filter { it.severity == ClinicalSafetyEngine.AlertSeverity.WARNING }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clinical_safety_alerts_container"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (criticalAlerts.isNotEmpty()) {
                            val critBg = if (isDark) Color(0xFF331115) else Color(0xFFFEF2F2)
                            val critBorder = if (isDark) Color(0xFFEF4444).copy(alpha = 0.7f) else Color(0xFFF87171)
                            val critTitle = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                            val critText = if (isDark) Color(0xFFFEE2E2) else Color(0xFF7F1D1D)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = critBg,
                                border = BorderStroke(1.5.dp, critBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("critical_safety_alert_card"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GppBad,
                                            contentDescription = null,
                                            tint = critTitle,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "🚨 Clinical Safety Alert (${criticalAlerts.size} Critical)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = critTitle,
                                        )
                                    }
                                    criticalAlerts.forEach { alert ->
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = "• ${alert.title}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = critTitle,
                                            )
                                            Text(
                                                text = "  ${alert.detail}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = critText,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (warningAlerts.isNotEmpty()) {
                            val warnBg = if (isDark) Color(0xFF2E210A) else Color(0xFFFFFBEB)
                            val warnBorder = if (isDark) Color(0xFFF59E0B).copy(alpha = 0.65f) else Color(0xFFFCD34D)
                            val warnTitle = if (isDark) Color(0xFFFCD34D) else Color(0xFF92400E)
                            val warnText = if (isDark) Color(0xFFFEF3C7) else Color(0xFF78350F)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = warnBg,
                                border = BorderStroke(1.dp, warnBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warning_safety_alert_card"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = warnTitle,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "⚠️ Interaction / Duplicate Salt Alert (${warningAlerts.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = warnTitle,
                                        )
                                    }
                                    warningAlerts.forEach { alert ->
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = "• ${alert.title}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = warnTitle,
                                            )
                                            Text(
                                                text = "  ${alert.detail}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = warnText,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            // 7b. 1-Tap Fast Rx Presets
            if (featureFlags.protocolTemplates) {
            item(key = "quick_templates_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RxCatalog.quickTemplates.forEach { template ->
                        AssistChip(
                            onClick = { onApplyQuickTemplate(template) },
                            label = {
                                Text(
                                    text = template.title,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier.testTag("quick_template_${template.title.lowercase().replace(" ", "_")}"),
                        )
                    }
                }
            }
            }

            // 7c. Auto-Learned Frequent Clinic Medicines (Short-Name 1-Tap Chips)
            if (savedMedicines.isNotEmpty()) {
                item(key = "saved_medicines_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "My Saved Medicines (tap short name to add)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            savedMedicines.take(12).forEach { saved ->
                                AssistChip(
                                    onClick = { onAddSavedMedicineChip(saved) },
                                    label = {
                                        Text(
                                            text = saved.shortName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("saved_med_chip_${saved.normalizedKey}"),
                                )
                            }
                        }
                    }
                }
            }

            // 8. Dynamic Medicine Rows
            itemsIndexed(
                items = formState.medicines,
                key = { _, item -> item.id },
            ) { index, medicine ->
                MedicineRowEditor(
                    index = index,
                    item = medicine,
                    savedMedicines = savedMedicines,
                    canDelete = formState.medicines.size > 1,
                    onUpdate = { transform -> onUpdateMedicine(medicine.id, transform) },
                    onDelete = { onRemoveMedicine(medicine.id) },
                )
            }

            // 9. Add Medicine Button
            item(key = "add_medicine_action") {
                FilledTonalButton(
                    onClick = onAddMedicine,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_medicine_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.add_medicine),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            // 9.5 Inline Auto Diet & Lifestyle Advice Preview Card (auto-matched to complaints/diagnosis)
            if (featureFlags.dietChart) {
            item(key = "inline_auto_diet_card") {
                val complaintsSummary = formState.complaints
                    .filter { it.text.isNotBlank() }
                    .joinToString(", ") { it.text }
                val matchedDiet = remember(formState.diagnosis, complaintsSummary) {
                    findMatchingDietPreset(formState.diagnosis, complaintsSummary)
                }
                val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val cardBg = if (isDark) Color(0xFF0C221A) else Color(0xFFF0FDF4)
                val cardBorder = if (isDark) Color(0xFF22C55E).copy(alpha = 0.45f) else Color(0xFF86EFAC)
                val eatTitle = if (isDark) Color(0xFF86EFAC) else Color(0xFF166534)
                val avoidTitle = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                val lifeTitle = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E40AF)
                val bodyTextColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_diet_preview_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restaurant,
                                    contentDescription = null,
                                    tint = eatTitle,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = "Auto Diet & Lifestyle Advice (डाइट चार्ट)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = eatTitle,
                                    )
                                    Text(
                                        text = matchedDiet?.condition ?: "लक्षण/समस्या चुनते ही ऑटो डाइट यहाँ दिखेगा",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = bodyTextColor.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onOpenDietChart,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("inline_open_diet_button"),
                            ) {
                                Text(
                                    text = "Edit / Print",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (matchedDiet != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "🟢 क्या खाएं: ${matchedDiet.foodsToEat}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bodyTextColor,
                                )
                                Text(
                                    text = "🔴 परहेज (न खाएं): ${matchedDiet.foodsToAvoid}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = avoidTitle.copy(alpha = 0.95f),
                                )
                                Text(
                                    text = "🏃 दिनचर्या: ${matchedDiet.lifestyleAdvice}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = lifeTitle.copy(alpha = 0.95f),
                                )
                            }
                        }
                    }
                }
            }
            }

            // 10. Action Buttons Footer Card
            item(key = "form_actions_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    tonalElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Consultation Fee & Payment Mode Tracker
                        if (featureFlags.billingFees) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.consultation_fee_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PaymentMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = formState.paymentMode == mode,
                                            onClick = { onPaymentModeChange(mode) },
                                            label = {
                                                Text(
                                                    text = mode.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            },
                                            modifier = Modifier.testTag("payment_mode_${mode.name.lowercase()}"),
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = formState.consultationFeeText,
                                onValueChange = onConsultationFeeTextChange,
                                label = { Text(stringResource(R.string.consultation_fee_label)) },
                                placeholder = { Text("0 (Free) or enter amount e.g. 200") },
                                prefix = {
                                    Text(
                                        text = "₹ ",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("consultation_fee_input"),
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                liveFeePresets.forEach { amount ->
                                    val selected = formState.consultationFeeText == amount.toString() ||
                                        (amount == 0 && formState.consultationFeeText == "0")
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectFeePreset(amount) },
                                        label = {
                                            Text(
                                                text = if (amount == 0) "₹0 (Free)" else "₹$amount",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        modifier = Modifier.testTag("fee_preset_$amount"),
                                    )
                                }
                            }
                        }
                        }

                        Button(
                            onClick = onSaveAndPrintClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_and_print_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.save_and_print),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onSaveClick,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("save_prescription_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (formState.isEditing) R.string.update_prescription
                                        else R.string.save_prescription
                                    ),
                                    maxLines = 1,
                                )
                            }

                            OutlinedButton(
                                onClick = onResetClick,
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(48.dp)
                                    .testTag("clear_reset_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.clear_reset_form),
                                    maxLines = 1,
                                )
                            }
                        }

                        if (featureFlags.protocolTemplates) {
                            OutlinedButton(
                                onClick = { showSaveTemplateDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_as_template_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.save_as_template_label),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun VitalField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    icon: ImageVector,
    testTag: String,
    vitalStatus: EmergencyTriageEngine.VitalStatus? = null,
    unitSuffix: String? = null,
    formatOnBlur: ((String) -> String)? = null,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val severity = vitalStatus?.severity ?: EmergencyTriageEngine.TriageSeverity.NORMAL
    val accentColor = when (severity) {
        EmergencyTriageEngine.TriageSeverity.CRITICAL -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        EmergencyTriageEngine.TriageSeverity.CAUTION -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        EmergencyTriageEngine.TriageSeverity.NORMAL -> MaterialTheme.colorScheme.primary
    }
    val hasAlert = severity != EmergencyTriageEngine.TriageSeverity.NORMAL
    var isFocused by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        placeholder = { Text(placeholder, maxLines = 1) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        },
        suffix = if (isFocused && !unitSuffix.isNullOrBlank() && value.isNotBlank() && !VitalUnitFormatter.hasUnit(value, unitSuffix)) {
            {
                Text(
                    text = unitSuffix,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                )
            }
        } else {
            null
        },
        supportingText = if (hasAlert && !vitalStatus?.badge.isNullOrBlank()) {
            {
                Text(
                    text = "⚠ ${vitalStatus!!.badge}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    maxLines = 1,
                )
            }
        } else {
            null
        },
        colors = if (hasAlert) {
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor,
                unfocusedBorderColor = accentColor.copy(alpha = 0.85f),
                focusedLabelColor = accentColor,
                unfocusedLabelColor = accentColor,
            )
        } else {
            OutlinedTextFieldDefaults.colors()
        },
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
        ),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction?.invoke() },
            onDone = { onImeAction?.invoke() },
        ),
        singleLine = true,
        modifier = modifier
            .testTag(testTag)
            .onFocusChanged { focusState ->
                if (focusState.isFocused && !isFocused) {
                    isFocused = true
                    if (!unitSuffix.isNullOrBlank() && value.isNotBlank()) {
                        val stripped = VitalUnitFormatter.stripTrailingUnit(value, unitSuffix)
                        if (stripped != value) {
                            onValueChange(stripped)
                        }
                    }
                } else if (!focusState.isFocused && isFocused) {
                    isFocused = false
                    if (formatOnBlur != null && value.isNotBlank()) {
                        val formatted = formatOnBlur(value)
                        if (formatted != value) {
                            onValueChange(formatted)
                        }
                    }
                }
            },
    )
}
