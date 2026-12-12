package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
import com.example.ui.components.findMatchingDietPreset
import java.io.OutputStream
import java.util.UUID

data class PairedPrinterInfo(
    val name: String,
    val address: String,
    val device: BluetoothDevice,
)

sealed interface PairedPrintersResult {
    data object NotSupported : PairedPrintersResult
    data object PermissionRequired : PairedPrintersResult
    data object BluetoothDisabled : PairedPrintersResult
    data class Ready(val printers: List<PairedPrinterInfo>) : PairedPrintersResult
}

object BluetoothThermalPrinterHelper {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val mainHandler = Handler(Looper.getMainLooper())

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            emptyArray()
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
        return try {
            val manager = context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            manager?.adapter
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrintersSafe(context: Context): PairedPrintersResult {
        if (!hasBluetoothConnectPermission(context)) {
            return PairedPrintersResult.PermissionRequired
        }
        val adapter = getBluetoothAdapter(context) ?: return PairedPrintersResult.NotSupported
        return try {
            if (!adapter.isEnabled) {
                return PairedPrintersResult.BluetoothDisabled
            }
            val devices = adapter.bondedDevices.orEmpty().map { dev ->
                val safeName = try {
                    dev.name?.takeIf { it.isNotBlank() }
                } catch (_: SecurityException) {
                    null
                } ?: "Bluetooth Printer"
                val safeAddr = try {
                    dev.address.orEmpty()
                } catch (_: SecurityException) {
                    ""
                }
                PairedPrinterInfo(name = safeName, address = safeAddr, device = dev)
            }.sortedBy { it.name.lowercase() }
            PairedPrintersResult.Ready(devices)
        } catch (_: SecurityException) {
            PairedPrintersResult.PermissionRequired
        } catch (_: Exception) {
            PairedPrintersResult.NotSupported
        }
    }

    private fun formatDoctorDisplayName(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("dr.", ignoreCase = true) || trimmed.startsWith("dr ", ignoreCase = true)) {
            trimmed
        } else {
            "Dr. $trimmed"
        }
    }

    private sealed interface ReceiptBlock {
        data class Text(
            val text: String,
            val textSizePx: Float,
            val bold: Boolean = false,
            val alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            val indentPx: Int = 0,
            val topPadPx: Int = 2,
            val bottomPadPx: Int = 4,
        ) : ReceiptBlock

        data class Divider(
            val topPadPx: Int = 8,
            val bottomPadPx: Int = 8,
        ) : ReceiptBlock
    }

