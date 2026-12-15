package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.cloud.CloudSeatSessionState
import com.example.ui.components.CloudSignInCard
import com.example.util.AdminMasterStore
import com.example.util.ClinicAuthManager
import kotlinx.coroutines.delay

private enum class AuthUiMode {
    SETUP,
    LOGIN,
    CHANGE_PIN,
}

private const val MAX_FAILED_ATTEMPTS = 5
private const val LOCKOUT_DURATION_MS = 30_000L

@Composable
fun ClinicLoginScreen(
    clinicName: String,
    onAuthenticated: () -> Unit,
    cloudSession: CloudSeatSessionState = CloudSeatSessionState.SignedOut,
    signedInEmail: String? = null,
    onNotify: (String) -> Unit = {},
) {
    val context = LocalContext.current
    LaunchedEffect(context) { AdminMasterStore.ensureInitialized(context) }
    val appBranding by AdminMasterStore.appBranding.collectAsStateWithLifecycle()
    val brandLogoBitmap = remember(appBranding.logoBase64) {
        AdminMasterStore.decodeLogoBitmap(appBranding.logoBase64)
    }
    val initialConfigured = remember { ClinicAuthManager.isConfigured(context) }

    var mode by remember {
        mutableStateOf(if (initialConfigured) AuthUiMode.LOGIN else AuthUiMode.SETUP)
    }

    // Login / Setup fields
    var userId by remember {
        mutableStateOf(if (initialConfigured) ClinicAuthManager.getSavedUserId(context) else "")
    }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }

    // Change PIN fields
    var currentUserId by remember { mutableStateOf(ClinicAuthManager.getSavedUserId(context)) }
    var currentPin by remember { mutableStateOf("") }
    var newUserId by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmNewPin by remember { mutableStateOf("") }

    // Feedback & Brute-force cooldown state
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccessMessage by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutUntilMs by remember { mutableLongStateOf(0L) }
    var lockoutSecondsLeft by remember { mutableIntStateOf(0) }
    var showResetDialog by remember { mutableStateOf(false) }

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
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            failedAttempts = 0
            lockoutUntilMs = System.currentTimeMillis() + LOCKOUT_DURATION_MS
            statusMessage = "Too many incorrect attempts. Please wait 30 seconds."
        } else {
            val remaining = MAX_FAILED_ATTEMPTS - failedAttempts
            statusMessage = "Invalid User ID or PIN. ($remaining attempts remaining)"
        }
    }

    fun attemptSetup() {
        val cleanId = userId.trim()
        val cleanPin = pin.trim()
        val cleanConfirm = confirmPin.trim()

        when {
            !ClinicAuthManager.isValidUserId(cleanId) -> {
                isSuccessMessage = false
                statusMessage = "User ID must be 3–32 characters (letters, numbers, ., _, @, -)."
            }
            !ClinicAuthManager.isValidPin(cleanPin) -> {
                isSuccessMessage = false
                statusMessage = "PIN must be 4 to 6 numeric digits."
            }
            cleanPin != cleanConfirm -> {
                isSuccessMessage = false
                statusMessage = "PIN and Confirm PIN do not match."
            }
            else -> {
                if (ClinicAuthManager.setupCredentials(context, cleanId, cleanPin)) {
                    pin = ""
                    confirmPin = ""
                    statusMessage = null
                    onAuthenticated()
                } else {
                    isSuccessMessage = false
                    statusMessage = "Unable to save credentials. Please try again."
                }
            }
        }
    }

    fun attemptLogin() {
        if (lockoutSecondsLeft > 0) return
        val cleanId = userId.trim()
        val cleanPin = pin.trim()

        if (ClinicAuthManager.verifyCredentials(context, cleanId, cleanPin)) {
            failedAttempts = 0
            pin = ""
            statusMessage = null
            onAuthenticated()
        } else {
            pin = ""
            registerFailure()
        }
    }

    fun attemptChangeCredentials() {
        if (lockoutSecondsLeft > 0) return
        val cleanCurId = currentUserId.trim()
        val cleanCurPin = currentPin.trim()
        val cleanNewId = newUserId.trim()
        val cleanNewPin = newPin.trim()
        val cleanConfirmNewPin = confirmNewPin.trim()

        when {
            !ClinicAuthManager.verifyCredentials(context, cleanCurId, cleanCurPin) -> {
                currentPin = ""
                registerFailure()
            }
            !ClinicAuthManager.isValidUserId(cleanNewId) -> {
                isSuccessMessage = false
                statusMessage = "New User ID must be 3–32 valid characters."
            }
            !ClinicAuthManager.isValidPin(cleanNewPin) -> {
                isSuccessMessage = false
                statusMessage = "New PIN must be 4 to 6 numeric digits."
            }
            cleanNewPin != cleanConfirmNewPin -> {
                isSuccessMessage = false
                statusMessage = "New PIN and Confirm PIN do not match."
            }
            else -> {
                if (ClinicAuthManager.changeCredentials(context, cleanCurId, cleanCurPin, cleanNewId, cleanNewPin)) {
                    failedAttempts = 0
                    userId = cleanNewId
                    currentPin = ""
                    newPin = ""
                    confirmNewPin = ""
                    mode = AuthUiMode.LOGIN
                    isSuccessMessage = true
                    statusMessage = "User ID & PIN updated. Please log in with your new credentials."
                } else {
                    isSuccessMessage = false
                    statusMessage = "Could not update credentials."
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Brand Header Card (reflects Super Admin custom App Logo & Name)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (brandLogoBitmap != null) {
                        Image(
                            bitmap = brandLogoBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(20.dp)),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = stringResource(R.string.cd_clinic_lock_icon),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = appBranding.appName.ifBlank { clinicName.ifBlank { stringResource(R.string.app_name) } },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (clinicName.isNotBlank() && !clinicName.equals(appBranding.appName, ignoreCase = true)) {
                    "$clinicName · ${stringResource(R.string.login_portal_subtitle)}"
                } else {
                    stringResource(R.string.login_portal_subtitle)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val activeAlert = if (lockoutSecondsLeft > 0) {
                        "Too many incorrect attempts. Try again in ${lockoutSecondsLeft}s."
                    } else {
                        statusMessage
                    }

                    if (!activeAlert.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSuccessMessage && lockoutSecondsLeft == 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = activeAlert,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSuccessMessage && lockoutSecondsLeft == 0) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("auth_status_message"),
                            )
                        }
                    }

                    when (mode) {
                        AuthUiMode.SETUP -> {
                            Text(
                                text = stringResource(R.string.login_first_time_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.login_first_time_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            OutlinedTextField(
                                value = userId,
                                onValueChange = { userId = it.take(32) },
                                label = { Text(stringResource(R.string.login_create_user_id_label)) },
                                placeholder = { Text("e.g. dr.sharma") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_user_id_input"),
                            )

                            OutlinedTextField(
                                value = pin,
                                onValueChange = { value ->
                                    pin = value.filter { it.isDigit() }.take(6)
                                },
                                label = { Text(stringResource(R.string.login_create_pin_label)) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPin = !showPin },
                                        modifier = Modifier.testTag("toggle_pin_visibility"),
                                    ) {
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_pin_input"),
                            )

                            OutlinedTextField(
                                value = confirmPin,
                                onValueChange = { value ->
                                    confirmPin = value.filter { it.isDigit() }.take(6)
                                },
                                label = { Text(stringResource(R.string.login_confirm_pin_label)) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                singleLine = true,
                                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { attemptSetup() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_confirm_pin_input"),
                            )

                            Button(
                                onClick = { attemptSetup() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("setup_submit_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.login_setup_submit),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            androidx.compose.material3.OutlinedButton(
                                onClick = onAuthenticated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("skip_setup_login_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = "Direct Enter App (Bina Login)",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        AuthUiMode.LOGIN -> {
                            Text(
                                text = stringResource(R.string.login_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            OutlinedTextField(
                                value = userId,
                                onValueChange = { userId = it.take(32) },
                                label = { Text(stringResource(R.string.login_user_id_label)) },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                enabled = lockoutSecondsLeft == 0,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_user_id_input"),
                            )

                            OutlinedTextField(
                                value = pin,
                                onValueChange = { value ->
                                    pin = value.filter { it.isDigit() }.take(6)
                                },
                                label = { Text(stringResource(R.string.login_pin_label)) },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPin = !showPin },
                                        modifier = Modifier.testTag("login_toggle_pin_visibility"),
                                    ) {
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
                                keyboardActions = KeyboardActions(onDone = { attemptLogin() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_pin_input"),
                            )

                            Button(
                                onClick = { attemptLogin() },
                                enabled = lockoutSecondsLeft == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("login_submit_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.login_submit_button),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = {
                                        statusMessage = null
                                        currentUserId = ClinicAuthManager.getSavedUserId(context)
                                        currentPin = ""
                                        newUserId = currentUserId
                                        newPin = ""
                                        confirmNewPin = ""
                                        mode = AuthUiMode.CHANGE_PIN
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_change_pin_button"),
                                ) {
                                    Text(stringResource(R.string.login_change_credentials))
                                }

                                TextButton(
                                    onClick = { showResetDialog = true },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_reset_lock_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.login_reset_lock),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        AuthUiMode.CHANGE_PIN -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.login_change_credentials),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                TextButton(
                                    onClick = {
                                        statusMessage = null
                                        mode = AuthUiMode.LOGIN
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("back_to_login_button"),
                                ) {
                                    Text(stringResource(R.string.login_back_to_login))
                                }
                            }

                            OutlinedTextField(
                                value = currentUserId,
                                onValueChange = { currentUserId = it.take(32) },
                                label = { Text(stringResource(R.string.login_current_user_id_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("change_current_user_id_input"),
                            )

                            OutlinedTextField(
                                value = currentPin,
                                onValueChange = { value -> currentPin = value.filter { it.isDigit() }.take(6) },
                                label = { Text(stringResource(R.string.login_current_pin_label)) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("change_current_pin_input"),
                            )

                            OutlinedTextField(
                                value = newUserId,
                                onValueChange = { newUserId = it.take(32) },
                                label = { Text(stringResource(R.string.login_new_user_id_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("change_new_user_id_input"),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = newPin,
                                    onValueChange = { value -> newPin = value.filter { it.isDigit() }.take(6) },
                                    label = { Text(stringResource(R.string.login_new_pin_label)) },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("change_new_pin_input"),
                                )
                                OutlinedTextField(
                                    value = confirmNewPin,
                                    onValueChange = { value -> confirmNewPin = value.filter { it.isDigit() }.take(6) },
                                    label = { Text(stringResource(R.string.login_confirm_pin_label)) },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("change_confirm_pin_input"),
                                )
                            }

                            Button(
                                onClick = { attemptChangeCredentials() },
                                enabled = lockoutSecondsLeft == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("change_pin_submit_button"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.login_update_credentials),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.login_security_footnote),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            CloudSignInCard(
                cloudSession = cloudSession,
                signedInEmail = signedInEmail,
                onNotify = onNotify,
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.login_reset_confirm_title)) },
            text = { Text(stringResource(R.string.login_reset_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ClinicAuthManager.resetCredentials(context)
                        showResetDialog = false
                        failedAttempts = 0
                        lockoutUntilMs = 0L
                        userId = ""
                        pin = ""
                        confirmPin = ""
                        isSuccessMessage = false
                        statusMessage = "Local lock cleared. Please set a new User ID & PIN."
                        mode = AuthUiMode.SETUP
                    },
                    modifier = Modifier.testTag("confirm_reset_lock_button"),
                ) {
                    Text(
                        text = stringResource(R.string.login_reset_confirm_yes),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.testTag("cancel_reset_lock_button"),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
