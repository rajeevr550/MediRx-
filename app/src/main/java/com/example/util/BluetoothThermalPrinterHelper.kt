package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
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

    @SuppressLint("MissingPermission")
    fun printViaBluetooth(
        context: Context,
        device: BluetoothDevice,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
        is58mm: Boolean,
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

                // ESC/POS Command bytes
                val escInit = byteArrayOf(0x1B, 0x40)
                val escAlignLeft = byteArrayOf(0x1B, 0x61, 0x00)
                val escAlignCenter = byteArrayOf(0x1B, 0x61, 0x01)
                val escBoldOn = byteArrayOf(0x1B, 0x45, 0x01)
                val escBoldOff = byteArrayOf(0x1B, 0x45, 0x00)
                val lf = byteArrayOf(0x0A)

                outputStream.write(escInit)

                fun writeLine(text: String, bold: Boolean = false, center: Boolean = false) {
                    if (center) outputStream.write(escAlignCenter) else outputStream.write(escAlignLeft)
                    if (bold) outputStream.write(escBoldOn) else outputStream.write(escBoldOff)
                    outputStream.write((text + "\n").toByteArray(Charsets.UTF_8))
                }

                fun writeDashedLine() {
                    outputStream.write(escAlignLeft)
                    outputStream.write(escBoldOff)
                    val widthChars = if (is58mm) 32 else 48
                    outputStream.write(("-".repeat(widthChars) + "\n").toByteArray(Charsets.UTF_8))
                }

                // Header
                writeLine(clinic.clinicName, bold = true, center = true)
                if (clinic.doctorName.isNotBlank()) writeLine("Dr. ${clinic.doctorName} (${clinic.qualification})", center = true)
                if (clinic.address.isNotBlank()) writeLine(clinic.address, center = true)
                if (clinic.contactNumber.isNotBlank()) writeLine("Tel: ${clinic.contactNumber}", center = true)
                writeDashedLine()

                // Meta
                writeLine("Rx ID: ${record.rxId}   Date: ${RxPrintHelper.formatDisplayDate(record.dateIso)}")
                writeLine("Patient: ${record.patientName} (${record.formattedAge}, ${record.gender.label})")
                if (record.phone.isNotBlank()) writeLine("Phone: ${record.phone}")
                if (record.bloodPressure.isNotBlank() || record.weight.isNotBlank()) {
                    writeLine("Vitals: BP: ${record.bloodPressure.ifBlank { "-" }} | Wt: ${record.weight.ifBlank { "-" }}")
                }
                writeDashedLine()

                if (record.diagnosis.isNotBlank()) {
                    writeLine("Diagnosis:", bold = true)
                    writeLine(record.diagnosis)
                    writeDashedLine()
                }

                writeLine("PRESCRIBED MEDICINES:", bold = true)
                if (record.medicines.isEmpty()) {
                    writeLine("No medicines prescribed.")
                } else {
                    record.medicines.forEachIndexed { idx, m ->
                        writeLine("${idx + 1}. ${m.name}", bold = true)
                        val details = listOf(m.doseFrequency, m.timingInstructions, m.duration)
                            .filter { it.isNotBlank() }
                            .joinToString(" | ")
                        if (details.isNotBlank()) writeLine("   $details")
                        if (m.hindiInstruction.isNotBlank()) writeLine("   (${m.hindiInstruction})")
                    }
                }

                if (record.labTests.isNotEmpty()) {
                    writeDashedLine()
                    writeLine("Advised Labs:", bold = true)
                    writeLine(record.labTests.joinToString(", "))
                }

                if (record.followUpDateIso.isNotBlank()) {
                    writeDashedLine()
                    writeLine("Follow-up: ${RxPrintHelper.formatDisplayDate(record.followUpDateIso)}", center = true)
                }

                writeDashedLine()
                writeLine("Thank You - Get Well Soon!", center = true)
                outputStream.write(lf)
                outputStream.write(lf)
                outputStream.write(lf)
                outputStream.flush()

                mainHandler.post { onSuccess() }
            } catch (e: SecurityException) {
                mainHandler.post { onError("Bluetooth permission denied. Please allow Nearby Devices permission.") }
            } catch (e: Exception) {
                mainHandler.post { onError(e.localizedMessage ?: "Bluetooth printer connection failed. Make sure the printer is ON and nearby.") }
            } finally {
                try { outputStream?.close() } catch (_: Exception) {}
                try { socket?.close() } catch (_: Exception) {}
            }
        }.start()
    }
}
