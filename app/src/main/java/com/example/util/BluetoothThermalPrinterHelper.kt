package com.example.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
import java.io.OutputStream
import java.util.UUID

object BluetoothThermalPrinterHelper {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): List<BluetoothDevice> {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return emptyList()
        return adapter.bondedDevices?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    fun printViaBluetooth(
        device: BluetoothDevice,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
        is58mm: Boolean,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {},
    ) {
        Thread {
            var socket: BluetoothSocket? = null
            var outputStream: OutputStream? = null
            try {
                val adapter = BluetoothAdapter.getDefaultAdapter()
                adapter?.cancelDiscovery()

                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                outputStream = socket.outputStream

                // ESC/POS Command bytes
                val ESC_INIT = byteArrayOf(0x1B, 0x40)
                val ESC_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
                val ESC_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
                val ESC_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
                val ESC_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
                val LF = byteArrayOf(0x0A)

                outputStream.write(ESC_INIT)

                fun writeLine(text: String, bold: Boolean = false, center: Boolean = false) {
                    if (center) outputStream.write(ESC_ALIGN_CENTER) else outputStream.write(ESC_ALIGN_LEFT)
                    if (bold) outputStream.write(ESC_BOLD_ON) else outputStream.write(ESC_BOLD_OFF)
                    outputStream.write((text + "\n").toByteArray(Charsets.UTF_8))
                }

                fun writeDashedLine() {
                    outputStream.write(ESC_ALIGN_LEFT)
                    outputStream.write(ESC_BOLD_OFF)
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
                    writeLine("Vitals: BP: ${record.bloodPressure.ifBlank { "—" }} | Wt: ${record.weight.ifBlank { "—" }}")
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
                        val details = listOf(m.doseFrequency, m.timingInstructions, m.duration).filter { it.isNotBlank() }.joinToString(" • ")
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
                writeLine("Thank You • Get Well Soon!", center = true)
                outputStream.write(LF)
                outputStream.write(LF)
                outputStream.write(LF)
                outputStream.flush()

                onSuccess()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Bluetooth printing failed.")
            } finally {
                try { outputStream?.close() } catch (_: Exception) {}
                try { socket?.close() } catch (_: Exception) {}
            }
        }.start()
    }
}
