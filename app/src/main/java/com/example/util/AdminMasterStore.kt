package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.model.RxCatalog
import com.example.ui.components.ClinicalDietPreset
import com.example.ui.components.expandedDietPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class AppBranding(
    val appName: String = DEFAULT_APP_NAME,
    val logoBase64: String = "",
) {
    companion object {
        const val DEFAULT_APP_NAME = "MediRx Pro"
    }
}

/**
 * Persistent master store backing the Super Admin Panel so App Branding (Name & Logo),
 * Diet Plans, Lab Tests, Quick Complaints, and Consultation Fee Presets can be Added,
 * Edited, Deleted, or Restored and reflected immediately across the entire app.
 */
object AdminMasterStore {
    private const val PREFS_NAME = "medirx_admin_masters_v1"
    private const val KEY_APP_BRANDING = "app_branding_json"
    private const val KEY_DIET_PRESETS = "diet_presets_json"
    private const val KEY_LAB_TESTS = "lab_tests_json"
    private const val KEY_QUICK_COMPLAINTS = "quick_complaints_json"
    private const val KEY_FEE_PRESETS = "fee_presets_json"

    @Volatile
    private var initialized = false

    private val _appBranding = MutableStateFlow(AppBranding())
    val appBranding: StateFlow<AppBranding> = _appBranding.asStateFlow()

    private val _dietPresets = MutableStateFlow(expandedDietPresets)
    val dietPresets: StateFlow<List<ClinicalDietPreset>> = _dietPresets.asStateFlow()

    private val _labTests = MutableStateFlow(RxCatalog.commonLabTests)
    val labTests: StateFlow<List<String>> = _labTests.asStateFlow()

    private val _quickComplaints = MutableStateFlow(RxCatalog.quickComplaints)
    val quickComplaints: StateFlow<List<String>> = _quickComplaints.asStateFlow()