    /**
     * Renders the full prescription receipt (with native Android Devanagari/Hindi & English shaping)
     * into a crisp monochrome-ready Bitmap sized exactly to 58mm (384px) or 80mm (576px) thermal paper.
     */
    private fun renderReceiptBitmap(
        clinic: ClinicProfile,
        record: PrescriptionRecord,
        is58mm: Boolean,
        hideHeader: Boolean,
        hideFooter: Boolean,
        dietLookupDiagnosis: String,
    ): Bitmap {
        val paperWidthPx = if (is58mm) 384 else 576
        val sideMarginPx = if (is58mm) 6 else 10
        val contentWidthPx = paperWidthPx - (sideMarginPx * 2)

        val titleSize = if (is58mm) 27f else 33f
        val headingSize = if (is58mm) 22f else 26f
        val bodySize = if (is58mm) 21f else 24f
        val smallSize = if (is58mm) 19f else 22f
        val indentSize = if (is58mm) 14 else 18

        val blocks = mutableListOf<ReceiptBlock>()

        // 1. Optional Clinic Header
        if (!hideHeader) {
            if (clinic.clinicName.isNotBlank()) {
                blocks += ReceiptBlock.Text(
                    text = clinic.clinicName,
                    textSizePx = titleSize,
                    bold = true,
                    alignment = Layout.Alignment.ALIGN_CENTER,
                    topPadPx = 4,
                    bottomPadPx = 3,
                )
            }
            val docName = formatDoctorDisplayName(clinic.doctorName)
            if (docName.isNotBlank()) {
                val docLine = if (clinic.qualification.isNotBlank()) {
                    "$docName (${clinic.qualification})"
                } else {
                    docName
                }
                blocks += ReceiptBlock.Text(
                    text = docLine,
                    textSizePx = smallSize,
                    bold = true,
                    alignment = Layout.Alignment.ALIGN_CENTER,
                    topPadPx = 1,
                    bottomPadPx = 2,
                )
            }
            if (clinic.address.isNotBlank()) {
                blocks += ReceiptBlock.Text(
                    text = clinic.address,
                    textSizePx = smallSize,
                    alignment = Layout.Alignment.ALIGN_CENTER,
                    topPadPx = 1,
                    bottomPadPx = 2,
                )
            }
            if (clinic.contactNumber.isNotBlank()) {
                blocks += ReceiptBlock.Text(
                    text = "Tel: ${clinic.contactNumber}",
                    textSizePx = smallSize,
                    alignment = Layout.Alignment.ALIGN_CENTER,
                    topPadPx = 1,
                    bottomPadPx = 4,
                )
            }
            blocks += ReceiptBlock.Divider()
        }

        // 2. Rx Meta & Patient Details
        val displayDate = RxPrintHelper.formatDisplayDate(record.dateIso)
        if (is58mm) {
            blocks += ReceiptBlock.Text("Rx ID: ${record.rxId}", bodySize, bold = true, bottomPadPx = 2)
            blocks += ReceiptBlock.Text("Date: $displayDate", smallSize, bottomPadPx = 4)
        } else {
            blocks += ReceiptBlock.Text("Rx ID: ${record.rxId}   |   Date: $displayDate", bodySize, bold = true, bottomPadPx = 4)
        }
        blocks += ReceiptBlock.Text(
            text = "Patient: ${record.patientName} (${record.formattedAge}, ${record.gender.label})",
            textSizePx = bodySize,
            bold = true,
            bottomPadPx = 3,
        )
        if (record.phone.isNotBlank()) {
            blocks += ReceiptBlock.Text("Phone: ${record.phone}", smallSize, bottomPadPx = 3)
        }
        val vitalsParts = buildList {
            if (record.bloodPressure.isNotBlank()) add("BP: ${record.bloodPressure}")
            if (record.weight.isNotBlank()) add("Wt: ${record.weight}")
            if (record.pulse.isNotBlank()) add("Pulse: ${record.pulse}")
            if (record.spo2.isNotBlank()) add("SpO2: ${record.spo2}")
        }
        if (vitalsParts.isNotEmpty()) {
            blocks += ReceiptBlock.Text("Vitals: ${vitalsParts.joinToString(" | ")}", smallSize, bottomPadPx = 4)
        }
        blocks += ReceiptBlock.Divider()

        // 3. Diagnosis / Chief Complaints
        if (record.diagnosis.isNotBlank()) {
            blocks += ReceiptBlock.Text("Diagnosis:", headingSize, bold = true, bottomPadPx = 3)
            blocks += ReceiptBlock.Text(record.diagnosis.trim(), bodySize, bottomPadPx = 4)
            blocks += ReceiptBlock.Divider()
        }

        // 4. Prescribed Medicines
        blocks += ReceiptBlock.Text("PRESCRIBED MEDICINES:", headingSize, bold = true, bottomPadPx = 6)
        if (record.medicines.isEmpty()) {
            blocks += ReceiptBlock.Text("No medicines prescribed.", bodySize, bottomPadPx = 4)
        } else {
            record.medicines.forEachIndexed { idx, med ->
                blocks += ReceiptBlock.Text(
                    text = "${idx + 1}. ${med.name}",
                    textSizePx = bodySize,
                    bold = true,
                    topPadPx = if (idx == 0) 2 else 6,
                    bottomPadPx = 2,
                )
                val details = listOf(med.doseFrequency, med.timingInstructions, med.duration)
                    .filter { it.isNotBlank() }
                    .joinToString(" | ")
                if (details.isNotBlank()) {
                    blocks += ReceiptBlock.Text(
                        text = details,
                        textSizePx = smallSize,
                        indentPx = indentSize,
                        topPadPx = 1,
                        bottomPadPx = 2,
                    )
                }
                val hiLine = med.hindiInstruction.trim()
                val visualThermal = MedicineVisualSchedule.parse(med).toThermalLine()
                if (visualThermal.isNotBlank() && hiLine.isBlank()) {
                    blocks += ReceiptBlock.Text(
                        text = visualThermal,
                        textSizePx = smallSize,
                        bold = false,
                        indentPx = indentSize,
                        topPadPx = 1,
                        bottomPadPx = 4,
                    )
                } else if (hiLine.isNotBlank() && hiLine != details) {
                    blocks += ReceiptBlock.Text(
                        text = hiLine,
                        textSizePx = smallSize,
                        bold = false,
                        indentPx = indentSize,
                        topPadPx = 1,
                        bottomPadPx = 4,
                    )
                }
            }
        }

        // 5. Advised Labs
        if (record.labTests.isNotEmpty()) {
            blocks += ReceiptBlock.Divider()
            blocks += ReceiptBlock.Text("Advised Labs:", headingSize, bold = true, bottomPadPx = 3)
            blocks += ReceiptBlock.Text(record.labTests.joinToString(", "), bodySize, bottomPadPx = 4)
        }

        // 6. Auto-matched Hindi Diet Advice
        val matchedDiet = findMatchingDietPreset(dietLookupDiagnosis.ifBlank { record.diagnosis })
        if (matchedDiet != null) {
            blocks += ReceiptBlock.Divider()
            blocks += ReceiptBlock.Text(
                text = "आहार एवं दिनचर्या सलाह (${matchedDiet.conditionHindi}):",
                textSizePx = smallSize,
                bold = true,
                bottomPadPx = 3,
            )
            blocks += ReceiptBlock.Text(
                text = "क्या खाएं: ${matchedDiet.foodsToEat}",
                textSizePx = smallSize,
                bottomPadPx = 3,
            )
            blocks += ReceiptBlock.Text(
                text = "परहेज: ${matchedDiet.foodsToAvoid}",
                textSizePx = smallSize,
                bottomPadPx = 3,
            )
            blocks += ReceiptBlock.Text(
                text = "दिनचर्या: ${matchedDiet.lifestyleAdvice}",
                textSizePx = smallSize,
                bottomPadPx = 4,
            )
        }

        // 7. Follow-up Date
        if (record.followUpDateIso.isNotBlank()) {
            blocks += ReceiptBlock.Divider()
            blocks += ReceiptBlock.Text(
                text = "Follow-up: ${RxPrintHelper.formatDisplayDate(record.followUpDateIso)}",
                textSizePx = bodySize,
                bold = true,
                alignment = Layout.Alignment.ALIGN_CENTER,
                topPadPx = 2,
                bottomPadPx = 4,
            )
        }

        // 8. Optional Footer
        if (!hideFooter) {
            blocks += ReceiptBlock.Divider()
            blocks += ReceiptBlock.Text(
                text = "Thank You • Get Well Soon!",
                textSizePx = smallSize,
                bold = true,
                alignment = Layout.Alignment.ALIGN_CENTER,
                topPadPx = 2,
                bottomPadPx = 8,
            )
        }

        // Measure all layouts first
        val regularTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val boldTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

        val measuredItems = mutableListOf<Pair<ReceiptBlock, StaticLayout?>>()
        var totalHeight = 8 // top padding
        for (block in blocks) {
            when (block) {
                is ReceiptBlock.Text -> {
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        textSize = block.textSizePx
                        typeface = if (block.bold) boldTypeface else regularTypeface
                        isSubpixelText = true
                    }
                    val availWidth = (contentWidthPx - block.indentPx).coerceAtLeast(80)
                    val layout = StaticLayout.Builder
                        .obtain(block.text, 0, block.text.length, paint, availWidth)
                        .setAlignment(block.alignment)
                        .setLineSpacing(2f, 1.05f)
                        .setIncludePad(true)
                        .build()
                    totalHeight += block.topPadPx + layout.height + block.bottomPadPx
                    measuredItems += block to layout
                }
                is ReceiptBlock.Divider -> {
                    totalHeight += block.topPadPx + 2 + block.bottomPadPx
                    measuredItems += block to null
                }
            }
        }
        totalHeight += 12 // bottom breathing room

