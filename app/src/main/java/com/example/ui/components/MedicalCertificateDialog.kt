package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.ClinicProfile
import com.example.util.RxPrintHelper

@Composable
fun MedicalCertificateDialog(
    isOpen: Boolean,
    clinicProfile: ClinicProfile,
    onDismiss: () -> Unit,
    onPrintError: (String) -> Unit,
) {
    if (!isOpen) return

    val context = LocalContext.current
    var patientName by remember { mutableStateOf("") }
    var ageGender by remember { mutableStateOf("30 Years, Male") }
    var fromDate by remember { mutableStateOf(RxPrintHelper.todayIso()) }
    var toDate by remember { mutableStateOf(RxPrintHelper.todayIso()) }
    var diagnosis by remember { mutableStateOf("Acute Viral Illness / Debility") }
    var fitDate by remember { mutableStateOf(RxPrintHelper.todayIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📋 Medical Certificate Generator") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = patientName,
                    onValueChange = { patientName = it },
                    label = { Text("Patient Full Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = ageGender,
                    onValueChange = { ageGender = it },
                    label = { Text("Age & Gender") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = diagnosis,
                    onValueChange = { diagnosis = it },
                    label = { Text("Diagnosis / Illness") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = fromDate,
                    onValueChange = { fromDate = it },
                    label = { Text("Rest From (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = toDate,
                    onValueChange = { toDate = it },
                    label = { Text("Rest To (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = fitDate,
                    onValueChange = { fitDate = it },
                    label = { Text("Fit to Resume Date (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (patientName.isNotBlank()) {
                        onDismiss()
                        RxPrintHelper.printMedicalCertificate(
                            context = context,
                            clinic = clinicProfile,
                            patientName = patientName,
                            ageGender = ageGender,
                            fromDate = fromDate,
                            toDate = toDate,
                            diagnosis = diagnosis,
                            fitDate = fitDate,
                            onError = onPrintError,
                        )
                    }
                },
                enabled = patientName.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Print / Save Certificate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
