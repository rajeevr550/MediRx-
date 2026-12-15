package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val PREFS_VISIT_PHOTOS = "medirx_visit_photos_v1"

private data class VisitPhotoEntry(
    val id: String,
    val fileName: String,
    val tag: String,
    val note: String,
    val capturedAtMs: Long,
)

private val VISIT_PHOTO_TAGS = listOf("Baseline", "Follow-up", "Healing", "Post-Op", "Dental / Skin")

@Composable
fun VisitPhotoTimelineDialog(
    patientName: String,
    patientPhone: String,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val patientKey = remember(patientName, patientPhone) {
        buildPatientPhotoKey(patientName, patientPhone)
    }
    var entries by remember(patientKey) {
        mutableStateOf(loadVisitPhotos(context, patientKey))
    }
    var selectedTag by remember { mutableStateOf(VISIT_PHOTO_TAGS.first()) }
    var noteDraft by remember { mutableStateOf("") }
    var zoomedEntry by remember { mutableStateOf<VisitPhotoEntry?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val saved = savePickedVisitPhoto(
            context = context,
            patientKey = patientKey,
            uri = uri,
            tag = selectedTag,
            note = noteDraft.trim(),
        )
        if (saved != null) {
            val updated = listOf(saved) + entries
            persistVisitPhotos(context, patientKey, updated)
            entries = updated
            noteDraft = ""
            onNotify("Visit photo saved to patient timeline")
        } else {
            onNotify("Unable to import selected photo")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .padding(16.dp)
                .heightIn(max = 720.dp)
                .testTag("visit_photo_timeline_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = "Visit Photo Timeline",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Visit Photo Timeline",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = buildString {
                                append(patientName.ifBlank { "Current Patient" })
                                if (patientPhone.isNotBlank()) {
                                    append(" · ")
                                    append(patientPhone)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_visit_photos_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Visit Photos",
                        )
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VISIT_PHOTO_TAGS.forEach { tag ->
                            FilterChip(
                                selected = selectedTag == tag,
                                onClick = { selectedTag = tag },
                                label = { Text(tag, style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            label = { Text("Visit note (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("visit_photo_note_input"),
                        )
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            modifier = Modifier.testTag("add_visit_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddAPhoto,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Photo")
                        }
                    }
                }

                HorizontalDivider()

                if (entries.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "No visit photos recorded yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Tap Add Photo to track healing, dental, skin, or post-op progress securely on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(entries, key = { it.id }) { item ->
                            val file = remember(item.fileName) {
                                File(visitPhotosDir(context), item.fileName)
                            }
                            val bitmap = remember(file.absolutePath) {
                                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (bitmap != null) zoomedEntry = item }
                                    .testTag("visit_photo_card_${item.id}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (bitmap != null) {
                                            Image(
                                                bitmap = bitmap.asImageBitmap(),
                                                contentDescription = item.note.ifBlank { item.tag },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.PhotoLibrary,
                                                contentDescription = "Missing photo",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = item.tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (item.note.isNotBlank()) {
                                            Text(
                                                text = item.note,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = formatVisitTimestamp(item.capturedAtMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            runCatching { file.delete() }
                                            val updated = entries.filterNot { it.id == item.id }
                                            persistVisitPhotos(context, patientKey, updated)
                                            entries = updated
                                            onNotify("Visit photo removed")
                                        },
                                        modifier = Modifier.testTag("delete_visit_photo_${item.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete visit photo",
                                            tint = MaterialTheme.colorScheme.error,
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

    val previewItem = zoomedEntry
    if (previewItem != null) {
        val file = File(visitPhotosDir(context), previewItem.fileName)
        val previewBmp = remember(previewItem.id) {
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }
        Dialog(onDismissRequest = { zoomedEntry = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = previewItem.note.ifBlank { previewItem.tag },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                    Text(
                        text = "${previewItem.tag} · ${formatVisitTimestamp(previewItem.capturedAtMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (previewItem.note.isNotBlank()) {
                        Text(text = previewItem.note, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { zoomedEntry = null }) { Text("Close") }
                    }
                }
            }
        }
    }
}

private fun visitPhotosDir(context: Context): File =
    File(context.applicationContext.filesDir, "visit_photos").apply { mkdirs() }

private fun buildPatientPhotoKey(patientName: String, patientPhone: String): String {
    val cleanPhone = patientPhone.filter { it.isDigit() }
    if (cleanPhone.length >= 6) return "ph_${cleanPhone.takeLast(10)}"
    val cleanName = patientName.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
    return "pt_${cleanName.ifBlank { "default" }}"
}

private fun loadVisitPhotos(context: Context, patientKey: String): List<VisitPhotoEntry> {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_VISIT_PHOTOS, Context.MODE_PRIVATE)
    val raw = prefs.getString(patientKey, null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val fileName = obj.optString("fileName", "")
                if (id.isNotBlank() && fileName.isNotBlank()) {
                    add(
                        VisitPhotoEntry(
                            id = id,
                            fileName = fileName,
                            tag = obj.optString("tag", "Follow-up"),
                            note = obj.optString("note", ""),
                            capturedAtMs = obj.optLong("capturedAtMs", 0L),
                        ),
                    )
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun persistVisitPhotos(context: Context, patientKey: String, list: List<VisitPhotoEntry>) {
    val arr = JSONArray()
    list.forEach { entry ->
        arr.put(
            JSONObject().apply {
                put("id", entry.id)
                put("fileName", entry.fileName)
                put("tag", entry.tag)
                put("note", entry.note)
                put("capturedAtMs", entry.capturedAtMs)
            },
        )
    }
    context.applicationContext.getSharedPreferences(PREFS_VISIT_PHOTOS, Context.MODE_PRIVATE)
        .edit()
        .putString(patientKey, arr.toString())
        .apply()
}

private fun savePickedVisitPhoto(
    context: Context,
    patientKey: String,
    uri: Uri,
    tag: String,
    note: String,
): VisitPhotoEntry? {
    return runCatching {
        val inputStream = context.applicationContext.contentResolver.openInputStream(uri) ?: return null
        val decoded = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null
        val maxDim = 1280
        val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val finalBitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            ).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        val id = UUID.randomUUID().toString().take(12)
        val fileName = "${patientKey}_${System.currentTimeMillis()}_$id.jpg"
        val outFile = File(visitPhotosDir(context), fileName)
        FileOutputStream(outFile).use { fos ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 84, fos)
        }
        finalBitmap.recycle()
        VisitPhotoEntry(
            id = id,
            fileName = fileName,
            tag = tag,
            note = note,
            capturedAtMs = System.currentTimeMillis(),
        )
    }.getOrNull()
}

private fun formatVisitTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Unknown date"
    return SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault()).format(Date(epochMs))
}
