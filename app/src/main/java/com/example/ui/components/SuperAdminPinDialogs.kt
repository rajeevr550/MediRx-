package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.util.ClinicAuthManager
import kotlinx.coroutines.delay

private enum class SuperAdminPinMode {
    SETUP,
    LOGIN,
    CHANGE,
}

private const val SA_MAX_FAILED_ATTEMPTS = 5
private const val SA_LOCKOUT_DURATION_MS = 30_000L

/**
 * Dedicated 6-digit PIN gate protecting the Super Admin Panel separately
 * from the regular Doctor Login User ID + PIN.
 */
@Composable
fun SuperAdminPinGateDialog(
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val initialConfigured = remember { ClinicAuthManager.isSuperAdminPinConfigured(context) }

    var mode by remember {
        mutableStateOf(if (initialConfigured) SuperAdminPinMode.LOGIN else SuperAdminPinMode.SETUP)
    }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccessMessage by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutUntilMs by remember { mutableLongStateOf(0L) }
    var lockoutSecondsLeft by remember { mutableIntStateOf(0) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutUntilMs) {
        while (lockoutUntilMs > System.currentTimeMillis()) {
            val remainingMs = lockoutUntilMs - System.currentTimeMillis()
            lockoutSecondsLeft = ((remainingMs + 999L) / 1000L).toInt()
            delay(500L)
        }
        lockoutSecondsLeft = 0
    }

    fun registerFailure() {
        failedAttempts += 1
        isSuccessMessage = false
        if (failedAttempts >= SA_MAX_FAILED_ATTEMPTS) {
            failedAttempts = 0
            lockoutUntilMs = System.currentTimeMillis() + SA_LOCKOUT_DURATION_MS
            statusMessage = "Too many wrong Super Admin PIN attempts. Wait 30 seconds."
        } else {
            val left = SA_MAX_FAILED_ATTEMPTS - failedAttempts
            statusMessage = "Incorrect 6-digit Super Admin PIN. ($left attempts left)"
        }
    }

    fun submitSetup() {
        val cleanPin = pin.trim()
        val cleanConfirm = confirmPin.trim()
        when {
            !ClinicAuthManager.isValidSuperAdminPin(cleanPin) -> {
                isSuccessMessage = false
                statusMessage = "Super Admin PIN must be exactly 6 numeric digits."
            }
            cleanPin != cleanConfirm -> {
                isSuccessMessage = false
                statusMessage = "6-digit PIN and Confirm PIN do not match."
            }
            ClinicAuthManager.setupSuperAdminPin(context, cleanPin) -> {
                pin = ""
                confirmPin = ""
                statusMessage = null
                onUnlocked()
            }
            else -> {
                isSuccessMessage = false
                statusMessage = "Could not save Super Admin PIN. Please try again."
            }
        }
    }

    fun submitLogin() {
        if (lockoutSecondsLeft > 0) return
        val cleanPin = pin.trim()
        if (!ClinicAuthManager.isValidSuperAdminPin(cleanPin)) {
            isSuccessMessage = false
            statusMessage = "Please enter your 6-digit Super Admin PIN."
            return
        }
        if (ClinicAuthManager.verifySuperAdminPin(context, cleanPin)) {
            failedAttempts = 0
            pin = ""
            statusMessage = null
            onUnlocked()
        } else {
            pin = ""
            registerFailure()
        }
    }

    fun submitChange() {
        if (lockoutSecondsLeft > 0) return
        val cleanCur = currentPin.trim()
        val cleanNew = pin.trim()
        val cleanConfirm = confirmPin.trim()
        when {
            !ClinicAuthManager.verifySuperAdminPin(context, cleanCur) -> {
                currentPin = ""
                registerFailure()
            }
            !ClinicAuthManager.isValidSuperAdminPin(cleanNew) -> {
                isSuccessMessage = false
                statusMessage = "New Super Admin PIN must be exactly 6 numeric digits."
            }
            cleanNew != cleanConfirm -> {
                isSuccessMessage = false
                statusMessage = "New 6-digit PIN and Confirm PIN do not match."
            }
            ClinicAuthManager.changeSuperAdminPin(context, cleanCur, cleanNew) -> {
                failedAttempts = 0
                currentPin = ""
                pin = ""
                confirmPin = ""
                mode = SuperAdminPinMode.LOGIN
                isSuccessMessage = true
                statusMessage = "Super Admin 6-digit PIN updated! Enter your new PIN to unlock."
            }
            else -> {
                isSuccessMessage = false
                statusMessage = "Could not update Super Admin PIN."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        },
        title = {
            Text(
                text = when (mode) {
                    SuperAdminPinMode.SETUP -> "Set 6-Digit Super Admin PIN"
                    SuperAdminPinMode.LOGIN -> "Super Admin 6-Digit PIN"
                    SuperAdminPinMode.CHANGE -> "Change Super Admin PIN"
                },
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val activeMsg = if (lockoutSecondsLeft > 0) {
                    "Too many incorrect attempts. Try again in ${lockoutSecondsLeft}s."
                } else {
                    statusMessage
                }

                if (!activeMsg.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSuccessMessage && lockoutSecondsLeft == 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = activeMsg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSuccessMessage && lockoutSecondsLeft == 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("super_admin_pin_status"),
                        )
                    }
                }

                when (mode) {
                    SuperAdminPinMode.SETUP -> {
                        Text(
                            text = "Super Admin Panel kholne ke liye apna alag 6-digit numeric PIN set karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                            label = { Text("Create 6-Digit PIN") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showPin = !showPin }) {
                                    Icon(
                                        imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = stringResource(R.string.cd_toggle_pin_visibility),
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Next,
                            ),
                            supportingText = { Text("${pin.length} / 6 digits") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sa_setup_pin_input"),
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { confirmPin = it.filter(Char::isDigit).take(6) },
                            label = { Text("Confirm 6-Digit PIN") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitSetup() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sa_setup_confirm_pin_input"),
                        )
                    }

                    SuperAdminPinMode.LOGIN -> {
                        Text(
                            text = "Super Admin Panel unlock karne ke liye apna 6-digit PIN darj karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                            label = { Text("6-Digit Super Admin PIN") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showPin = !showPin }) {
                                    Icon(
                                        imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = stringResource(R.string.cd_toggle_pin_visibility),
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = lockoutSecondsLeft == 0,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitLogin() }),
                            supportingText = { Text("${pin.length} / 6 digits") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sa_login_pin_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    statusMessage = null
                                    currentPin = ""
                                    pin = ""
                                    confirmPin = ""
                                    mode = SuperAdminPinMode.CHANGE
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Change PIN")
                            }
                            TextButton(
                                onClick = { showResetConfirm = !showResetConfirm },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Reset PIN", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (showResetConfirm) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Clear only the Super Admin 6-digit PIN so you can set a new one? All clinic & patient data stays safe.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = {
                                                ClinicAuthManager.resetSuperAdminPin(context)
                                                showResetConfirm = false
                                                failedAttempts = 0
                                                lockoutUntilMs = 0L
                                                pin = ""
                                                confirmPin = ""
                                                isSuccessMessage = false
                                                statusMessage = "Super Admin PIN cleared. Set a new 6-digit PIN."
                                                mode = SuperAdminPinMode.SETUP
                                            },
                                            modifier = Modifier.testTag("sa_confirm_reset_pin_button"),
                                        ) {
                                            Text("Yes, Reset PIN", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(onClick = { showResetConfirm = false }) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SuperAdminPinMode.CHANGE -> {
                        OutlinedTextField(
                            value = currentPin,
                            onValueChange = { currentPin = it.filter(Char::isDigit).take(6) },
                            label = { Text("Current 6-Digit PIN") },
                            singleLine = true,
                            enabled = lockoutSecondsLeft == 0,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sa_change_current_pin_input"),
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                            label = { Text("New 6-Digit PIN") },
                            singleLine = true,
                            enabled = lockoutSecondsLeft == 0,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sa_change_new_pin_input"),
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { confirmPin = it.filter(Char::isDigit).take(6) },
                            label = { Text("Confirm New 6-Digit PIN") },
                            singleLine = true,
                            enabled = lockoutSecondsLeft == 0,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sa_change_confirm_pin_input"),
                        )
                        TextButton(
                            onClick = {
                                statusMessage = null
                                mode = SuperAdminPinMode.LOGIN
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("← Back to Unlock")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (mode) {
                        SuperAdminPinMode.SETUP -> submitSetup()
                        SuperAdminPinMode.LOGIN -> submitLogin()
                        SuperAdminPinMode.CHANGE -> submitChange()
                    }
                },
                enabled = lockoutSecondsLeft == 0,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sa_pin_submit_button"),
            ) {
                Text(
                    when (mode) {
                        SuperAdminPinMode.SETUP -> "Set 6-Digit PIN"
                        SuperAdminPinMode.LOGIN -> "Unlock Super Admin"
                        SuperAdminPinMode.CHANGE -> "Update 6-Digit PIN"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sa_pin_cancel_button"),
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

/**
 * Dialog opened inside Super Admin -> Security & Reset to change the 6-digit Super Admin PIN.
 */
@Composable
fun AdminChangeSuperAdminPinDialog(
    onDismiss: () -> Unit,
    onUpdated: (String) -> Unit,
) {
    val context = LocalContext.current
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Super Admin 6-Digit PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { currentPin = it.filter(Char::isDigit).take(6) },
                    label = { Text("Current 6-Digit Super Admin PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("admin_sa_current_pin"),
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(6) },
                    label = { Text("New 6-Digit Super Admin PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { Text("${newPin.length} / 6 digits") },
                    modifier = Modifier.fillMaxWidth().testTag("admin_sa_new_pin"),
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(6) },
                    label = { Text("Confirm New 6-Digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("admin_sa_confirm_pin"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !ClinicAuthManager.verifySuperAdminPin(context, currentPin) ->
                            errorText = "Current 6-digit Super Admin PIN is incorrect."
                        !ClinicAuthManager.isValidSuperAdminPin(newPin) ->
                            errorText = "New Super Admin PIN must be exactly 6 numeric digits."
                        newPin != confirmPin ->
                            errorText = "New 6-digit PIN and Confirm PIN do not match."
                        ClinicAuthManager.changeSuperAdminPin(context, currentPin, newPin) ->
                            onUpdated("Super Admin 6-digit PIN updated!")
                        else ->
                            errorText = "Could not update Super Admin PIN."
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_sa_save_pin_button"),
            ) {
                Text("Save 6-Digit PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
