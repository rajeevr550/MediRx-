package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AttachmentKind
import com.example.data.ai.ReportAnalysisResult
import com.example.data.ai.ReportAnalyzer
import com.example.data.ai.ReportAttachment
import com.example.data.ai.ReportProblemFinding
import com.example.data.ai.XRayAnalysisResult
import com.example.data.ai.XRayAnalyzer
import com.example.data.ai.XRayRegion
import com.example.data.local.MediRxDatabase
import com.example.data.model.AgeUnit
import com.example.data.model.ClinicProfile
import com.example.data.model.ComplaintItem
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.Gender
import com.example.data.model.MedicineItem
import com.example.data.model.PaymentMode
import com.example.data.model.PrescriptionRecord
import com.example.data.model.ProtocolTemplateDefaults
import com.example.data.model.RxAutoGenerator
import com.example.data.model.RxCatalog
import com.example.data.model.SavedMedicine
import com.example.data.repository.ClinicRepository
import com.example.util.RxPrintHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

enum class MediRxTab {
    RX_BUILDER,
    XRAY_ANALYSIS,
    SAVED_RECORDS,
}

enum class RecordDateFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    THIS_WEEK("7 Days"),
}

enum class VoiceDictationMode {
    AUTO,
    MANUAL,
}

data class DietChartRequest(
    val patientName: String = "",
    val diagnosis: String = "",
    val complaintsText: String = "",
)

data class HindiConversionSnapshot(
    val complaints: List<ComplaintItem>,
    val diagnosis: String,
    val medicines: List<MedicineItem>,
)

data class RxFormState(
    val editingLocalId: Long? = null,
    val editingCreatedAtMillis: Long = 0L,
    val rxId: String = "RX-2026-001",
    val dateIso: String = RxPrintHelper.todayIso(),
    val followUpDateIso: String = "",
    val patientName: String = "",
    val patientNameError: Boolean = false,
    val ageValue: String = "",
    val ageUnit: AgeUnit = AgeUnit.YEARS,
    val gender: Gender = Gender.MALE,
    val phone: String = "",
    val address: String = "",
    val bloodPressure: String = "",
    val weight: String = "",
    val pulse: String = "",
    val spo2: String = "",
    val complaints: List<ComplaintItem> = listOf(ComplaintItem()),
    val diagnosis: String = "",
    val labTests: List<String> = emptyList(),
    val customLabTestInput: String = "",
    val medicines: List<MedicineItem> = listOf(MedicineItem()),
    val consultationFeeText: String = "",
    val paymentMode: PaymentMode = PaymentMode.CASH,
    val attachedReports: List<ReportAttachment> = emptyList(),
    val hindiSnapshot: HindiConversionSnapshot? = null,
    val knownAllergies: List<String> = emptyList(),
    val customAllergiesText: String = "",
    val isPregnantLactating: Boolean = false,
) {
    val isEditing: Boolean get() = editingLocalId != null
    val canRevertHindi: Boolean get() = hindiSnapshot != null
}

sealed interface ReportScanUiState {
    data object Idle : ReportScanUiState
    data class Loading(val fileCount: Int, val label: String) : ReportScanUiState
    data class Success(
        val summary: String,
        val result: ReportAnalysisResult? = null,
    ) : ReportScanUiState
    data class Error(
        val message: String,
        val canRetry: Boolean = true,
    ) : ReportScanUiState
}

sealed interface XRayScanUiState {
    data object Idle : XRayScanUiState
    data object Loading : XRayScanUiState
    data class Success(val result: XRayAnalysisResult) : XRayScanUiState
    data class Error(val message: String) : XRayScanUiState
}

data class XRayWorkspaceState(
    val selectedUri: Uri? = null,
    val selectedFileName: String = "",
    val selectedRegion: XRayRegion = XRayRegion.AUTO,
    val clinicalNotes: String = "",
)

class MediRxViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ClinicRepository = ClinicRepository(
        MediRxDatabase.getInstance(application).clinicDao()
    )
    private val reportAnalyzer: ReportAnalyzer by lazy { ReportAnalyzer() }
    private val xrayAnalyzer: XRayAnalyzer by lazy { XRayAnalyzer() }

    init {
        com.example.util.AdminMasterStore.ensureInitialized(application)
    }

    val clinicProfile: StateFlow<ClinicProfile> = repository.clinicProfile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ClinicProfile(),
    )

    val allPrescriptions: StateFlow<List<PrescriptionRecord>> = repository.prescriptions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val savedMedicines: StateFlow<List<SavedMedicine>> = repository.savedMedicines.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val protocolTemplates: StateFlow<List<CustomProtocolTemplate>> = repository.protocolTemplates.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProtocolTemplateDefaults.starterTemplates,
    )

    private val _activeTab = MutableStateFlow(MediRxTab.RX_BUILDER)
    val activeTab: StateFlow<MediRxTab> = _activeTab.asStateFlow()

    private val _formState = MutableStateFlow(RxFormState())
    val formState: StateFlow<RxFormState> = _formState.asStateFlow()

    val returningPatientMatch: StateFlow<PrescriptionRecord?> = combine(
        _formState,
        allPrescriptions,
    ) { state, records ->
        ProtocolTemplateDefaults.findLatestReturningPatient(
            records = records,
            patientNameInput = state.patientName,
            phoneInput = state.phone,
            excludeLocalId = state.editingLocalId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _dateFilter = MutableStateFlow(RecordDateFilter.ALL)
    val dateFilter: StateFlow<RecordDateFilter> = _dateFilter.asStateFlow()

    private val _previewRecord = MutableStateFlow<PrescriptionRecord?>(null)
    val previewRecord: StateFlow<PrescriptionRecord?> = _previewRecord.asStateFlow()

    private val _isClinicEditorOpen = MutableStateFlow(false)
    val isClinicEditorOpen: StateFlow<Boolean> = _isClinicEditorOpen.asStateFlow()

    private val _isMedicalCertificateOpen = MutableStateFlow(false)
    val isMedicalCertificateOpen: StateFlow<Boolean> = _isMedicalCertificateOpen.asStateFlow()

    fun openMedicalCertificate() {
        _isMedicalCertificateOpen.value = true
    }

    fun closeMedicalCertificate() {
        _isMedicalCertificateOpen.value = false
    }

    private val _dietChartRequest = MutableStateFlow<DietChartRequest?>(null)
    val dietChartRequest: StateFlow<DietChartRequest?> = _dietChartRequest.asStateFlow()

    fun openDietChart(patientName: String = "", diagnosis: String = "", complaintsText: String = "") {
        val form = _formState.value
        _dietChartRequest.value = DietChartRequest(
            patientName = patientName.ifBlank { form.patientName }.ifBlank { "Patient" },
            diagnosis = diagnosis.ifBlank { form.diagnosis },
            complaintsText = complaintsText.ifBlank { form.complaints.filter { it.text.isNotBlank() }.joinToString(", ") { it.text } },
        )
    }

    fun closeDietChart() {
        _dietChartRequest.value = null
    }

    private val _voiceDictationMode = MutableStateFlow(VoiceDictationMode.AUTO)
    val voiceDictationMode: StateFlow<VoiceDictationMode> = _voiceDictationMode.asStateFlow()

    fun setVoiceDictationMode(mode: VoiceDictationMode) {
        _voiceDictationMode.value = mode
    }

    private val _isPediatricCalculatorOpen = MutableStateFlow(false)
    val isPediatricCalculatorOpen: StateFlow<Boolean> = _isPediatricCalculatorOpen.asStateFlow()

    fun openPediatricCalculator() {
        _isPediatricCalculatorOpen.value = true
    }

    fun closePediatricCalculator() {
        _isPediatricCalculatorOpen.value = false
    }

    fun toggleAllergy(allergy: String) {
        _formState.update { state ->
            val exists = state.knownAllergies.any { it.equals(allergy, ignoreCase = true) }
            val next = if (exists) {
                state.knownAllergies.filterNot { it.equals(allergy, ignoreCase = true) }
            } else {
                state.knownAllergies + allergy
            }
            state.copy(knownAllergies = next)
        }
    }

    fun onCustomAllergiesChange(value: String) {
        _formState.update { it.copy(customAllergiesText = value) }
    }

    fun onPregnantLactatingChange(value: Boolean) {
        _formState.update { it.copy(isPregnantLactating = value) }
    }

    fun addCalculatedPediatricMedicine(medicine: MedicineItem, weightKg: Double) {
        _formState.update { state ->
            val updatedWeight = if (state.weight.isBlank()) {
                val wLabel = if (weightKg % 1.0 == 0.0) "${weightKg.toInt()} kg" else "$weightKg kg"
                wLabel
            } else {
                state.weight
            }
            val currentMeds = state.medicines.toMutableList()
            val emptyIdx = currentMeds.indexOfFirst { it.name.isBlank() }
            if (emptyIdx >= 0) {
                currentMeds[emptyIdx] = medicine
            } else {
                currentMeds.add(medicine)
            }
            state.copy(
                weight = updatedWeight,
                medicines = currentMeds,
            )
        }
        _snackbarEvents.tryEmit("Added ${medicine.name} (${medicine.doseFrequency}) to Rx")
    }

    fun applyVoiceParsedRx(parsed: com.example.util.ParsedVoiceRx, mode: VoiceDictationMode = _voiceDictationMode.value) {
        var generatedAutoRx: com.example.data.model.AutoGeneratedRx? = null

        _formState.update { current ->
            var updated = current

            // 1. Vitals
            parsed.detectedVitals["bp"]?.let {
                if (updated.bloodPressure.isBlank()) updated = updated.copy(bloodPressure = it)
            }
            parsed.detectedVitals["weight"]?.let {
                if (updated.weight.isBlank()) updated = updated.copy(weight = it)
            }
            parsed.detectedVitals["pulse"]?.let {
                if (updated.pulse.isBlank()) updated = updated.copy(pulse = it)
            }

            // 2. Complaints
            val newComplaints = updated.complaints.toMutableList()
            for (c in parsed.detectedComplaints) {
                if (newComplaints.none { it.text.equals(c.text, ignoreCase = true) }) {
                    val emptyIdx = newComplaints.indexOfFirst { it.text.isBlank() }
                    if (emptyIdx >= 0) {
                        newComplaints[emptyIdx] = c
                    } else {
                        newComplaints.add(c)
                    }
                }
            }
            updated = updated.copy(complaints = newComplaints)

            // 3. Diagnosis
            if (parsed.detectedDiagnosis.isNotBlank() && updated.diagnosis.isBlank()) {
                updated = updated.copy(diagnosis = parsed.detectedDiagnosis)
            }

            // 4. Medicines
            val newMeds = updated.medicines.toMutableList()

            // In Auto Mode: automatically generate standard clinical prescription from symptoms/diagnosis
            if (mode == VoiceDictationMode.AUTO) {
                val combinedProblems = buildString {
                    if (updated.diagnosis.isNotBlank()) append("${updated.diagnosis} ")
                    append(updated.complaints.filter { it.text.isNotBlank() }.joinToString(" ") { it.text })
                    append(" ${parsed.rawText}")
                }.trim()

                if (combinedProblems.isNotBlank()) {
                    val auto = RxAutoGenerator.generate(
                        diagnosisInput = combinedProblems,
                        ageValue = updated.ageValue,
                        ageUnit = updated.ageUnit,
                        bloodPressure = updated.bloodPressure,
                        spo2 = updated.spo2,
                    )
                    generatedAutoRx = auto

                    if (updated.diagnosis.isBlank() && auto.suggestedDiagnosis.isNotBlank()) {
                        updated = updated.copy(diagnosis = auto.suggestedDiagnosis)
                    }

                    // Add specifically spoken medicines first
                    for (m in parsed.detectedMedicines) {
                        if (newMeds.none { it.name.contains(m.name, ignoreCase = true) || m.name.contains(it.name, ignoreCase = true) }) {
                            val emptyIdx = newMeds.indexOfFirst { it.name.isBlank() }
                            if (emptyIdx >= 0) {
                                newMeds[emptyIdx] = m
                            } else {
                                newMeds.add(m)
                            }
                        }
                    }

                    // Auto-fill standard generic medicines from clinical auto-generator
                    for (m in auto.medicines) {
                        if (newMeds.none { it.name.contains(m.name, ignoreCase = true) || m.name.contains(it.name, ignoreCase = true) }) {
                            val emptyIdx = newMeds.indexOfFirst { it.name.isBlank() }
                            if (emptyIdx >= 0) {
                                newMeds[emptyIdx] = m
                            } else {
                                newMeds.add(m)
                            }
                        }
                    }

                    if (updated.labTests.isEmpty() && auto.recommendedLabTests.isNotEmpty()) {
                        updated = updated.copy(labTests = auto.recommendedLabTests.take(4))
                    }
                }
            } else {
                // In Manual Mode: Strictly add only explicitly dictated medicines
                for (m in parsed.detectedMedicines) {
                    if (newMeds.none { it.name.contains(m.name, ignoreCase = true) || m.name.contains(it.name, ignoreCase = true) }) {
                        val emptyIdx = newMeds.indexOfFirst { it.name.isBlank() }
                        if (emptyIdx >= 0) {
                            newMeds[emptyIdx] = m
                        } else {
                            newMeds.add(m)
                        }
                    }
                }
            }

            updated = updated.copy(medicines = newMeds)
            updated
        }

        if (mode == VoiceDictationMode.AUTO) {
            val form = _formState.value
            val complaintsSummary = form.complaints.filter { it.text.isNotBlank() }.joinToString(", ") { it.text }
            val targetDiagnosis = form.diagnosis.ifBlank { complaintsSummary }

            // Automatically open/link the matched Diet & Lifestyle advice
            openDietChart(
                patientName = form.patientName,
                diagnosis = targetDiagnosis,
                complaintsText = complaintsSummary,
            )

            val autoMedCount = generatedAutoRx?.medicines?.size ?: 0
            val msg = if (autoMedCount > 0) {
                "⚡ Auto Mode: $autoMedCount दवाइयां ऑटो-ऐड हुईं + डाइट चार्ट तैयार!"
            } else {
                "⚡ Auto Mode: लक्षण दर्ज + डाइट चार्ट तैयार!"
            }
            _snackbarEvents.tryEmit(msg)
        } else {
            val summaryParts = mutableListOf<String>()
            if (parsed.detectedComplaints.isNotEmpty()) summaryParts.add("${parsed.detectedComplaints.size} लक्षण")
            if (parsed.detectedDiagnosis.isNotBlank()) summaryParts.add("Dx: ${parsed.detectedDiagnosis}")
            if (parsed.detectedMedicines.isNotEmpty()) summaryParts.add("${parsed.detectedMedicines.size} दवा")
            if (parsed.detectedVitals.isNotEmpty()) summaryParts.add("Vitals: " + parsed.detectedVitals.entries.joinToString { "${it.key.uppercase()}=${it.value}" })

            val msg = if (summaryParts.isEmpty()) {
                "✍️ Manual Mode: सुना गया: \"${parsed.rawText.take(40)}\""
            } else {
                "✍️ Manual Mode: " + summaryParts.joinToString(" · ") + " (सिर्फ बोले गए शब्द)"
            }
            _snackbarEvents.tryEmit(msg)
        }
    }

    private val _reportScanState = MutableStateFlow<ReportScanUiState>(ReportScanUiState.Idle)
    val reportScanState: StateFlow<ReportScanUiState> = _reportScanState.asStateFlow()

    private val _xrayWorkspaceState = MutableStateFlow(XRayWorkspaceState())
    val xrayWorkspaceState: StateFlow<XRayWorkspaceState> = _xrayWorkspaceState.asStateFlow()

    private val _xrayScanState = MutableStateFlow<XRayScanUiState>(XRayScanUiState.Idle)
    val xrayScanState: StateFlow<XRayScanUiState> = _xrayScanState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val filteredPrescriptions: StateFlow<List<PrescriptionRecord>> = combine(
        allPrescriptions,
        _searchQuery,
        _dateFilter,
    ) { records, query, filter ->
        val today = RxPrintHelper.todayIso()
        val weekCutoffMillis = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
        val q = query.trim()

        records.filter { rec ->
            val matchesFilter = when (filter) {
                RecordDateFilter.ALL -> true
                RecordDateFilter.TODAY -> rec.dateIso == today
                RecordDateFilter.THIS_WEEK -> rec.updatedAtMillis >= weekCutoffMillis || rec.dateIso == today
            }
            val matchesQuery = if (q.isEmpty()) {
                true
            } else {
                rec.patientName.contains(q, ignoreCase = true) ||
                    rec.rxId.contains(q, ignoreCase = true) ||
                    rec.phone.contains(q, ignoreCase = true) ||
                    rec.dateIso.contains(q, ignoreCase = true) ||
                    RxPrintHelper.formatDisplayDate(rec.dateIso).contains(q, ignoreCase = true) ||
                    rec.diagnosis.contains(q, ignoreCase = true)
            }
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    init {
        refreshAutoGeneratedRxId()
        viewModelScope.launch {
            repository.seedStarterProtocolsIfNeeded()
            repository.backfillSavedMedicinesFromHistory()
        }
    }

    private fun refreshAutoGeneratedRxId() {
        viewModelScope.launch {
            val nextId = repository.generateNextRxId(Calendar.getInstance().get(Calendar.YEAR))
            _formState.update { current ->
                if (!current.isEditing) current.copy(rxId = nextId) else current
            }
        }
    }

    fun selectTab(tab: MediRxTab) {
        _activeTab.value = tab
    }

    fun openClinicEditor() {
        _isClinicEditorOpen.value = true
    }

    fun closeClinicEditor() {
        _isClinicEditorOpen.value = false
    }

    fun saveClinicProfile(updated: ClinicProfile) {
        viewModelScope.launch {
            repository.saveClinicProfile(updated)
            _isClinicEditorOpen.value = false
            _snackbarEvents.tryEmit("Clinic letterhead updated")
        }
    }

    fun toggleWorkspaceHeader() {
        val current = clinicProfile.value
        val next = !current.hideWorkspaceHeader
        viewModelScope.launch {
            repository.saveClinicProfile(current.copy(hideWorkspaceHeader = next))
        }
    }

    fun togglePrintHeader() {
        val current = clinicProfile.value
        val next = !current.hideHeaderOnPrint
        viewModelScope.launch {
            repository.saveClinicProfile(current.copy(hideHeaderOnPrint = next))
            _snackbarEvents.tryEmit(
                if (next) "Header hidden for pre-printed pad" else "Clinic header enabled on print"
            )
        }
    }

    fun togglePrintFooter() {
        val current = clinicProfile.value
        val next = !current.hideFooterOnPrint
        viewModelScope.launch {
            repository.saveClinicProfile(current.copy(hideFooterOnPrint = next))
            _snackbarEvents.tryEmit(
                if (next) "Footer hidden on print" else "Doctor signature footer enabled on print"
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateDateFilter(filter: RecordDateFilter) {
        _dateFilter.value = filter
    }

    fun openPrintPreview(record: PrescriptionRecord) {
        _previewRecord.value = record
    }

    fun closePrintPreview() {
        _previewRecord.value = null
    }

    // Form field updaters
    fun updateRxId(value: String) = _formState.update { it.copy(rxId = value) }
    fun updateDateIso(value: String) = _formState.update { it.copy(dateIso = value) }
    fun updateFollowUpDateIso(value: String) = _formState.update { it.copy(followUpDateIso = value) }
    fun setFollowUpAfterDays(days: Int) {
        _formState.update { state ->
            val targetDate = RxPrintHelper.addDaysToIso(state.dateIso, days)
            state.copy(followUpDateIso = targetDate)
        }
    }
    fun updatePatientName(value: String) = _formState.update {
        it.copy(patientName = value, patientNameError = false)
    }
    fun updateAgeValue(value: String) = _formState.update { it.copy(ageValue = value) }
    fun updateAgeUnit(unit: AgeUnit) = _formState.update { it.copy(ageUnit = unit) }
    fun updateGender(gender: Gender) = _formState.update { it.copy(gender = gender) }
    fun updatePhone(value: String) = _formState.update { it.copy(phone = value) }
    fun updateAddress(value: String) = _formState.update { it.copy(address = value) }
    fun updateBloodPressure(value: String) = _formState.update { it.copy(bloodPressure = value) }
    fun updateWeight(value: String) = _formState.update { it.copy(weight = value) }
    fun updatePulse(value: String) = _formState.update { it.copy(pulse = value) }
    fun updateSpo2(value: String) = _formState.update { it.copy(spo2 = value) }
    fun updateDiagnosis(value: String) = _formState.update { it.copy(diagnosis = value) }

    fun addComplaintRow() {
        _formState.update { state ->
            state.copy(complaints = state.complaints + ComplaintItem())
        }
    }

    fun removeComplaintRow(id: String) {
        _formState.update { state ->
            val remaining = state.complaints.filterNot { it.id == id }
            state.copy(complaints = remaining.ifEmpty { listOf(ComplaintItem()) })
        }
    }

    fun updateComplaint(id: String, transform: (ComplaintItem) -> ComplaintItem) {
        _formState.update { state ->
            state.copy(
                complaints = state.complaints.map { item ->
                    if (item.id == id) transform(item) else item
                }
            )
        }
    }

    fun addQuickComplaint(label: String) {
        _formState.update { state ->
            val alreadyExists = state.complaints.any { it.text.equals(label, ignoreCase = true) }
            if (alreadyExists) return@update state
            val filled = state.complaints.filter { it.text.isNotBlank() }
            state.copy(complaints = filled + ComplaintItem(text = label))
        }
    }

    fun toggleLabTest(testName: String) {
        val trimmed = testName.trim()
        if (trimmed.isEmpty()) return
        _formState.update { state ->
            val exists = state.labTests.any { it.equals(trimmed, ignoreCase = true) }
            val updated = if (exists) {
                state.labTests.filterNot { it.equals(trimmed, ignoreCase = true) }
            } else {
                state.labTests + trimmed
            }
            state.copy(labTests = updated)
        }
    }

    fun updateCustomLabTestInput(value: String) {
        _formState.update { it.copy(customLabTestInput = value) }
    }

    fun addCustomLabTest() {
        _formState.update { state ->
            val candidates = state.customLabTestInput
                .split(',', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (candidates.isEmpty()) return@update state
            val merged = state.labTests.toMutableList()
            candidates.forEach { candidate ->
                if (merged.none { it.equals(candidate, ignoreCase = true) }) {
                    merged.add(candidate)
                }
            }
            state.copy(labTests = merged, customLabTestInput = "")
        }
    }

    fun removeLabTest(testName: String) {
        _formState.update { state ->
            state.copy(labTests = state.labTests.filterNot { it.equals(testName, ignoreCase = true) })
        }
    }

    fun clearLabTests() {
        _formState.update { state ->
            state.copy(labTests = emptyList(), customLabTestInput = "")
        }
    }

    fun autoSuggestLabTests() {
        val current = _formState.value
        val combinedSymptoms = buildString {
            val complaintTexts = current.complaints.map { it.text.trim() }.filter { it.isNotEmpty() }
            if (complaintTexts.isNotEmpty()) append(complaintTexts.joinToString(", "))
            if (current.diagnosis.isNotBlank()) {
                if (isNotEmpty()) append(". ")
                append(current.diagnosis.trim())
            }
        }
        val ageNum = current.ageValue.trim().toIntOrNull()
        val isPediatric = current.ageUnit == AgeUnit.MONTHS || (ageNum != null && ageNum < 12)
        val suggested = RxAutoGenerator.suggestLabTests(
            problemsInput = combinedSymptoms,
            bloodPressure = current.bloodPressure,
            spo2 = current.spo2,
            isPediatric = isPediatric,
        )
        _formState.update { state ->
            val merged = state.labTests.toMutableList()
            suggested.forEach { test ->
                if (merged.none { it.equals(test, ignoreCase = true) }) {
                    merged.add(test)
                }
            }
            state.copy(labTests = merged)
        }
        _snackbarEvents.tryEmit("Auto-suggested ${suggested.size} lab test(s) based on problem")
    }

    fun updateConsultationFeeText(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(6)
        _formState.update { it.copy(consultationFeeText = digitsOnly) }
    }

    fun selectConsultationFeePreset(amount: Int) {
        _formState.update { it.copy(consultationFeeText = amount.coerceAtLeast(0).toString()) }
    }

    fun updatePaymentMode(mode: PaymentMode) {
        _formState.update { it.copy(paymentMode = mode) }
    }

    fun addMedicineRow() {
        val currentMeds = _formState.value.medicines.filter { it.name.trim().length >= 2 }
        if (currentMeds.isNotEmpty()) {
            viewModelScope.launch { repository.learnMedicines(currentMeds) }
        }
        _formState.update { state ->
            state.copy(medicines = state.medicines + MedicineItem())
        }
    }

    fun addSavedMedicineChip(saved: SavedMedicine) {
        _formState.update { state ->
            val newItem = MedicineItem(
                name = saved.fullName,
                doseFrequency = saved.defaultDoseFrequency,
                timingInstructions = saved.defaultTiming,
                duration = saved.defaultDuration,
                hindiInstruction = saved.defaultHindiInstruction,
            )
            val existingFilled = state.medicines.filter { it.name.isNotBlank() }
            state.copy(medicines = existingFilled + newItem)
        }
    }

    fun removeMedicineRow(id: String) {
        _formState.update { state ->
            val remaining = state.medicines.filterNot { it.id == id }
            state.copy(medicines = remaining.ifEmpty { listOf(MedicineItem()) })
        }
    }

    fun updateMedicine(id: String, transform: (MedicineItem) -> MedicineItem) {
        _formState.update { state ->
            state.copy(
                medicines = state.medicines.map { item ->
                    if (item.id == id) transform(item) else item
                }
            )
        }
    }

    fun applyQuickTemplate(template: com.example.data.model.RxQuickTemplate) {
        _formState.update { state ->
            val existingFilled = state.medicines.filter { it.name.isNotBlank() }
            val freshTemplateRows = template.medicines.map {
                it.copy(id = UUID.randomUUID().toString())
            }
            state.copy(
                diagnosis = state.diagnosis.ifBlank { template.diagnosis },
                medicines = existingFilled + freshTemplateRows,
            )
        }
        _snackbarEvents.tryEmit("Applied '${template.title}' fast Rx preset")
    }

    fun saveCurrentFormAsProtocolTemplate(protocolName: String) {
        val cleanName = protocolName.trim()
        if (cleanName.isEmpty()) {
            _snackbarEvents.tryEmit("Please enter a protocol name")
            return
        }
        val current = _formState.value
        val cleanedComplaints = current.complaints
            .map { it.copy(text = it.text.trim(), duration = it.duration.trim()) }
            .filter { it.text.isNotEmpty() }
        val cleanedMeds = current.medicines
            .map {
                it.copy(
                    name = it.name.trim(),
                    doseFrequency = it.doseFrequency.trim(),
                    timingInstructions = it.timingInstructions.trim(),
                    duration = it.duration.trim(),
                    hindiInstruction = it.hindiInstruction.trim(),
                )
            }
            .filter { it.name.isNotEmpty() }

        val existingCustom = protocolTemplates.value.firstOrNull {
            !it.isStarter && it.name.equals(cleanName, ignoreCase = true)
        }
        val template = CustomProtocolTemplate(
            id = existingCustom?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            complaints = cleanedComplaints,
            clinicalNotes = current.diagnosis.trim(),
            labTests = current.labTests.map { it.trim() }.filter { it.isNotEmpty() },
            medicines = cleanedMeds,
            isStarter = false,
            updatedAtMillis = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveProtocolTemplate(template)
            _snackbarEvents.tryEmit("Saved protocol template '$cleanName'")
        }
    }

    fun applyProtocolTemplate(
        template: CustomProtocolTemplate,
        appendMedicines: Boolean = false,
    ) {
        _formState.update { state ->
            val mergedComplaints = buildList {
                if (appendMedicines) {
                    addAll(state.complaints.filter { it.text.isNotBlank() })
                }
                template.complaints.forEach { item ->
                    if (none { it.text.equals(item.text, ignoreCase = true) }) {
                        add(item.copy(id = UUID.randomUUID().toString()))
                    }
                }
            }.ifEmpty { listOf(ComplaintItem()) }

            val updatedDiagnosis = when {
                template.clinicalNotes.isBlank() -> state.diagnosis
                appendMedicines && state.diagnosis.isNotBlank() &&
                    !state.diagnosis.contains(template.clinicalNotes, ignoreCase = true) ->
                    "${state.diagnosis.trim()}\n${template.clinicalNotes.trim()}"
                else -> template.clinicalNotes.trim()
            }

            val mergedLabTests = buildList {
                if (appendMedicines) {
                    addAll(state.labTests)
                }
                template.labTests.forEach { test ->
                    if (none { it.equals(test, ignoreCase = true) }) {
                        add(test)
                    }
                }
            }

            val freshTemplateMeds = template.medicines.map {
                it.copy(id = UUID.randomUUID().toString())
            }
            val mergedMeds = buildList {
                if (appendMedicines) {
                    addAll(state.medicines.filter { it.name.isNotBlank() })
                }
                freshTemplateMeds.forEach { med ->
                    if (!appendMedicines || none { it.name.equals(med.name, ignoreCase = true) }) {
                        add(med)
                    }
                }
            }.ifEmpty { listOf(MedicineItem()) }

            state.copy(
                complaints = mergedComplaints,
                diagnosis = updatedDiagnosis,
                labTests = mergedLabTests,
                medicines = mergedMeds,
            )
        }
        val modeVerb = if (appendMedicines) "Appended" else "Loaded"
        _snackbarEvents.tryEmit("$modeVerb protocol '${template.name}'")
    }

    fun deleteProtocolTemplate(template: CustomProtocolTemplate) {
        if (template.isStarter) return
        viewModelScope.launch {
            repository.deleteProtocolTemplate(template.id)
            _snackbarEvents.tryEmit("Removed protocol '${template.name}'")
        }
    }

    fun repeatLastVisitForReturningPatient(lastRecord: PrescriptionRecord) {
        viewModelScope.launch {
            val nextId = repository.generateNextRxId(Calendar.getInstance().get(Calendar.YEAR))
            val copiedMedicines = lastRecord.medicines.map { med ->
                med.copy(id = UUID.randomUUID().toString())
            }.ifEmpty { listOf(MedicineItem()) }
            val (parsedComplaints, parsedNotes) = RxCatalog.parseComplaintsAndNotes(lastRecord.diagnosis)
            val copiedComplaints = parsedComplaints.map { it.copy(id = UUID.randomUUID().toString()) }

            _formState.update { current ->
                current.copy(
                    editingLocalId = null,
                    editingCreatedAtMillis = 0L,
                    rxId = nextId,
                    dateIso = RxPrintHelper.todayIso(),
                    followUpDateIso = "",
                    patientName = current.patientName.ifBlank { lastRecord.patientName },
                    patientNameError = false,
                    ageValue = lastRecord.ageValue.ifBlank { current.ageValue },
                    ageUnit = if (lastRecord.ageValue.isNotBlank()) lastRecord.ageUnit else current.ageUnit,
                    gender = lastRecord.gender,
                    phone = current.phone.ifBlank { lastRecord.phone },
                    address = lastRecord.address.ifBlank { current.address },
                    complaints = copiedComplaints,
                    diagnosis = parsedNotes,
                    labTests = lastRecord.labTests,
                    medicines = copiedMedicines,
                    hindiSnapshot = null,
                )
            }
            _snackbarEvents.tryEmit(
                "Repeated last Rx (${RxPrintHelper.formatDisplayDate(lastRecord.dateIso)}) as $nextId"
            )
        }
    }

    fun convertProblemAndTimingToHindi() {
        val current = _formState.value
        val snapshot = current.hindiSnapshot ?: HindiConversionSnapshot(
            complaints = current.complaints,
            diagnosis = current.diagnosis,
            medicines = current.medicines,
        )
        var changedCount = 0
        val convertedComplaints = current.complaints.map { item ->
            val nextText = RxCatalog.translateProblemToHindi(item.text)
            val nextDuration = RxCatalog.translateDurationToHindi(item.duration)
            if (nextText != item.text || nextDuration != item.duration) changedCount++
            item.copy(text = nextText, duration = nextDuration)
        }
        val convertedDiagnosis = RxCatalog.translateProblemToHindi(current.diagnosis)
        if (convertedDiagnosis != current.diagnosis) changedCount++

        val devanagariRegex = Regex("[\\u0900-\\u097F]")
        val convertedMeds = current.medicines.map { med ->
            val nextTiming = RxCatalog.translateTimingToHindi(med.timingInstructions)
            val nextDuration = RxCatalog.translateMedicineDurationToHindi(med.duration)
            val autoHi = RxCatalog.translateDoseTimingToHindi(med.doseFrequency, med.timingInstructions)
            val existingHi = med.hindiInstruction.trim()
            val nextHi = if (devanagariRegex.containsMatchIn(existingHi)) {
                existingHi
            } else {
                autoHi.ifBlank { nextTiming.ifBlank { existingHi } }
            }
            if (nextTiming != med.timingInstructions || nextDuration != med.duration || nextHi != existingHi) {
                changedCount++
            }
            med.copy(
                timingInstructions = nextTiming,
                duration = nextDuration,
                hindiInstruction = nextHi,
            )
        }

        _formState.update { state ->
            state.copy(
                complaints = convertedComplaints,
                diagnosis = convertedDiagnosis,
                medicines = convertedMeds,
                hindiSnapshot = snapshot,
            )
        }
        _snackbarEvents.tryEmit(
            if (changedCount > 0) "मरीज की समस्या और दवाई का समय हिंदी में बदल दिया गया है"
            else "समस्या व दवाई का समय पहले से हिंदी में है"
        )
    }

    fun revertHindiConversion() {
        val snapshot = _formState.value.hindiSnapshot ?: return
        _formState.update { state ->
            state.copy(
                complaints = snapshot.complaints,
                diagnosis = snapshot.diagnosis,
                medicines = snapshot.medicines,
                hindiSnapshot = null,
            )
        }
        _snackbarEvents.tryEmit("Restored original English problems & medicine timing")
    }

    fun autoGeneratePrescription(conditionOverride: String? = null) {
        val current = _formState.value
        val combinedSymptoms = buildString {
            val complaintTexts = current.complaints.map { it.text.trim() }.filter { it.isNotEmpty() }
            if (complaintTexts.isNotEmpty()) append(complaintTexts.joinToString(", "))
            if (current.diagnosis.isNotBlank()) {
                if (isNotEmpty()) append(". ")
                append(current.diagnosis.trim())
            }
        }
        val result = if (conditionOverride != null) {
            com.example.data.model.RxAutoGenerator.generateForCondition(
                conditionLabel = conditionOverride,
                ageValue = current.ageValue,
                ageUnit = current.ageUnit,
                bloodPressure = current.bloodPressure,
                spo2 = current.spo2,
            )
        } else {
            com.example.data.model.RxAutoGenerator.generate(
                diagnosisInput = combinedSymptoms,
                ageValue = current.ageValue,
                ageUnit = current.ageUnit,
                bloodPressure = current.bloodPressure,
                spo2 = current.spo2,
            )
        }

        _formState.update { state ->
            val hasAnyComplaint = state.complaints.any { it.text.isNotBlank() }
            val updatedDiagnosis = when {
                conditionOverride != null && !hasAnyComplaint -> result.suggestedDiagnosis
                state.diagnosis.isBlank() && !hasAnyComplaint -> result.suggestedDiagnosis
                result.suggestedDiagnosis.contains("Low SpO2") && !state.diagnosis.contains("Low SpO2") ->
                    if (state.diagnosis.isBlank()) "Low SpO2 (${current.spo2}) recorded — advise immediate pulse oximetry monitoring & urgent evaluation."
                    else "${state.diagnosis.trim()}\nNote: Low SpO2 (${current.spo2}) recorded — advise urgent evaluation."
                else -> state.diagnosis
            }
            val mergedLabs = state.labTests.toMutableList()
            result.recommendedLabTests.forEach { test ->
                if (mergedLabs.none { it.equals(test, ignoreCase = true) }) {
                    mergedLabs.add(test)
                }
            }
            state.copy(
                diagnosis = updatedDiagnosis,
                labTests = mergedLabs,
                medicines = result.medicines.ifEmpty { listOf(MedicineItem()) },
            )
        }
        val modeLabel = if (result.isPediatric) "Pediatric" else "Adult"
        _snackbarEvents.tryEmit(
            "Auto-generated $modeLabel Rx + ${result.recommendedLabTests.size} lab test(s) (${result.matchedConditions.joinToString(", ")})"
        )
    }

    fun dismissReportScanState() {
        _reportScanState.value = ReportScanUiState.Idle
    }

    fun addAndAnalyzeAttachments(newItems: List<ReportAttachment>) {
        if (newItems.isEmpty()) return
        _formState.update { state ->
            val existingByUri = state.attachedReports.associateBy { it.uri.toString() }.toMutableMap()
            newItems.forEach { item ->
                existingByUri[item.uri.toString()] = item
            }
            state.copy(attachedReports = existingByUri.values.toList())
        }
        analyzeAllAttachedReports()
    }

    fun removeAttachedReport(uri: Uri) {
        _formState.update { state ->
            state.copy(attachedReports = state.attachedReports.filterNot { it.uri == uri })
        }
        if (_formState.value.attachedReports.isEmpty()) {
            _reportScanState.value = ReportScanUiState.Idle
        }
    }

    fun clearAttachedReports() {
        _formState.update { it.copy(attachedReports = emptyList()) }
        _reportScanState.value = ReportScanUiState.Idle
    }

    fun analyzeAllAttachedReports() {
        val attachments = _formState.value.attachedReports
        if (attachments.isEmpty()) return

        val reportCount = attachments.count { it.kind == AttachmentKind.LAB_REPORT }
        val photoCount = attachments.count { it.kind == AttachmentKind.DISEASE_PHOTO }
        val label = when {
            reportCount > 0 && photoCount > 0 -> "$reportCount report(s) & $photoCount disease photo(s)"
            photoCount > 0 -> "$photoCount disease photo${if (photoCount == 1) "" else "s"}"
            attachments.size == 1 -> attachments.first().displayName
            else -> "${attachments.size} reports"
        }

        viewModelScope.launch {
            _reportScanState.value = ReportScanUiState.Loading(
                fileCount = attachments.size,
                label = label,
            )
            try {
                val result = reportAnalyzer.analyzeAttachments(getApplication(), attachments)
                val current = _formState.value
                val effectiveAge = result.ageValue.ifBlank { current.ageValue }.trim().toIntOrNull()
                val effectiveUnit = if (result.ageValue.isNotBlank()) result.ageUnit else current.ageUnit
                val isPediatric = effectiveUnit == AgeUnit.MONTHS || (effectiveAge != null && effectiveAge < 12)
                val combinedProblemText = buildString {
                    val cTexts = result.complaints.map { it.text.trim() }.filter { it.isNotEmpty() }
                    if (cTexts.isNotEmpty()) append(cTexts.joinToString(", "))
                    if (result.clinicalSummary.isNotBlank()) {
                        if (isNotEmpty()) append(". ")
                        append(result.clinicalSummary.trim())
                    }
                }
                val suggestedLabs = result.recommendedLabTests.ifEmpty {
                    if (combinedProblemText.isNotBlank()) {
                        RxAutoGenerator.suggestLabTests(
                            problemsInput = combinedProblemText,
                            bloodPressure = result.bloodPressure.ifBlank { current.bloodPressure },
                            spo2 = result.spo2.ifBlank { current.spo2 },
                            isPediatric = isPediatric,
                        )
                    } else {
                        emptyList()
                    }
                }

                _formState.update { state ->
                    val mergedLabs = state.labTests.toMutableList()
                    suggestedLabs.forEach { test ->
                        if (mergedLabs.none { it.equals(test, ignoreCase = true) }) {
                            mergedLabs.add(test)
                        }
                    }
                    state.copy(
                        patientName = result.patientName.ifBlank { state.patientName },
                        patientNameError = false,
                        ageValue = result.ageValue.ifBlank { state.ageValue },
                        ageUnit = if (result.ageValue.isNotBlank()) result.ageUnit else state.ageUnit,
                        gender = if (result.patientName.isNotBlank() || result.ageValue.isNotBlank()) {
                            result.gender
                        } else {
                            state.gender
                        },
                        phone = result.phone.ifBlank { state.phone },
                        bloodPressure = result.bloodPressure.ifBlank { state.bloodPressure },
                        weight = result.weight.ifBlank { state.weight },
                        pulse = result.pulse.ifBlank { state.pulse },
                        spo2 = result.spo2.ifBlank { state.spo2 },
                        complaints = result.complaints.ifEmpty { state.complaints },
                        diagnosis = result.clinicalSummary.ifBlank { state.diagnosis },
                        labTests = mergedLabs,
                        medicines = result.medicines.ifEmpty { state.medicines },
                    )
                }

                val findingCount = result.problemFindings.size.coerceAtLeast(result.complaints.size)
                val summaryParts = buildList {
                    if (result.patientName.isNotBlank()) add(result.patientName)
                    if (findingCount > 0) {
                        add("$findingCount problem${if (findingCount == 1) "" else "s"}")
                    }
                    if (suggestedLabs.isNotEmpty()) {
                        add("${suggestedLabs.size} lab test${if (suggestedLabs.size == 1) "" else "s"}")
                    }
                    if (result.medicines.isNotEmpty()) {
                        add("${result.medicines.size} medicine${if (result.medicines.size == 1) "" else "s"}")
                    }
                }
                val summaryText = summaryParts.joinToString(" · ").ifBlank {
                    "Analyzed $label and updated Rx."
                }
                _reportScanState.value = ReportScanUiState.Success(
                    summary = summaryText,
                    result = result.copy(recommendedLabTests = suggestedLabs),
                )
                _snackbarEvents.tryEmit("Auto-filled: $summaryText")
            } catch (e: TimeoutCancellationException) {
                Log.e("MediRxViewModel", "Report/photo AI analysis timed out", e)
                _reportScanState.value = ReportScanUiState.Error(
                    message = "Analysis timed out. Try fewer files or clearer photos and retry.",
                    canRetry = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MediRxViewModel", "Report/photo AI analysis failed", e)
                _reportScanState.value = ReportScanUiState.Error(
                    message = e.localizedMessage ?: "Unable to analyze uploaded files.",
                    canRetry = true,
                )
            }
        }
    }

    fun applyReportFindingToRx(finding: ReportProblemFinding) {
        val label = finding.title.trim()
        if (label.isEmpty()) return
        val valNote = finding.measuredValue.trim().ifBlank { finding.severity.label }
        _formState.update { state ->
            val currentComplaints = state.complaints.filter { it.text.isNotBlank() }.toMutableList()
            if (currentComplaints.none { it.text.equals(label, ignoreCase = true) }) {
                currentComplaints.add(ComplaintItem(text = label, duration = valNote))
            }
            val noteLine = buildString {
                append(label)
                if (finding.measuredValue.isNotBlank()) append(" (${finding.measuredValue})")
                if (finding.clinicalMeaning.isNotBlank()) append(": ${finding.clinicalMeaning}")
            }
            val updatedDiagnosis = if (state.diagnosis.contains(label, ignoreCase = true)) {
                state.diagnosis
            } else if (state.diagnosis.isBlank()) {
                noteLine
            } else {
                "${state.diagnosis.trim()}\n$noteLine"
            }
            state.copy(
                complaints = currentComplaints.ifEmpty { listOf(ComplaintItem()) },
                diagnosis = updatedDiagnosis,
            )
        }
        _snackbarEvents.tryEmit("Added '$label' to Rx")
    }

    fun reapplyLastReportToRx() {
        val res = (_reportScanState.value as? ReportScanUiState.Success)?.result ?: return
        _formState.update { state ->
            val mergedLabs = state.labTests.toMutableList()
            res.recommendedLabTests.forEach { test ->
                if (mergedLabs.none { it.equals(test, ignoreCase = true) }) {
                    mergedLabs.add(test)
                }
            }
            state.copy(
                patientName = res.patientName.ifBlank { state.patientName },
                patientNameError = false,
                ageValue = res.ageValue.ifBlank { state.ageValue },
                ageUnit = if (res.ageValue.isNotBlank()) res.ageUnit else state.ageUnit,
                gender = if (res.patientName.isNotBlank() || res.ageValue.isNotBlank()) res.gender else state.gender,
                phone = res.phone.ifBlank { state.phone },
                bloodPressure = res.bloodPressure.ifBlank { state.bloodPressure },
                weight = res.weight.ifBlank { state.weight },
                pulse = res.pulse.ifBlank { state.pulse },
                spo2 = res.spo2.ifBlank { state.spo2 },
                complaints = res.complaints.ifEmpty { state.complaints },
                diagnosis = res.clinicalSummary.ifBlank { state.diagnosis },
                labTests = mergedLabs,
                medicines = res.medicines.ifEmpty { state.medicines },
            )
        }
        _snackbarEvents.tryEmit("Re-applied complete report analysis to Rx")
    }

    fun attachReportSummaryToRx() {
        val res = (_reportScanState.value as? ReportScanUiState.Success)?.result ?: return
        val bullets = buildList {
            if (res.clinicalPatterns.isNotEmpty()) {
                add(
                    "Patterns: " + res.clinicalPatterns.joinToString("; ") {
                        "${it.pattern} (${it.evidence})"
                    }
                )
            }
            val keyPoints = res.keyFindings.ifEmpty {
                res.problemFindings.map {
                    "${it.title}${if (it.measuredValue.isNotBlank()) " (${it.measuredValue})" else ""}"
                }
            }
            if (keyPoints.isNotEmpty()) {
                add("Lab Findings: " + keyPoints.take(4).joinToString("; "))
            }
            if (res.calculatedRatios.isNotEmpty()) {
                add(
                    "Ratios: " + res.calculatedRatios.joinToString(", ") {
                        "${it.name}: ${it.value}"
                    }
                )
            }
        }
        val summaryBlock = bullets.joinToString("\n").ifBlank { res.clinicalSummary.trim() }
        if (summaryBlock.isBlank()) return

        _formState.update { state ->
            val mergedLabs = state.labTests.toMutableList()
            res.recommendedLabTests.forEach { test ->
                if (mergedLabs.none { it.equals(test, ignoreCase = true) }) {
                    mergedLabs.add(test)
                }
            }
            val updatedDiagnosis = when {
                state.diagnosis.contains(summaryBlock.take(36), ignoreCase = true) -> state.diagnosis
                state.diagnosis.isBlank() -> summaryBlock
                else -> "${state.diagnosis.trim()}\n$summaryBlock"
            }
            state.copy(
                diagnosis = updatedDiagnosis,
                labTests = mergedLabs,
            )
        }
        _snackbarEvents.tryEmit("Attached lab analysis summary to Rx")
    }

    fun analyzeManualReportText(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isBlank()) {
            _snackbarEvents.tryEmit("Paste lab report text or enter parameter values first.")
            return
        }
        val current = _formState.value
        val result = ReportAnalyzer.analyzeManualReportText(
            rawText = cleaned,
            fallbackGender = current.gender,
        )
        val mergedLabs = current.labTests.toMutableList()
        result.recommendedLabTests.forEach { test ->
            if (mergedLabs.none { it.equals(test, ignoreCase = true) }) {
                mergedLabs.add(test)
            }
        }
        _formState.update { state ->
            state.copy(
                patientName = result.patientName.ifBlank { state.patientName },
                patientNameError = false,
                ageValue = result.ageValue.ifBlank { state.ageValue },
                ageUnit = if (result.ageValue.isNotBlank()) result.ageUnit else state.ageUnit,
                gender = if (result.patientName.isNotBlank() || result.ageValue.isNotBlank()) {
                    result.gender
                } else {
                    state.gender
                },
                complaints = result.complaints.ifEmpty { state.complaints },
                diagnosis = result.clinicalSummary.ifBlank { state.diagnosis },
                labTests = mergedLabs,
                medicines = result.medicines.ifEmpty { state.medicines },
            )
        }
        val abnormalCount = result.parameters.count { it.status != com.example.data.ai.ReportSeverity.NORMAL }
        val summaryParts = buildList {
            if (result.parameters.isNotEmpty()) add("${result.parameters.size} parameter(s)")
            if (abnormalCount > 0) add("$abnormalCount abnormal")
            if (result.calculatedRatios.isNotEmpty()) add("${result.calculatedRatios.size} ratio(s)")
        }
        val summaryText = summaryParts.joinToString(" · ").ifBlank { "Analyzed entered lab report" }
        _reportScanState.value = ReportScanUiState.Success(
            summary = summaryText,
            result = result,
        )
        _snackbarEvents.tryEmit("Lab Report Analyzed: $summaryText")
    }

    fun selectXRayFile(uri: Uri, displayName: String) {
        _xrayWorkspaceState.update {
            it.copy(
                selectedUri = uri,
                selectedFileName = displayName,
            )
        }
        _xrayScanState.value = XRayScanUiState.Idle
    }

    fun clearXRaySelection() {
        _xrayWorkspaceState.update {
            it.copy(
                selectedUri = null,
                selectedFileName = "",
            )
        }
        _xrayScanState.value = XRayScanUiState.Idle
    }

    fun selectXRayRegion(region: XRayRegion) {
        _xrayWorkspaceState.update { it.copy(selectedRegion = region) }
    }

    fun updateXRayClinicalNotes(notes: String) {
        _xrayWorkspaceState.update { it.copy(clinicalNotes = notes) }
    }

    fun analyzeSelectedXRay(rotationDegrees: Int = 0) {
        val ws = _xrayWorkspaceState.value
        val uri = ws.selectedUri
        if (uri == null) {
            _xrayScanState.value = XRayScanUiState.Error("Please upload an X-ray image or PDF first.")
            return
        }

        val form = _formState.value
        val patientSummary = buildList {
            if (form.patientName.isNotBlank()) add("Name: ${form.patientName.trim()}")
            if (form.ageValue.isNotBlank()) add("Age: ${form.ageValue.trim()} ${form.ageUnit.label}")
            add("Gender: ${form.gender.label}")
            val activeComplaints = form.complaints.mapNotNull { it.text.trim().takeIf(String::isNotEmpty) }
            if (activeComplaints.isNotEmpty()) add("Symptoms: ${activeComplaints.joinToString(", ")}")
        }.joinToString(" | ")

        viewModelScope.launch {
            _xrayScanState.value = XRayScanUiState.Loading
            try {
                val result = xrayAnalyzer.analyzeXRay(
                    context = getApplication(),
                    uri = uri,
                    region = ws.selectedRegion,
                    clinicalNotes = ws.clinicalNotes.trim(),
                    rotationDegrees = rotationDegrees,
                    patientSummary = patientSummary,
                )
                _xrayScanState.value = XRayScanUiState.Success(result)
                _snackbarEvents.tryEmit("X-Ray analyzed: ${result.studyType} (${result.urgency.label})")
            } catch (e: TimeoutCancellationException) {
                Log.e("MediRxViewModel", "X-ray AI analysis timed out", e)
                _xrayScanState.value = XRayScanUiState.Error(
                    "X-ray analysis timed out. Please check your internet connection and tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MediRxViewModel", "X-ray AI analysis failed", e)
                _xrayScanState.value = XRayScanUiState.Error(
                    e.localizedMessage ?: "Unable to analyze this X-ray image."
                )
            }
        }
    }

    fun applyXRayResultToRx(result: XRayAnalysisResult) {
        _formState.update { state ->
            val existingComplaints = state.complaints.filter { it.text.isNotBlank() }.toMutableList()
            val toAddComplaints = result.suggestedComplaints.ifEmpty {
                listOf(ComplaintItem(text = "${result.studyType}: ${result.impression.take(90)}", duration = "On X-Ray"))
            }
            toAddComplaints.forEach { item ->
                if (existingComplaints.none { it.text.equals(item.text, ignoreCase = true) }) {
                    existingComplaints.add(item)
                }
            }

            val xrayNote = buildString {
                append("${result.studyType} [${result.urgency.label}]: ${result.impression}")
                val abnormal = result.findings.filter { it.status != com.example.data.ai.FindingStatus.NORMAL }
                if (abnormal.isNotEmpty()) {
                    append(" | Findings: ")
                    append(abnormal.joinToString("; ") { "${it.region}: ${it.observation}" })
                }
            }
            val updatedDiagnosis = when {
                state.diagnosis.isBlank() -> xrayNote
                state.diagnosis.contains(result.impression, ignoreCase = true) -> state.diagnosis
                else -> "${state.diagnosis.trim()}\n$xrayNote"
            }

            val mergedLabs = state.labTests.toMutableList()
            result.recommendedNextSteps.forEach { step ->
                val clean = step.trim()
                if (clean.isNotEmpty() && mergedLabs.none { it.equals(clean, ignoreCase = true) }) {
                    mergedLabs.add(clean)
                }
            }

            val existingMeds = state.medicines.filter { it.name.isNotBlank() }.toMutableList()
            result.suggestedMedicines.forEach { med ->
                if (existingMeds.none { it.name.equals(med.name, ignoreCase = true) }) {
                    existingMeds.add(med)
                }
            }

            state.copy(
                complaints = existingComplaints.ifEmpty { listOf(ComplaintItem()) },
                diagnosis = updatedDiagnosis,
                labTests = mergedLabs,
                medicines = existingMeds.ifEmpty { listOf(MedicineItem()) },
            )
        }
        _activeTab.value = MediRxTab.RX_BUILDER
        _snackbarEvents.tryEmit("X-Ray findings & advice added to Rx Builder")
    }

    fun regenerateRxId() {
        viewModelScope.launch {
            val nextId = repository.generateNextRxId(Calendar.getInstance().get(Calendar.YEAR))
            _formState.update { it.copy(rxId = nextId) }
            _snackbarEvents.tryEmit("Auto-generated Rx ID: $nextId")
        }
    }

    fun savePrescription(openPrintPreviewAfterSave: Boolean) {
        val current = _formState.value
        val trimmedName = current.patientName.trim()
        if (trimmedName.isEmpty()) {
            _formState.update { it.copy(patientNameError = true) }
            _snackbarEvents.tryEmit("Please enter the patient's name")
            return
        }

        val cleanedMedicines = current.medicines
            .map {
                it.copy(
                    name = it.name.trim(),
                    doseFrequency = it.doseFrequency.trim(),
                    timingInstructions = it.timingInstructions.trim(),
                    duration = it.duration.trim(),
                    hindiInstruction = it.hindiInstruction.trim(),
                )
            }
            .filter { it.name.isNotEmpty() }

        val mergedLabTests = buildList<String> {
            current.labTests.forEach { test ->
                val clean = test.trim()
                if (clean.isNotEmpty() && none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
            current.customLabTestInput
                .split(',', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { extra ->
                    if (none { it.equals(extra, ignoreCase = true) }) {
                        add(extra)
                    }
                }
        }
        val parsedFee = current.consultationFeeText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0

        val wasEditing = current.isEditing
        val recordToSave = PrescriptionRecord(
            localId = current.editingLocalId ?: 0L,
            rxId = current.rxId.trim().ifEmpty { "RX-${Calendar.getInstance().get(Calendar.YEAR)}-001" },
            dateIso = current.dateIso.trim().ifEmpty { RxPrintHelper.todayIso() },
            followUpDateIso = current.followUpDateIso.trim(),
            patientName = trimmedName,
            ageValue = current.ageValue.trim(),
            ageUnit = current.ageUnit,
            gender = current.gender,
            phone = current.phone.trim(),
            address = current.address.trim(),
            bloodPressure = com.example.util.VitalUnitFormatter.formatBp(current.bloodPressure),
            weight = com.example.util.VitalUnitFormatter.formatWeight(current.weight),
            pulse = com.example.util.VitalUnitFormatter.formatPulse(current.pulse),
            spo2 = com.example.util.VitalUnitFormatter.formatSpo2(current.spo2),
            diagnosis = RxCatalog.formatComplaintsAndNotes(current.complaints, current.diagnosis),
            labTests = mergedLabTests,
            medicines = cleanedMedicines,
            consultationFee = parsedFee,
            paymentMode = current.paymentMode,
            createdAtMillis = current.editingCreatedAtMillis,
            updatedAtMillis = System.currentTimeMillis(),
        )

        viewModelScope.launch {
            val saved = repository.savePrescription(recordToSave)
            val nextId = repository.generateNextRxId(Calendar.getInstance().get(Calendar.YEAR))
            _formState.value = RxFormState(
                rxId = nextId,
                dateIso = RxPrintHelper.todayIso(),
                complaints = listOf(ComplaintItem()),
                medicines = listOf(MedicineItem()),
            )
            _reportScanState.value = ReportScanUiState.Idle
            _snackbarEvents.tryEmit(
                if (wasEditing) "Updated prescription ${saved.rxId}"
                else "Saved prescription ${saved.rxId}"
            )
            if (openPrintPreviewAfterSave) {
                _previewRecord.value = saved
            }
        }
    }

    fun resetForm() {
        viewModelScope.launch {
            val nextId = repository.generateNextRxId(Calendar.getInstance().get(Calendar.YEAR))
            _formState.value = RxFormState(
                rxId = nextId,
                dateIso = RxPrintHelper.todayIso(),
                complaints = listOf(ComplaintItem()),
                medicines = listOf(MedicineItem()),
            )
            _reportScanState.value = ReportScanUiState.Idle
            _snackbarEvents.tryEmit("Form cleared — ready for new prescription")
        }
    }

    fun editRecord(record: PrescriptionRecord) {
        val (parsedComplaints, parsedNotes) = RxCatalog.parseComplaintsAndNotes(record.diagnosis)
        _formState.value = RxFormState(
            editingLocalId = record.localId,
            editingCreatedAtMillis = record.createdAtMillis,
            rxId = record.rxId,
            dateIso = record.dateIso,
            followUpDateIso = record.followUpDateIso,
            patientName = record.patientName,
            patientNameError = false,
            ageValue = record.ageValue,
            ageUnit = record.ageUnit,
            gender = record.gender,
            phone = record.phone,
            address = record.address,
            bloodPressure = record.bloodPressure,
            weight = record.weight,
            pulse = record.pulse,
            spo2 = record.spo2,
            complaints = parsedComplaints,
            diagnosis = parsedNotes,
            labTests = record.labTests,
            customLabTestInput = "",
            medicines = record.medicines.ifEmpty { listOf(MedicineItem()) },
            consultationFeeText = if (record.consultationFee > 0) record.consultationFee.toString() else "",
            paymentMode = record.paymentMode,
        )
        _activeTab.value = MediRxTab.RX_BUILDER
        _snackbarEvents.tryEmit("Editing ${record.rxId} (${record.patientName})")
    }

    fun duplicateForFollowUp(record: PrescriptionRecord) {
        viewModelScope.launch {
            val nextId = repository.generateNextRxId(Calendar.getInstance().get(Calendar.YEAR))
            val copiedMedicines = record.medicines.map { med ->
                med.copy(id = UUID.randomUUID().toString())
            }.ifEmpty { listOf(MedicineItem()) }
            val (parsedComplaints, parsedNotes) = RxCatalog.parseComplaintsAndNotes(record.diagnosis)
            val copiedComplaints = parsedComplaints.map { it.copy(id = UUID.randomUUID().toString()) }

            _formState.value = RxFormState(
                editingLocalId = null,
                editingCreatedAtMillis = 0L,
                rxId = nextId,
                dateIso = RxPrintHelper.todayIso(),
                patientName = record.patientName,
                patientNameError = false,
                ageValue = record.ageValue,
                ageUnit = record.ageUnit,
                gender = record.gender,
                phone = record.phone,
                address = record.address,
                bloodPressure = record.bloodPressure,
                weight = record.weight,
                pulse = record.pulse,
                spo2 = record.spo2,
                complaints = copiedComplaints,
                diagnosis = parsedNotes,
                labTests = record.labTests,
                medicines = copiedMedicines,
            )
            _activeTab.value = MediRxTab.RX_BUILDER
            _snackbarEvents.tryEmit("Repeat Rx $nextId pre-filled for ${record.patientName}")
        }
    }

    private val _isJoinCodeDialogOpen = MutableStateFlow(false)
    val isJoinCodeDialogOpen: StateFlow<Boolean> = _isJoinCodeDialogOpen.asStateFlow()

    fun openJoinCodeDialog() {
        _isJoinCodeDialogOpen.value = true
    }

    fun closeJoinCodeDialog() {
        _isJoinCodeDialogOpen.value = false
    }

    fun publishJoinCode(joinCode: String) {
        viewModelScope.launch {
            val result = com.example.data.cloud.CloudClinicSync.publishClinicData(getApplication(), joinCode, repository)
            if (result.isSuccess) {
                _snackbarEvents.tryEmit("Successfully published clinic backup to code '$joinCode'!")
                _isJoinCodeDialogOpen.value = false
            } else {
                _snackbarEvents.tryEmit("Failed to publish: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun joinAndSyncClinic(joinCode: String) {
        viewModelScope.launch {
            val result = com.example.data.cloud.CloudClinicSync.pullAndMergeClinicData(getApplication(), joinCode, repository)
            if (result.isSuccess) {
                val count = result.getOrDefault(0)
                _snackbarEvents.tryEmit("Successfully synced $count prescription(s) from code '$joinCode'!")
                _isJoinCodeDialogOpen.value = false
            } else {
                _snackbarEvents.tryEmit("Sync failed: ${result.exceptionOrNull()?.localizedMessage ?: "Invalid join code"}")
            }
        }
    }

    suspend fun exportWorkspaceSnapshotJson(): String = repository.exportJsonBackup()

    suspend fun importWorkspaceSnapshotJson(json: String): Result<Int> = repository.importJsonBackup(json)

    private val _isSuperAdminOpen = MutableStateFlow(false)
    val isSuperAdminOpen: StateFlow<Boolean> = _isSuperAdminOpen.asStateFlow()

    fun openSuperAdmin() {
        _isSuperAdminOpen.value = true
    }

    fun closeSuperAdmin() {
        _isSuperAdminOpen.value = false
    }

    fun saveAdminMedicine(
        oldKey: String?,
        fullName: String,
        doseFrequency: String,
        timing: String,
        duration: String,
        hindiInstruction: String,
    ) {
        viewModelScope.launch {
            repository.upsertSavedMedicineAdmin(
                oldKey = oldKey,
                fullName = fullName,
                doseFrequency = doseFrequency,
                timing = timing,
                duration = duration,
                hindiInstruction = hindiInstruction,
            )
            _snackbarEvents.tryEmit("Medicine saved: $fullName")
        }
    }

    fun deleteAdminMedicine(normalizedKey: String) {
        viewModelScope.launch {
            repository.deleteSavedMedicine(normalizedKey)
            _snackbarEvents.tryEmit("Medicine removed from master list")
        }
    }

    fun saveAdminProtocolTemplate(template: CustomProtocolTemplate) {
        viewModelScope.launch {
            repository.saveProtocolTemplate(template)
            _snackbarEvents.tryEmit("Template saved: ${template.name}")
        }
    }

    fun deleteAdminProtocolTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteProtocolTemplate(id)
            _snackbarEvents.tryEmit("Protocol template deleted")
        }
    }

    fun restoreDefaultProtocolTemplates() {
        viewModelScope.launch {
            repository.restoreStarterProtocols()
            _snackbarEvents.tryEmit("Default protocol templates restored")
        }
    }

    fun clearAllPrescriptions() {
        viewModelScope.launch {
            repository.deleteAllPrescriptions()
            resetForm()
            _previewRecord.value = null
            _snackbarEvents.tryEmit("All patient records cleared")
        }
    }

    fun showAdminSnackbar(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun applyCloudSuperAdminConfig(
        context: android.content.Context,
        config: com.example.data.cloud.CustomerSuperAdminConfig,
    ) {
        viewModelScope.launch {
            val parsedMeds = com.example.util.AdminMasterStore.applyCloudUpdate(
                context = context,
                remoteAppName = config.appName,
                mastersJson = config.mastersJson,
            )
            val current = clinicProfile.value
            val updatedProfile = current.copy(
                clinicName = config.clinicName.trim().ifBlank { current.clinicName },
                doctorName = config.doctorName.trim().ifBlank { current.doctorName },
                qualification = config.qualification.trim(),
                registrationNo = config.registrationNo.trim(),
                contactNumber = config.contactNumber.trim(),
                address = config.address.trim(),
            )
            if (updatedProfile != current) {
                repository.saveClinicProfile(updatedProfile)
            }
            if (parsedMeds != null) {
                repository.replaceSavedMedicinesFromCloud(parsedMeds)
            }
        }
    }

    fun applyCodeBrandingOverride(
        context: android.content.Context,
        ctrl: com.example.data.cloud.SubscriptionCodeControlConfig,
    ) {
        viewModelScope.launch {
            if (ctrl.appName.isNotBlank()) {
                com.example.util.AdminMasterStore.applyCloudUpdate(
                    context = context,
                    remoteAppName = ctrl.appName,
                    mastersJson = "",
                )
            }
            val current = clinicProfile.value
            val updated = current.copy(
                clinicName = ctrl.clinicName.ifBlank { current.clinicName },
                doctorName = ctrl.doctorName.ifBlank { current.doctorName },
                qualification = ctrl.qualification.ifBlank { current.qualification },
                registrationNo = ctrl.registrationNo.ifBlank { current.registrationNo },
                contactNumber = ctrl.contactNumber.ifBlank { current.contactNumber },
                address = ctrl.address.ifBlank { current.address },
            )
            if (updated != current) {
                repository.saveClinicProfile(updated)
            }
        }
    }

    fun deleteRecord(localId: Long) {
        viewModelScope.launch {
            repository.deletePrescription(localId)
            if (_formState.value.editingLocalId == localId) {
                resetForm()
            }
            if (_previewRecord.value?.localId == localId) {
                _previewRecord.value = null
            }
            _snackbarEvents.tryEmit("Prescription deleted")
        }
    }
}

