package com.example.librarysystem.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.ui.components.LibraryTopAppBar
import com.example.librarysystem.ui.components.PasswordField

/**
 * Settings â€” contact details only.
 *
 * The name and student number are shown from the school record. A student can
 * correct their phone here; anything else has to go through the library counter,
 * which keeps the roster and the account from drifting apart.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    vm: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(vm.notice) {
        vm.notice?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    // The ViewModel is activity-scoped, so re-read the profile on every entry;
    // the cache would otherwise keep the old phone (and another account's data).
    LaunchedEffect(Unit) {
        if (vm.state !is SettingsUiState.Loading) vm.load()
    }

    Scaffold(
        topBar = { LibraryTopAppBar(title = "Settings", onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is SettingsUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is SettingsUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text(s.message, style = MaterialTheme.typography.bodyMedium) }

            is SettingsUiState.Ready -> EditContactForm(
                state = s,
                saving = vm.saving,
                onSave = { phone ->
                    vm.save(phone) {
                        Toast.makeText(context, "Details saved.", Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                },
                onChangePassword = { pw, done -> vm.changePassword(pw) { done() } },
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        }
    }
}

@Composable
private fun EditContactForm(
    state: SettingsUiState.Ready,
    saving: Boolean,
    onSave: (String) -> Unit,
    onChangePassword: (String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var phone by remember(state.email, state.phone) { mutableStateOf(state.phone) }
    var showPassword by remember { mutableStateOf(false) }
    val changed = phone.trim() != state.phone.trim()

    Column(
        modifier = modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        initials(state.fullName, state.email),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    state.fullName.takeIf { it.isNotBlank() } ?: "Your name",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    state.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            "SCHOOL RECORD",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )

        OutlinedTextField(
            value = state.fullName,
            onValueChange = {},
            enabled = false,
            label = { Text("Full name") },
            modifier = Modifier.fillMaxWidth()
        )

        state.studentNo?.let {
            OutlinedTextField(
                value = it,
                onValueChange = {},
                enabled = false,
                label = { Text("Student number") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = state.email,
            onValueChange = {},
            enabled = false,
            label = { Text("School email") },
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            "These come from the school's student record. If any of them is wrong, " +
                "ask the library counter to correct it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            "CONTACT",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { if (it.length <= 20) phone = it },
            label = { Text("Phone number") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            supportingText = { Text("Used only for library notices.") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onSave(phone) },
            enabled = changed && !saving,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (saving) "Savingâ€¦" else "Save changes")
        }

        OutlinedButton(
            onClick = { showPassword = true },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Change password")
        }
    }

    if (showPassword) {
        ChangePasswordDialog(
            busy = saving,
            onDismiss = { showPassword = false },
            onConfirm = { pw -> onChangePassword(pw) { showPassword = false } }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pw by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val ok = pw.length >= 8 && pw == confirm

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Change password") },
        text = {
            Column {
                PasswordField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = "New password",
                    supportingText = "8+ characters, with letters and numbers",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                PasswordField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = "Confirm password",
                    modifier = Modifier.fillMaxWidth()
                )
                if (confirm.isNotBlank() && pw != confirm) {
                    Text(
                        "Passwords do not match",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pw) }, enabled = ok && !busy) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}

private fun initials(name: String?, email: String): String {
    val source = name?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
    val parts = source.split(" ", ".", "_", "-").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.isNotEmpty() -> parts[0].take(2).uppercase()
        else -> "?"
    }
}