    private val _feePresets = MutableStateFlow(RxCatalog.consultationFeePresets)
    val feePresets: StateFlow<List<Int>> = _feePresets.asStateFlow()

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_APP_BRANDING, null)?.let { raw ->
                decodeBranding(raw)?.let { _appBranding.value = it }
            }
            prefs.getString(KEY_DIET_PRESETS, null)?.let { raw ->
                decodeDietPresets(raw)?.let { _dietPresets.value = it }
            }
            prefs.getString(KEY_LAB_TESTS, null)?.let { raw ->
                decodeStringList(raw)?.let { _labTests.value = it }
            }
            prefs.getString(KEY_QUICK_COMPLAINTS, null)?.let { raw ->
                decodeStringList(raw)?.let { _quickComplaints.value = it }
            }
            prefs.getString(KEY_FEE_PRESETS, null)?.let { raw ->
                decodeIntList(raw)?.let { _feePresets.value = it }
            }
            initialized = true
        }
    }

    // ---- APP BRANDING (NAME & LOGO) ----
    fun saveAppBranding(context: Context, appNameRaw: String, logoBase64: String) {
        ensureInitialized(context)
        val cleanName = appNameRaw.trim().take(30).ifBlank { AppBranding.DEFAULT_APP_NAME }
        val cleanLogo = logoBase64.trim()
        val updated = AppBranding(appName = cleanName, logoBase64 = cleanLogo)
        _appBranding.value = updated
        val obj = JSONObject()
        obj.put("appName", updated.appName)
        obj.put("logoBase64", updated.logoBase64)
        saveString(context, KEY_APP_BRANDING, obj.toString())
    }

    fun resetAppBranding(context: Context) {
        ensureInitialized(context)
        _appBranding.value = AppBranding()
        removeKey(context, KEY_APP_BRANDING)
    }

    fun decodeLogoBitmap(logoBase64: String): Bitmap? {
        if (logoBase64.isBlank()) return null
        return try {
            val cleaned = logoBase64.substringAfter("base64,", logoBase64)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeImageUriToLogoBase64(context: Context, uri: Uri, maxDimPx: Int = 256): String? {
        return try {
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val width = rawBitmap.width
            val height = rawBitmap.height
            val scale = minOf(1f, maxDimPx.toFloat() / maxOf(width, height).coerceAtLeast(1))
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            } else {
                rawBitmap
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 92, out)
            scaled.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeBranding(raw: String): AppBranding? {
        return try {
            val obj = JSONObject(raw)
            val name = obj.optString("appName", AppBranding.DEFAULT_APP_NAME)
                .trim()
                .take(30)
                .ifBlank { AppBranding.DEFAULT_APP_NAME }
            val logo = obj.optString("logoBase64", "").trim()
            AppBranding(appName = name, logoBase64 = logo)
        } catch (_: Exception) {
            null
        }
    }

    // ---- DIET PRESETS CRUD ----
    fun upsertDietPreset(context: Context, index: Int?, preset: ClinicalDietPreset) {
        ensureInitialized(context)
        val current = _dietPresets.value.toMutableList()
        if (index != null && index in current.indices) {
            current[index] = preset
        } else {
            current.add(0, preset)
        }
        _dietPresets.value = current
        saveString(context, KEY_DIET_PRESETS, encodeDietPresets(current))
    }

    fun deleteDietPreset(context: Context, index: Int) {
        ensureInitialized(context)
        val current = _dietPresets.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _dietPresets.value = current
            saveString(context, KEY_DIET_PRESETS, encodeDietPresets(current))
        }
    }

    fun resetDietPresets(context: Context) {
        ensureInitialized(context)
        _dietPresets.value = expandedDietPresets
        removeKey(context, KEY_DIET_PRESETS)
    }

    // ---- LAB TESTS CRUD ----
    fun addOrUpdateLabTest(context: Context, oldName: String?, newNameRaw: String): Boolean {
        ensureInitialized(context)
        val newName = newNameRaw.trim()
        if (newName.isBlank()) return false
        val current = _labTests.value.toMutableList()
        if (oldName != null) {
            val idx = current.indexOfFirst { it.equals(oldName, ignoreCase = true) }
            if (idx >= 0) {
                current[idx] = newName
            } else if (current.none { it.equals(newName, ignoreCase = true) }) {
                current.add(0, newName)
            }
        } else {
            if (current.any { it.equals(newName, ignoreCase = true) }) return false
            current.add(0, newName)
        }
        _labTests.value = current
        saveString(context, KEY_LAB_TESTS, encodeStringList(current))
        return true
    }

    fun deleteLabTest(context: Context, name: String) {
        ensureInitialized(context)
        val next = _labTests.value.filterNot { it.equals(name, ignoreCase = true) }
        _labTests.value = next
        saveString(context, KEY_LAB_TESTS, encodeStringList(next))
    }

    fun resetLabTests(context: Context) {
        ensureInitialized(context)
        _labTests.value = RxCatalog.commonLabTests
        removeKey(context, KEY_LAB_TESTS)
    }

    // ---- QUICK COMPLAINTS CRUD ----
    fun addOrUpdateComplaint(context: Context, oldLabel: String?, newLabelRaw: String): Boolean {
        ensureInitialized(context)
        val newLabel = newLabelRaw.trim()
        if (newLabel.isBlank()) return false
        val current = _quickComplaints.value.toMutableList()
        if (oldLabel != null) {
            val idx = current.indexOfFirst { it.equals(oldLabel, ignoreCase = true) }
            if (idx >= 0) {
                current[idx] = newLabel
            } else if (current.none { it.equals(newLabel, ignoreCase = true) }) {
                current.add(0, newLabel)
            }
        } else {
            if (current.any { it.equals(newLabel, ignoreCase = true) }) return false
            current.add(0, newLabel)
        }
        _quickComplaints.value = current
        saveString(context, KEY_QUICK_COMPLAINTS, encodeStringList(current))
        return true
    }

    fun deleteComplaint(context: Context, label: String) {
        ensureInitialized(context)
        val next = _quickComplaints.value.filterNot { it.equals(label, ignoreCase = true) }
        _quickComplaints.value = next
        saveString(context, KEY_QUICK_COMPLAINTS, encodeStringList(next))
    }

    fun resetComplaints(context: Context) {
        ensureInitialized(context)
        _quickComplaints.value = RxCatalog.quickComplaints
        removeKey(context, KEY_QUICK_COMPLAINTS)
    }

    // ---- CONSULTATION FEE PRESETS CRUD ----
    fun addOrUpdateFeePreset(context: Context, oldAmount: Int?, newAmount: Int): Boolean {
        ensureInitialized(context)
        if (newAmount < 0 || newAmount > 100_000) return false
        val current = _feePresets.value.toMutableList()
        if (oldAmount != null) {
            current.removeAll { it == oldAmount }
        }
        if (newAmount !in current) {
            current.add(newAmount)
        }
        val sorted = current.sorted()
        _feePresets.value = sorted
        saveString(context, KEY_FEE_PRESETS, encodeIntList(sorted))
        return true
    }

    fun deleteFeePreset(context: Context, amount: Int) {
        ensureInitialized(context)
        val next = _feePresets.value.filterNot { it == amount }
        _feePresets.value = next
        saveString(context, KEY_FEE_PRESETS, encodeIntList(next))
    }

    fun resetFeePresets(context: Context) {
        ensureInitialized(context)
        _feePresets.value = RxCatalog.consultationFeePresets
        removeKey(context, KEY_FEE_PRESETS)
    }

    fun resetAllMasters(context: Context) {
        resetDietPresets(context)
        resetLabTests(context)
        resetComplaints(context)
        resetFeePresets(context)
    }

    fun exportMastersJson(
        savedMedicines: List<com.example.data.model.SavedMedicine>,
        protocolTemplates: List<com.example.data.model.CustomProtocolTemplate>,
    ): String {
        val root = JSONObject()
        root.put("labTests", JSONArray(_labTests.value))
        root.put("quickComplaints", JSONArray(_quickComplaints.value))
        root.put("feePresets", JSONArray(_feePresets.value))
        root.put("dietPresets", JSONArray(encodeDietPresets(_dietPresets.value)))

        val medsArr = JSONArray()
        savedMedicines.take(200).forEach { m ->
            val obj = JSONObject()
            obj.put("fullName", m.fullName)
            obj.put("dose", m.defaultDoseFrequency)
            obj.put("timing", m.defaultTiming)
            obj.put("dur", m.defaultDuration)
            obj.put("hindi", m.defaultHindiInstruction)
            medsArr.put(obj)
        }
        root.put("savedMedicines", medsArr)

        val tplArr = JSONArray()
        protocolTemplates.take(60).forEach { t ->
            val obj = JSONObject()
            obj.put("id", t.id)
            obj.put("name", t.name)
            obj.put("clinicalNotes", t.clinicalNotes)
            obj.put("labTests", JSONArray(t.labTests))
            obj.put("isStarter", t.isStarter)
            tplArr.put(obj)
        }
        root.put("templates", tplArr)
        return root.toString()
    }

    fun applyCloudUpdate(
        context: Context,
        remoteAppName: String,
        mastersJson: String,
    ): List<com.example.data.model.SavedMedicine>? {
        ensureInitialized(context)
        val cleanAppName = remoteAppName.trim().take(30)
        if (cleanAppName.isNotBlank() && cleanAppName != _appBranding.value.appName) {
            saveAppBranding(context, cleanAppName, _appBranding.value.logoBase64)
        }
        if (mastersJson.isBlank()) return null
        return try {
            val root = JSONObject(mastersJson)
            root.optJSONArray("labTests")?.let { arr ->
                val list = (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
                _labTests.value = list
                saveString(context, KEY_LAB_TESTS, encodeStringList(list))
            }
            root.optJSONArray("quickComplaints")?.let { arr ->
                val list = (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
                _quickComplaints.value = list
                saveString(context, KEY_QUICK_COMPLAINTS, encodeStringList(list))
            }
            root.optJSONArray("feePresets")?.let { arr ->
                val list = (0 until arr.length()).mapNotNull { i ->
                    arr.optInt(i, -1).takeIf { it >= 0 }
                }.distinct().sorted()
                _feePresets.value = list
                saveString(context, KEY_FEE_PRESETS, encodeIntList(list))
            }
            root.optJSONArray("dietPresets")?.let { arr ->
                decodeDietPresets(arr.toString())?.let { decoded ->
                    _dietPresets.value = decoded
                    saveString(context, KEY_DIET_PRESETS, encodeDietPresets(decoded))
                }
            }
            val medsArr = root.optJSONArray("savedMedicines")
            if (medsArr != null) {
                buildList {
                    for (i in 0 until medsArr.length()) {
                        val obj = medsArr.optJSONObject(i) ?: continue
                        val full = obj.optString("fullName", "").trim()
                        if (full.length < 2) continue
                        add(
                            com.example.data.model.SavedMedicine(
                                normalizedKey = full.lowercase(java.util.Locale.US),
                                fullName = full,
                                shortName = com.example.data.model.RxCatalog.buildShortName(full),
                                defaultDoseFrequency = obj.optString("dose", obj.optString("defaultDoseFrequency", "1-0-1 (BD)"))
                                    .trim().ifBlank { "1-0-1 (BD)" },
                                defaultTiming = obj.optString("timing", obj.optString("defaultTiming", "After Food"))
                                    .trim().ifBlank { "After Food" },
                                defaultDuration = obj.optString("dur", obj.optString("defaultDuration", "5 Days"))
                                    .trim().ifBlank { "5 Days" },
                                defaultHindiInstruction = obj.optString("hindi", obj.optString("defaultHindiInstruction", "")).trim(),
                            )
                        )
                    }
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    // ---- SERIALIZATION HELPERS ----
    private fun saveString(context: Context, key: String, value: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, value)
            .apply()
    }

    private fun removeKey(context: Context, key: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(key)
            .apply()
    }

    private fun encodeDietPresets(list: List<ClinicalDietPreset>): String {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("condition", item.condition)
            obj.put("conditionHindi", item.conditionHindi)
            val kwArr = JSONArray()
            item.keywords.forEach { kwArr.put(it) }
            obj.put("keywords", kwArr)
            obj.put("foodsToEat", item.foodsToEat)
            obj.put("foodsToAvoid", item.foodsToAvoid)
            obj.put("lifestyleAdvice", item.lifestyleAdvice)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeDietPresets(raw: String): List<ClinicalDietPreset>? {
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<ClinicalDietPreset>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val kwArr = obj.optJSONArray("keywords")
                val keywords = mutableListOf<String>()
                if (kwArr != null) {
                    for (k in 0 until kwArr.length()) {
                        val kw = kwArr.optString(k, "").trim()
                        if (kw.isNotEmpty()) keywords.add(kw)
                    }
                }
                val cond = obj.optString("condition", "").trim()
                val condHi = obj.optString("conditionHindi", cond).trim()
                if (cond.isNotEmpty()) {
                    out.add(
                        ClinicalDietPreset(
                            condition = cond,
                            conditionHindi = condHi.ifEmpty { cond },
                            keywords = keywords,
                            foodsToEat = obj.optString("foodsToEat", ""),
                            foodsToAvoid = obj.optString("foodsToAvoid", ""),
                            lifestyleAdvice = obj.optString("lifestyleAdvice", ""),
                        )
                    )
                }
            }
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String): List<String>? {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optString(i, "").trim().takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeIntList(list: List<Int>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeIntList(raw: String): List<Int>? {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i -> arr.optInt(i, 0) }
        } catch (_: Exception) {
            null
        }
    }
}
