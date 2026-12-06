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
    var showNewPassword by remember { mutableStateOf(false) }
    var showDobReset by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var resetPassword by remember { mutableStateOf("") }
    var resetConfirm by remember { mutableStateOf("") }
    var resetStudentNo by remember { mutableStateOf("") }
    var resetDob by remember { mutableStateOf("") }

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
            onDismissRequest = { if (!vm.loading) showReset = false },
            title = { Text("Reset password") },
            text = {
                Column {
                    Text(
                        "Enter your school email, send the code, then enter the 6-digit code you receive."
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("School email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { vm.requestRecovery(resetEmail) },
                            enabled = !vm.loading && resetEmail.isNotBlank()
                        ) { Text("Send code") }
                    }
                    OutlinedTextField(
                        value = resetCode,
                        onValueChange = {
                            if (it.length <= 6) resetCode = it.filter { c -> c.isDigit() }
                        },
                        label = { Text("6-digit code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    vm.info?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    vm.error?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    TextButton(
                        onClick = {
                            showReset = false
                            showDobReset = true
                        }
                    ) {
                        Text("No access to your email? Use student number")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.verifyRecoveryCode(resetEmail, resetCode) {
                            showReset = false
                            showNewPassword = true
                        }
                    },
                    enabled = !vm.loading && resetEmail.isNotBlank() && resetCode.length == 6
                ) { Text("Verify") }
            },
            dismissButton = {
                TextButton(onClick = { showReset = false }, enabled = !vm.loading) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNewPassword) {
        AlertDialog(
            onDismissRequest = {
                if (!vm.loading) {
                    vm.cancelRecovery()
                    showNewPassword = false
                }
            },
            title = { Text("Set a new password") },
            text = {
                Column {
                    Text("Code verified. Enter your new password.")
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
                        label = { Text("Confirm new password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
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
                TextButton(
                    onClick = {
                        vm.finishRecovery(resetPassword) {
                            showNewPassword = false
                            resetEmail = ""
                            resetCode = ""
                            resetPassword = ""
                            resetConfirm = ""
                        }
                    },
                    enabled = !vm.loading &&
                        resetPassword == resetConfirm &&
                        resetPassword.length >= 8
                ) { Text("Save password") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vm.cancelRecovery()
                        showNewPassword = false
                    },
                    enabled = !vm.loading
                ) { Text("Cancel") }
            }
        )
    }

    if (showDobReset) {
        AlertDialog(
            onDismissRequest = { if (!vm.loading) showDobReset = false },
            title = { Text("Reset with student number") },
            text = {
                Column {
                    Text(
                        "Enter your student number and date of birth, then choose a new password."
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
                TextButton(
                    onClick = {
                        vm.resetPasswordWithDob(resetStudentNo, resetDob, resetPassword) {
                            showDobReset = false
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
            },
            dismissButton = {
                TextButton(onClick = { showDobReset = false }, enabled = !vm.loading) {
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