        val bitmap = Bitmap.createBitmap(paperWidthPx, totalHeight.coerceAtLeast(32), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }

        var cursorY = 8f
        for ((block, layout) in measuredItems) {
            when (block) {
                is ReceiptBlock.Text -> {
                    cursorY += block.topPadPx
                    if (layout != null) {
                        canvas.save()
                        canvas.translate((sideMarginPx + block.indentPx).toFloat(), cursorY)
                        layout.draw(canvas)
                        canvas.restore()
                        cursorY += layout.height
                    }
                    cursorY += block.bottomPadPx
                }
                is ReceiptBlock.Divider -> {
                    cursorY += block.topPadPx
                    canvas.drawLine(
                        sideMarginPx.toFloat(),
                        cursorY + 1f,
                        (paperWidthPx - sideMarginPx).toFloat(),
                        cursorY + 1f,
                        dividerPaint,
                    )
                    cursorY += 2f + block.bottomPadPx
                }
            }
        }
        return bitmap
    }

    /**
     * Streams a Bitmap to an ESC/POS thermal printer using standard GS v 0 raster graphics,
     * sliced into 24-row horizontal strips with flow-control pauses to prevent RX buffer overflow
     * on portable 58mm/80mm Bluetooth thermal printers.
     */
    private fun writeBitmapAsEscPosRaster(outputStream: OutputStream, bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        val widthBytes = (width + 7) / 8
        val stripHeight = 24
        val rowPixels = IntArray(width * stripHeight)

        // Threshold 185 keeps anti-aliased Hindi matras and shirorekha crisp and dark
        val darkThreshold = 185

        var y = 0
        while (y < height) {
            val h = minOf(stripHeight, height - y)
            bitmap.getPixels(rowPixels, 0, width, 0, y, width, h)

            val packet = ByteArray(8 + widthBytes * h)
            // GS v 0 m xL xH yL yH
            packet[0] = 0x1D
            packet[1] = 0x76
            packet[2] = 0x30
            packet[3] = 0x00
            packet[4] = (widthBytes and 0xFF).toByte()
            packet[5] = ((widthBytes shr 8) and 0xFF).toByte()
            packet[6] = (h and 0xFF).toByte()
            packet[7] = ((h shr 8) and 0xFF).toByte()

            var dstIdx = 8
            for (row in 0 until h) {
                val rowOffset = row * width
                for (bx in 0 until widthBytes) {
                    var byteVal = 0
                    val baseX = bx * 8
                    for (bit in 0 until 8) {
                        val px = baseX + bit
                        if (px < width) {
                            val pixel = rowPixels[rowOffset + px]
                            val r = (pixel shr 16) and 0xFF
                            val g = (pixel shr 8) and 0xFF
                            val b = pixel and 0xFF
                            val luminance = (r * 299 + g * 587 + b * 114) / 1000
                            if (luminance < darkThreshold) {
                                byteVal = byteVal or (0x80 ushr bit)
                            }
                        }
                    }
                    packet[dstIdx++] = byteVal.toByte()
                }
            }

            outputStream.write(packet)
            outputStream.flush()
            try {
                Thread.sleep(35L)
            } catch (_: InterruptedException) {
                break
            }
            y += h
        }
    }

    @SuppressLint("MissingPermission")
    fun printViaBluetooth(
        context: Context,
        device: BluetoothDevice,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
        is58mm: Boolean,
        hideHeader: Boolean = clinic.hideHeaderOnPrint,
        hideFooter: Boolean = clinic.hideFooterOnPrint,
        dietLookupDiagnosis: String = record.diagnosis,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {},
    ) {
        if (!hasBluetoothConnectPermission(context)) {
            mainHandler.post { onError("Nearby Devices (Bluetooth) permission is required to print.") }
            return
        }

        val appContext = context.applicationContext
        Thread {
            var socket: BluetoothSocket? = null
            var outputStream: OutputStream? = null
            var receiptBitmap: Bitmap? = null
            try {
                val adapter = getBluetoothAdapter(appContext)
                if (adapter == null) {
                    mainHandler.post { onError("Bluetooth is not available on this device.") }
                    return@Thread
                }
                if (!adapter.isEnabled) {
                    mainHandler.post { onError("Bluetooth is OFF. Please turn on Bluetooth and try again.") }
                    return@Thread
                }

                // Render crisp bitmap (supports Hindi Devanagari + English + Diet chart accurately)
                receiptBitmap = renderReceiptBitmap(
                    clinic = clinic,
                    record = record,
                    is58mm = is58mm,
                    hideHeader = hideHeader,
                    hideFooter = hideFooter,
                    dietLookupDiagnosis = dietLookupDiagnosis,
                )

                // Cancel discovery only if permitted; ignore SecurityException if SCAN wasn't granted
                try {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    ) {
                        adapter.cancelDiscovery()
                    }
                } catch (_: SecurityException) {
                    // Safe to proceed with bonded SPP connection
                }

                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                outputStream = socket.outputStream

                // ESC @ (Initialize) + Center alignment
                outputStream.write(byteArrayOf(0x1B, 0x40))
                outputStream.write(byteArrayOf(0x1B, 0x61, 0x01))
                outputStream.flush()

                writeBitmapAsEscPosRaster(outputStream, receiptBitmap)

                // Feed paper past tear bar
                outputStream.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A))
                outputStream.flush()

                // Give Bluetooth TX buffer time to drain before closing RFCOMM socket
                try {
                    Thread.sleep(450L)
                } catch (_: InterruptedException) {
                    // Ignore
                }

                mainHandler.post { onSuccess() }
            } catch (e: SecurityException) {
                mainHandler.post { onError("Bluetooth permission denied. Please allow Nearby Devices permission.") }
            } catch (e: Exception) {
                mainHandler.post { onError(e.localizedMessage ?: "Bluetooth printer connection failed. Make sure the printer is ON and nearby.") }
            } finally {
                try { receiptBitmap?.recycle() } catch (_: Exception) {}
                try { outputStream?.close() } catch (_: Exception) {}
                try { socket?.close() } catch (_: Exception) {}
            }
        }.start()
    }
}
