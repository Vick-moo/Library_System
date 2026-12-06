package com.example.librarysystem.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.librarysystem.ui.components.LibraryTopAppBar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    vm: AuthViewModel,
    onLoggedIn: () -> Unit,
    onGoRegister: () -> Unit,
    onGuest: () -> Unit,
    onBack: () -> Unit
) {
    var showReset by remember { mutableStateOf(false) }
    var resetMode by remember { mutableStateOf(0) }
    var resetEmail by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var emailStep by remember { mutableStateOf(0) }
    var resetStudentNo by remember { mutableStateOf("") }
    var resetDob by remember { mutableStateOf("") }
    var resetPassword by remember { mutableStateOf("") }
    var resetConfirm by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.clearInputs() }
    Scaffold(topBar = {
        LibraryTopAppBar(title = "Login", onBack = onBack)
    }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Welcome back", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            ScrollOnFocusField(
                value = vm.email,
                onValueChange = vm::updateEmail,
                label = "School email"
            )
            ScrollOnFocusField(
                value = vm.password,
                onValueChange = vm::updatePassword,
                label = "Password",
                isPassword = true
            )
            TextButton(
                onClick = { showReset = true },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Forgot password?")
            }
            vm.info?.let { Text(it) }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { vm.login(onLoggedIn) },
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (vm.loading) CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = Color.White
                ) else Text("Login")
            }
            TextButton(onClick = onGoRegister, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("No account? Register")
            }
            TextButton(onClick = onGuest, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Continue as guest")
            }
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = {
                if (!vm.loading) {
                    if (resetMode == 0 && emailStep == 2) vm.cancelRecovery()
                    showReset = false
                    emailStep = 0
                }
            },
            title = { Text("Reset password") },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = resetMode == 0,
                            onClick = {
                                resetMode = 0
                                emailStep = 0
                            },
                            label = { Text("Email code") }
                        )
                        FilterChip(
                            selected = resetMode == 1,
                            onClick = { resetMode = 1 },
                            label = { Text("Student ID") }
                        )
                    }

                    if (resetMode == 0) {
                        when (emailStep) {
                            0 -> {
                                Text(
                                    "Enter your school email. We will send a 6-digit code.",
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                OutlinedTextField(
                                    value = resetEmail,
                                    onValueChange = { resetEmail = it },
                                    label = { Text("School email") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                )
                            }

                            1 -> {
                                Text(
                                    "We sent a 6-digit code to $resetEmail. Enter it to continue.",
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                OutlinedTextField(
                                    value = resetCode,
                                    onValueChange = {
                                        if (it.length <= 6) resetCode = it.filter { c -> c.isDigit() }
                                    },
                                    label = { Text("6-digit code") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                )
                            }

                            else -> {
                                Text(
                                    "Code verified. Choose a new password.",
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                OutlinedTextField(
                                    value = resetPassword,
                                    onValueChange = { resetPassword = it },
                                    label = { Text("New password") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    supportingText = { Text("8+ characters, with letters and numbers") },
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                )
                                OutlinedTextField(
                                    value = resetConfirm,
                                    onValueChange = { resetConfirm = it },
                                    label = { Text("Confirm password") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        Text(
                            "Enter your student number and date of birth, then choose a new password.",
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        OutlinedTextField(
                            value = resetStudentNo,
                            onValueChange = { resetStudentNo = it },
                            label = { Text("Student number") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        OutlinedTextField(
                            value = resetDob,
                            onValueChange = { if (it.length <= 10) resetDob = it },
                            label = { Text("Date of birth (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = resetPassword,
                            onValueChange = { resetPassword = it },
                            label = { Text("New password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            supportingText = { Text("8+ characters, with letters and numbers") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = resetConfirm,
                            onValueChange = { resetConfirm = it },
                            label = { Text("Confirm password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (resetConfirm.isNotBlank() && resetPassword != resetConfirm) {
                        Text(
                            "Passwords do not match",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    vm.error?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                if (resetMode == 0 && emailStep == 0) {
                    TextButton(
                        onClick = { vm.requestRecovery(resetEmail) { emailStep = 1 } },
                        enabled = !vm.loading && resetEmail.isNotBlank()
                    ) { Text("Send code") }
                } else if (resetMode == 0 && emailStep == 1) {
                    TextButton(
                        onClick = {
                            vm.verifyRecoveryCode(resetEmail, resetCode) { emailStep = 2 }
                        },
                        enabled = !vm.loading && resetCode.length == 6
                    ) { Text("Verify code") }
                } else if (resetMode == 0) {
                    TextButton(
                        onClick = {
                            vm.finishRecovery(resetPassword) {
                                showReset = false
                                emailStep = 0
                                resetCode = ""
                                resetPassword = ""
                                resetConfirm = ""
                            }
                        },
                        enabled = !vm.loading &&
                            resetPassword == resetConfirm &&
                            resetPassword.length >= 8
                    ) { Text("Set password") }
                } else {
                    TextButton(
                        onClick = {
                            vm.resetPasswordWithDob(resetStudentNo, resetDob, resetPassword) {
                                showReset = false
                                resetPassword = ""
                                resetConfirm = ""
                            }
                        },
                        enabled = !vm.loading &&
                            resetStudentNo.isNotBlank() &&
                            resetDob.isNotBlank() &&
                            resetPassword == resetConfirm &&
                            resetPassword.length >= 8
                    ) { Text("Set password") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (resetMode == 0 && emailStep == 2) vm.cancelRecovery()
                        showReset = false
                        emailStep = 0
                    },
                    enabled = !vm.loading
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    vm: AuthViewModel,
    onVerify: () -> Unit,
    onBackToLogin: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { vm.clearInputs() }
    Scaffold(topBar = {
        LibraryTopAppBar(title = "Register", onBack = onBack)
    }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Create your account", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Text("Use your school email on the whitelist.",
                style = MaterialTheme.typography.bodyMedium)
            ScrollOnFocusField(
                value = vm.email,
                onValueChange = vm::updateEmail,
                label = "School email"
            )
            ScrollOnFocusField(
                value = vm.password,
                onValueChange = vm::updatePassword,
                label = "Password",
                isPassword = true
            )
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            vm.info?.let { Text(it) }
            Button(
                onClick = { vm.register(onVerify) },
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (vm.loading) CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = Color.White
                ) else Text("Send code")
            }
            TextButton(onClick = onBackToLogin, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Already have an account? Login")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyScreen(
    vm: AuthViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { vm.clearVerifyInput() }
    Scaffold(topBar = {
        LibraryTopAppBar(title = "Verify email", onBack = onBack)
    }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Enter the 6-digit code", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            Text("Sent to ${vm.pendingEmail ?: vm.email}. Check spam folder too.",
                style = MaterialTheme.typography.bodyMedium)
            ScrollOnFocusField(
                value = vm.code,
                onValueChange = vm::updateCode,
                label = "6-digit code",
                keyboardType = KeyboardType.Number
            )
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            vm.info?.let { Text(it) }
            Button(
                onClick = { vm.verify(onDone) },
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (vm.loading) CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = Color.White
                ) else Text("Verify")
            }
            TextButton(
                onClick = vm::resend,
                enabled = !vm.loading && vm.codeSent,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Resend code")
            }
        }
    }
}

@Composable
private fun ScrollOnFocusField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth().bringIntoViewRequester(requester)) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                scope.launch { requester.bringIntoView() }
            },
            label = { Text(label) },
            singleLine = true,
            visualTransformation =
                if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        scope.launch {
                            requester.bringIntoView()
                            // The keyboard animates in after focus; nudge again once it settled.
                            kotlinx.coroutines.delay(350)
                            requester.bringIntoView()
                        }
                    }
                }
        )
    }
}
