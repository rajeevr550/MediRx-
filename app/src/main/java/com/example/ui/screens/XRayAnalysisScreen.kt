package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ai.FindingStatus
import com.example.data.ai.XRayAnalysisResult
import com.example.data.ai.XRayAnalyzer
import com.example.data.ai.XRayFinding
import com.example.data.ai.XRayFocalMarker
import com.example.data.ai.XRayRegion
import com.example.data.ai.XRayUrgency
import com.example.data.model.ClinicProfile
import com.example.ui.viewmodel.XRayScanUiState
import com.example.util.XRayReportPrintHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun XRayAnalysisScreen(
    clinicProfile: ClinicProfile,
    currentPatientName: String,
    currentPatientSummary: String,
    selectedUri: Uri?,
    selectedFileName: String,
    selectedRegion: XRayRegion,
    clinicalNotes: String,
    scanState: XRayScanUiState,
    onSelectXRayFile: (Uri, String) -> Unit,
    onClearXRay: () -> Unit,
    onSelectRegion: (XRayRegion) -> Unit,
    onClinicalNotesChange: (String) -> Unit,
    onAnalyzeXRay: (rotationDegrees: Int) -> Unit,
    onApplyResultToRx: (XRayAnalysisResult) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var invertFilm by remember { mutableStateOf(false) }
    var contrast by remember { mutableFloatStateOf(1.0f) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var showAdjustControls by remember { mutableStateOf(false) }
    var showMarkers by remember { mutableStateOf(true) }
    var markFractureMode by remember { mutableStateOf(false) }
    var manualMarkers by remember { mutableStateOf<List<XRayFocalMarker>>(emptyList()) }
    var showFullScreenViewer by remember { mutableStateOf(false) }
    var inlineViewportSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(selectedUri) {
        invertFilm = false
        contrast = 1.0f
        brightness = 0f
        zoom = 1.0f
        panOffset = Offset.Zero
        rotationDegrees = 0
        manualMarkers = emptyList()
        markFractureMode = false
        showMarkers = true
    }

    LaunchedEffect(selectedUri, rotationDegrees) {
        if (selectedUri == null) {
            previewBitmap = null
        } else {
            previewBitmap = withContext(Dispatchers.IO) {
                XRayAnalyzer.decodeXRayBitmap(context, selectedUri, rotationDegrees)
            }
        }
    }

    val aiMarkers = (scanState as? XRayScanUiState.Success)?.result?.focalMarkers.orEmpty()
    val allMarkers = remember(aiMarkers, manualMarkers) { aiMarkers + manualMarkers }
    val visibleMarkers = if (showMarkers) allMarkers else emptyList()

    fun focusOnMarker(marker: XRayFocalMarker, viewport: IntSize, bmp: Bitmap) {
        if (viewport.width <= 0 || viewport.height <= 0 || bmp.width <= 0 || bmp.height <= 0) return
        val targetZoom = 2.6f
        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
        val vpAspect = viewport.width.toFloat() / viewport.height.toFloat()
        val (imgW, imgH) = if (vpAspect > bmpAspect) {
            viewport.height * bmpAspect to viewport.height.toFloat()
        } else {
            viewport.width.toFloat() to viewport.width / bmpAspect
        }
        val dx = ((marker.xPercent / 100f) - 0.5f) * imgW
        val dy = ((marker.yPercent / 100f) - 0.5f) * imgH
        val maxPanX = ((imgW * targetZoom - viewport.width).coerceAtLeast(0f) / 2f) + viewport.width * 0.25f
        val maxPanY = ((imgH * targetZoom - viewport.height).coerceAtLeast(0f) / 2f) + viewport.height * 0.25f
        zoom = targetZoom
        panOffset = Offset(
            x = (-dx * targetZoom).coerceIn(-maxPanX, maxPanX),
            y = (-dy * targetZoom).coerceIn(-maxPanY, maxPanY),
        )
        showMarkers = true
    }

    fun resolveName(uri: Uri, fallback: String): String = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: fallback
    } catch (_: Exception) {
        fallback
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onSelectXRayFile(uri, resolveName(uri, "X-Ray Film.jpg"))
        }
    }

    val pdfOrFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onSelectXRayFile(uri, resolveName(uri, "X-Ray Scan"))
        }
    }

    val colorFilter = remember(invertFilm, contrast, brightness) {
        buildRadiologyColorFilter(
            invert = invertFilm,
            contrast = contrast,
            brightness = brightness,
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Header & Upload Controls
            item(key = "xray_header_card") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Biotech,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.xray_screen_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.xray_screen_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = scanState !is XRayScanUiState.Loading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("xray_pick_photo_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.xray_upload_photo), maxLines = 1)
                            }

                            FilledTonalButton(
                                onClick = {
                                    pdfOrFileLauncher.launch(arrayOf("image/*", "application/pdf"))
                                },
                                enabled = scanState !is XRayScanUiState.Loading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("xray_pick_file_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.xray_upload_file), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 2. Radiology Lightbox Viewer (when X-ray selected) or Empty State
            item(key = "xray_lightbox_card") {
                if (previewBitmap != null) {
                    val bmp = previewBitmap!!
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = selectedFileName.ifBlank { "X-Ray Film" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = onClearXRay,
                                    enabled = scanState !is XRayScanUiState.Loading,
                                    modifier = Modifier.testTag("xray_clear_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remove")
                                }
                            }

                            // Dark Radiology Lightbox Viewport (Zoom + Slide + Red Fracture Circles)
                            XRayInteractiveLightbox(
                                bitmap = bmp,
                                colorFilter = colorFilter,
                                zoom = zoom,
                                panOffset = panOffset,
                                markers = visibleMarkers,
                                invertFilm = invertFilm,
                                markMode = markFractureMode,
                                onViewportSizeChanged = { inlineViewportSize = it },
                                onZoomPanChange = { nextZoom, nextPan ->
                                    zoom = nextZoom
                                    panOffset = nextPan
                                },
                                onAddManualMarker = { xPct, yPct ->
                                    val idx = manualMarkers.size + 1
                                    manualMarkers = manualMarkers + XRayFocalMarker(
                                        label = "Fracture Mark #$idx",
                                        xPercent = xPct,
                                        yPercent = yPct,
                                        radiusPercent = 9f,
                                        severity = "Fracture",
                                        isManual = true,
                                    )
                                    showMarkers = true
                                },
                                onOpenFullScreen = { showFullScreenViewer = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(310.dp),
                            )

                            // Always-visible Zoom & Slide Bar (immediately available after X-ray upload)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        val next = (zoom - 0.5f).coerceIn(1f, 5f)
                                        zoom = next
                                        if (next <= 1.02f) panOffset = Offset.Zero
                                    },
                                    enabled = zoom > 1.02f,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("xray_zoom_out_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ZoomOut,
                                        contentDescription = "Zoom out X-ray",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Slider(
                                    value = zoom,
                                    onValueChange = {
                                        zoom = it
                                        if (it <= 1.02f) panOffset = Offset.Zero
                                    },
                                    valueRange = 1.0f..5.0f,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("xray_zoom_slider"),
                                )
                                FilledTonalIconButton(
                                    onClick = { zoom = (zoom + 0.5f).coerceIn(1f, 5f) },
                                    enabled = zoom < 4.98f,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("xray_zoom_in_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ZoomIn,
                                        contentDescription = "Zoom in X-ray",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { showFullScreenViewer = true },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("xray_fullscreen_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = "Full screen zoom and slide viewer",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            // Red-Circle Marker Focus Chips (Tap any chip to zoom & slide onto fracture)
                            if (allMarkers.isNotEmpty()) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    allMarkers.forEach { marker ->
                                        FilterChip(
                                            selected = true,
                                            onClick = { focusOnMarker(marker, inlineViewportSize, bmp) },
                                            label = {
                                                Text(
                                                    text = marker.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.MyLocation,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFFFEE2E2),
                                                selectedLabelColor = Color(0xFF991B1B),
                                                selectedLeadingIconColor = Color(0xFFDC2626),
                                            ),
                                        )
                                    }
                                }
                            }

                            // Lightbox Tools Row
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = markFractureMode,
                                    onClick = { markFractureMode = !markFractureMode },
                                    label = { Text(if (markFractureMode) "Tap X-Ray to Circle" else "Mark Fracture") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.AddCircleOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFDC2626),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White,
                                    ),
                                    modifier = Modifier.testTag("xray_mark_fracture_chip"),
                                )
                                if (allMarkers.isNotEmpty()) {
                                    FilterChip(
                                        selected = showMarkers,
                                        onClick = { showMarkers = !showMarkers },
                                        label = { Text(if (showMarkers) "Circles On" else "Circles Off") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (showMarkers) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        modifier = Modifier.testTag("xray_toggle_markers_chip"),
                                    )
                                }
                                if (manualMarkers.isNotEmpty()) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { manualMarkers = emptyList() },
                                        label = { Text("Clear Marks") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        modifier = Modifier.testTag("xray_clear_marks_chip"),
                                    )
                                }
                                FilterChip(
                                    selected = invertFilm,
                                    onClick = { invertFilm = !invertFilm },
                                    label = { Text("Invert") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.InvertColors,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("xray_invert_chip"),
                                )
                                FilterChip(
                                    selected = showAdjustControls,
                                    onClick = { showAdjustControls = !showAdjustControls },
                                    label = { Text("Contrast") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("xray_adjust_chip"),
                                )
                                FilterChip(
                                    selected = rotationDegrees != 0,
                                    onClick = {
                                        rotationDegrees = (rotationDegrees + 90) % 360
                                        panOffset = Offset.Zero
                                    },
                                    label = { Text("Rotate 90°") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("xray_rotate_chip"),
                                )
                                if (invertFilm || contrast != 1.0f || brightness != 0f || zoom != 1.0f || rotationDegrees != 0 || panOffset != Offset.Zero) {
                                    TextButton(
                                        onClick = {
                                            invertFilm = false
                                            contrast = 1.0f
                                            brightness = 0f
                                            zoom = 1.0f
                                            panOffset = Offset.Zero
                                            rotationDegrees = 0
                                            markFractureMode = false
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reset")
                                    }
                                }
                            }

                            AnimatedVisibility(visible = showAdjustControls) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Contrast,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text("Contrast", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(68.dp))
                                        Slider(
                                            value = contrast,
                                            onValueChange = { contrast = it },
                                            valueRange = 0.6f..2.2f,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text("Brightness", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(68.dp))
                                        Slider(
                                            value = brightness,
                                            onValueChange = { brightness = it },
                                            valueRange = -80f..80f,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.HealthAndSafety,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Upload Chest, Bone, Spine, Dental or KUB X-Ray",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Select a clear X-ray photo or PDF above to view with invert/contrast controls and run structured AI radiology analysis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 3. Body Region Selector & Clinical History + Analyze CTA
            item(key = "xray_controls_card") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Body Region / Study Type",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            XRayRegion.entries.forEach { region ->
                                FilterChip(
                                    selected = selectedRegion == region,
                                    onClick = { onSelectRegion(region) },
                                    label = { Text(region.label) },
                                    modifier = Modifier.testTag("xray_region_${region.name.lowercase()}"),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = clinicalNotes,
                            onValueChange = onClinicalNotesChange,
                            label = { Text("Clinical History / Symptoms (Optional)") },
                            placeholder = { Text("e.g., Productive cough 10 days, fever, right wrist trauma...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xray_clinical_notes_input"),
                        )

                        if (currentPatientSummary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Active Rx context linked: $currentPatientSummary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { onAnalyzeXRay(rotationDegrees) },
                            enabled = selectedUri != null && scanState !is XRayScanUiState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("xray_analyze_button"),
                        ) {
                            if (scanState is XRayScanUiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Analyzing X-Ray Film...")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.xray_analyze_cta),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Scan Status & Structured Results
            when (scanState) {
                is XRayScanUiState.Idle -> Unit

                is XRayScanUiState.Loading -> {
                    item(key = "xray_loading_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xray_loading_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Running Systematic X-Ray Assessment...",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Inspecting anatomical structures, impression, next steps & Hindi summary.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                is XRayScanUiState.Error -> {
                    item(key = "xray_error_card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("xray_error_banner"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = scanState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    FilledTonalButton(
                                        onClick = { onAnalyzeXRay(rotationDegrees) },
                                        enabled = selectedUri != null,
                                        modifier = Modifier.testTag("xray_retry_button"),
                                    ) {
                                        Text("Retry Analysis")
                                    }
                                }
                            }
                        }
                    }
                }

                is XRayScanUiState.Success -> {
                    val result = scanState.result
                    item(key = "xray_result_report") {
                        XRayResultSection(
                            result = result,
                            onApplyToRx = { onApplyResultToRx(result) },
                            onPrintReport = {
                                XRayReportPrintHelper.printXRayReportA4(
                                    context = context,
                                    clinic = clinicProfile,
                                    patientName = currentPatientName,
                                    clinicalNotes = clinicalNotes,
                                    result = result,
                                    thumbnailBitmap = previewBitmap,
                                    focalMarkers = allMarkers,
                                    onError = onNotify,
                                )
                            },
                            onShareSummary = {
                                XRayReportPrintHelper.shareXRaySummary(
                                    context = context,
                                    clinic = clinicProfile,
                                    patientName = currentPatientName,
                                    result = result,
                                    onError = onNotify,
                                )
                            },
                        )
                    }
                }
            }

            item(key = "xray_bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Full-Screen PACS Zoom, Slide & Red-Circle Viewer Dialog
        val fullBmp = previewBitmap
        if (showFullScreenViewer && fullBmp != null) {
            Dialog(
                onDismissRequest = { showFullScreenViewer = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(
                    color = Color(0xFF05080D),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedFileName.ifBlank { "X-Ray Film Viewer" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (markFractureMode) "Tap anywhere on film to add red fracture circle" else "Pinch to zoom · Drag to slide · Double-tap 2.5x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                )
                            }
                            IconButton(onClick = { showFullScreenViewer = false }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close full screen viewer",
                                    tint = Color.White,
                                )
                            }
                        }

                        XRayInteractiveLightbox(
                            bitmap = fullBmp,
                            colorFilter = colorFilter,
                            zoom = zoom,
                            panOffset = panOffset,
                            markers = visibleMarkers,
                            invertFilm = invertFilm,
                            markMode = markFractureMode,
                            onViewportSizeChanged = {},
                            onZoomPanChange = { nextZoom, nextPan ->
                                zoom = nextZoom
                                panOffset = nextPan
                            },
                            onAddManualMarker = { xPct, yPct ->
                                val idx = manualMarkers.size + 1
                                manualMarkers = manualMarkers + XRayFocalMarker(
                                    label = "Fracture Mark #$idx",
                                    xPercent = xPct,
                                    yPercent = yPct,
                                    radiusPercent = 9f,
                                    severity = "Fracture",
                                    isManual = true,
                                )
                                showMarkers = true
                            },
                            onOpenFullScreen = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    val next = (zoom - 0.5f).coerceIn(1f, 5f)
                                    zoom = next
                                    if (next <= 1.02f) panOffset = Offset.Zero
                                },
                            ) {
                                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
                            }
                            Slider(
                                value = zoom,
                                onValueChange = {
                                    zoom = it
                                    if (it <= 1.02f) panOffset = Offset.Zero
                                },
                                valueRange = 1.0f..5.0f,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { zoom = (zoom + 0.5f).coerceIn(1f, 5f) }) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = Color.White)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = markFractureMode,
                                onClick = { markFractureMode = !markFractureMode },
                                label = { Text(if (markFractureMode) "Marking On" else "Mark Fracture") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFDC2626),
                                    selectedLabelColor = Color.White,
                                ),
                            )
                            if (allMarkers.isNotEmpty()) {
                                FilterChip(
                                    selected = showMarkers,
                                    onClick = { showMarkers = !showMarkers },
                                    label = { Text(if (showMarkers) "Hide Circles" else "Show Circles") },
                                )
                            }
                            FilterChip(
                                selected = invertFilm,
                                onClick = { invertFilm = !invertFilm },
                                label = { Text("Invert") },
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    zoom = 1.0f
                                    panOffset = Offset.Zero
                                },
                                label = { Text("Reset Zoom") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun XRayInteractiveLightbox(
    bitmap: Bitmap,
    colorFilter: ColorFilter,
    zoom: Float,
    panOffset: Offset,
    markers: List<XRayFocalMarker>,
    invertFilm: Boolean,
    markMode: Boolean,
    onViewportSizeChanged: (IntSize) -> Unit,
    onZoomPanChange: (Float, Offset) -> Unit,
    onAddManualMarker: (Float, Float) -> Unit,
    onOpenFullScreen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val latestZoom by rememberUpdatedState(zoom)
    val latestPan by rememberUpdatedState(panOffset)
    val latestMarkMode by rememberUpdatedState(markMode)
    val latestOnZoomPan by rememberUpdatedState(onZoomPanChange)
    val latestOnAddMarker by rememberUpdatedState(onAddManualMarker)
    val bmpAspect = remember(bitmap) {
        (bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)).coerceIn(0.35f, 3.0f)
    }

    fun computeFittedSize(vp: IntSize): Pair<Float, Float> {
        if (vp.width <= 0 || vp.height <= 0) return 1f to 1f
        val vpAspect = vp.width.toFloat() / vp.height.toFloat()
        return if (vpAspect > bmpAspect) {
            vp.height * bmpAspect to vp.height.toFloat()
        } else {
            vp.width.toFloat() to vp.width / bmpAspect
        }
    }

    fun clampPan(rawPan: Offset, currentZoom: Float, vp: IntSize): Offset {
        if (currentZoom <= 1.02f || vp.width <= 0 || vp.height <= 0) return Offset.Zero
        val (imgW, imgH) = computeFittedSize(vp)
        val maxX = ((imgW * currentZoom - vp.width).coerceAtLeast(0f) / 2f) + vp.width * 0.22f
        val maxY = ((imgH * currentZoom - vp.height).coerceAtLeast(0f) / 2f) + vp.height * 0.22f
        return Offset(
            x = rawPan.x.coerceIn(-maxX, maxX),
            y = rawPan.y.coerceIn(-maxY, maxY),
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clipToBounds()
            .background(Color(0xFF090E14))
            .onSizeChanged { sz ->
                viewportSize = sz
                onViewportSizeChanged(sz)
            }
            .pointerInput(bmpAspect) {
                detectTapGestures(
                    onDoubleTap = {
                        if (latestMarkMode) return@detectTapGestures
                        if (latestZoom > 1.2f) {
                            latestOnZoomPan(1.0f, Offset.Zero)
                        } else {
                            latestOnZoomPan(2.5f, Offset.Zero)
                        }
                    },
                    onTap = { tapPos ->
                        if (!latestMarkMode || viewportSize.width <= 0 || viewportSize.height <= 0) return@detectTapGestures
                        val (imgW, imgH) = computeFittedSize(viewportSize)
                        val curZ = latestZoom
                        val curP = latestPan
                        val localX = (tapPos.x - viewportSize.width / 2f - curP.x) / curZ + imgW / 2f
                        val localY = (tapPos.y - viewportSize.height / 2f - curP.y) / curZ + imgH / 2f
                        val xPct = ((localX / imgW) * 100f).coerceIn(4f, 96f)
                        val yPct = ((localY / imgH) * 100f).coerceIn(4f, 96f)
                        latestOnAddMarker(xPct, yPct)
                    },
                )
            }
            .pointerInput(bmpAspect) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var curZoom = latestZoom
                    var curPan = latestPan
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val gestureZoom = event.calculateZoom()
                        val gesturePan = event.calculatePan()
                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                        val isPinching = pointerCount >= 2 && (abs(gestureZoom - 1f) > 0.004f || centroidSize > 0f)
                        val isPanningZoomed = curZoom > 1.02f && (abs(gesturePan.x) > 0.4f || abs(gesturePan.y) > 0.4f)
                        if (isPinching || isPanningZoomed) {
                            val nextZoom = (curZoom * gestureZoom).coerceIn(1.0f, 5.0f)
                            val nextPan = clampPan(curPan + gesturePan, nextZoom, viewportSize)
                            curZoom = nextZoom
                            curPan = nextPan
                            latestOnZoomPan(nextZoom, nextPan)
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(bmpAspect)
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = panOffset.x
                    translationY = panOffset.y
                },
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_xray_preview),
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )

            if (markers.isNotEmpty()) {
                val invScale = (1f / zoom).coerceIn(0.3f, 1.0f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val minSide = minOf(size.width, size.height)
                    val labelPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textSize = (minSide * 0.044f * invScale).coerceIn(18f, 34f)
                        isFakeBoldText = true
                    }
                    val pillPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(225, 185, 28, 28)
                        style = AndroidPaint.Style.FILL
                    }

                    markers.forEach { marker ->
                        val cx = (marker.xPercent / 100f) * size.width
                        val cy = (marker.yPercent / 100f) * size.height
                        val radius = ((marker.radiusPercent / 100f) * minSide).coerceIn(18f, minSide * 0.28f)
                        val strokeW = (4.5f * invScale).coerceAtLeast(2.2f)

                        // Soft red highlight fill
                        drawCircle(
                            color = Color(0x33EF4444),
                            radius = radius,
                            center = Offset(cx, cy),
                        )
                        // Outer bright red fracture ring
                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = radius,
                            center = Offset(cx, cy),
                            style = Stroke(width = strokeW),
                        )
                        // Inner dashed precision reticle
                        drawCircle(
                            color = Color(0xCCFCA5A5),
                            radius = radius * 0.78f,
                            center = Offset(cx, cy),
                            style = Stroke(
                                width = strokeW * 0.55f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * invScale, 8f * invScale)),
                            ),
                        )
                        // Crosshair ticks around the circle
                        val tick = (radius * 0.24f).coerceAtLeast(6f)
                        drawLine(Color(0xFFEF4444), Offset(cx, cy - radius - tick), Offset(cx, cy - radius + 2f), strokeW * 0.8f)
                        drawLine(Color(0xFFEF4444), Offset(cx, cy + radius - 2f), Offset(cx, cy + radius + tick), strokeW * 0.8f)
                        drawLine(Color(0xFFEF4444), Offset(cx - radius - tick, cy), Offset(cx - radius + 2f, cy), strokeW * 0.8f)
                        drawLine(Color(0xFFEF4444), Offset(cx + radius - 2f, cy), Offset(cx + radius + tick, cy), strokeW * 0.8f)

                        // Floating red label pill above the circle
                        val label = marker.label.take(26)
                        val textWidth = labelPaint.measureText(label)
                        val padH = 10f * invScale
                        val padV = 6f * invScale
                        val boxW = textWidth + padH * 2f
                        val boxH = labelPaint.textSize + padV * 2f
                        val boxLeft = (cx - boxW / 2f).coerceIn(4f, (size.width - boxW - 4f).coerceAtLeast(4f))
                        val boxBottom = (cy - radius - 8f * invScale).coerceAtLeast(boxH + 4f)
                        val boxTop = boxBottom - boxH
                        drawContext.canvas.nativeCanvas.drawRoundRect(
                            boxLeft,
                            boxTop,
                            boxLeft + boxW,
                            boxBottom,
                            10f * invScale,
                            10f * invScale,
                            pillPaint,
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            boxLeft + padH,
                            boxBottom - padV - 2f * invScale,
                            labelPaint,
                        )
                    }
                }
            }
        }

        // Top-left gesture/marking guidance pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (markMode) Color(0xE6DC2626) else Color.Black.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Text(
                text = when {
                    markMode -> "Tap fracture spot to mark"
                    zoom > 1.05f -> "Drag to slide · Pinch to zoom"
                    else -> "Pinch / Double-tap to zoom"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Top-right zoom indicator pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.68f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
        ) {
            Text(
                text = "${String.format("%.1f", zoom)}x${if (invertFilm) " · INV" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Bottom-right expand button (inline mode only)
        if (onOpenFullScreen != null) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.68f),
                onClick = onOpenFullScreen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = "Expand X-ray viewer",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun XRayResultSection(
    result: XRayAnalysisResult,
    onApplyToRx: () -> Unit,
    onPrintReport: () -> Unit,
    onShareSummary: () -> Unit,
) {
    val (urgencyBg, urgencyFg) = when (result.urgency) {
        XRayUrgency.EMERGENCY -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        XRayUrgency.URGENT -> MaterialTheme.colorScheme.tertiary to MaterialTheme.colorScheme.onTertiary
        XRayUrgency.NORMAL -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        XRayUrgency.ROUTINE -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.onSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("xray_result_container"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Study Overview + Impression Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            border = BorderStroke(1.5.dp, urgencyBg.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = result.studyType,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Quality: ${result.imageQuality}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = urgencyBg,
                    ) {
                        Text(
                            text = result.urgency.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = urgencyFg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Text(
                    text = "PRIMARY IMPRESSION",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = result.impression,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )

                if (result.differentialDiagnoses.isNotEmpty()) {
                    Text(
                        text = "Differential Considerations",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        result.differentialDiagnoses.forEach { diff ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = diff,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Systematic Anatomical Findings
        if (result.findings.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Systematic Region-by-Region Findings",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    result.findings.forEachIndexed { index, finding ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                        FindingRowItem(finding = finding)
                    }
                }
            }
        }

        // Recommended Next Steps
        if (result.recommendedNextSteps.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Recommended Confirmatory Tests & Next Steps",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    result.recommendedNextSteps.forEach { step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp),
                            )
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Hindi Patient Explanation Card
        if (result.hindiSummary.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Patient Explanation (Hindi / Hinglish)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = result.hindiSummary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        // Suggested Rx Medicines Preview (if present)
        if (result.suggestedMedicines.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Medication,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Suggested Supportive Rx Draft (Doctor Review)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    result.suggestedMedicines.forEach { med ->
                        Text(
                            text = "• ${med.name} — ${med.doseFrequency} · ${med.timingInstructions} · ${med.duration}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        // Action Bar: Add to Rx, Print A4 Report, Share
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onApplyToRx,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("xray_apply_to_rx_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.NoteAdd,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Add Findings & Advice to Rx Builder",
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onPrintReport,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("xray_print_report_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print A4 PDF")
                }

                OutlinedButton(
                    onClick = onShareSummary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("xray_share_summary_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }

        // Clinical Decision-Support Disclaimer
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = result.clinicalDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FindingRowItem(finding: XRayFinding) {
    val (badgeBg, badgeFg) = when (finding.status) {
        FindingStatus.ABNORMAL -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        FindingStatus.EQUIVOCAL -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        FindingStatus.NORMAL -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = finding.region,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = badgeBg,
            ) {
                Text(
                    text = finding.status.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Text(
            text = finding.observation,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun buildRadiologyColorFilter(
    invert: Boolean,
    contrast: Float,
    brightness: Float,
): ColorFilter {
    val scale = if (invert) -contrast else contrast
    val offset = if (invert) {
        255f - 128f * (contrast - 1f) - brightness
    } else {
        128f * (1f - contrast) + brightness
    }
    val matrix = ColorMatrix(
        floatArrayOf(
            scale, 0f, 0f, 0f, offset,
            0f, scale, 0f, 0f, offset,
            0f, 0f, scale, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    return ColorFilter.colorMatrix(matrix)
}
