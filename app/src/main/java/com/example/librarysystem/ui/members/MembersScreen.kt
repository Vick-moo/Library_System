package com.example.librarysystem.ui.members

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.MemberDetail
import com.example.librarysystem.data.MemberLoan
import com.example.librarysystem.data.MemberSummary
import com.example.librarysystem.ui.components.LibraryTopAppBar

@Composable
fun MembersContent(
    onOpenMember: (String) -> Unit,
    vm: MembersViewModel = viewModel()
) {
    // Activity-scoped ViewModel: re-enter must re-read the memberships.
    LaunchedEffect(Unit) {
        if (vm.state !is MembersUiState.Loading) vm.load()
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::onQueryChange,
            label = { Text("Search name, email or student number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )

        when (val s = vm.state) {
            is MembersUiState.Loading -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is MembersUiState.Error -> Box(
                Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) { Text(s.message, style = MaterialTheme.typography.bodyMedium) }

            is MembersUiState.Ready -> if (s.members.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No member matches that search.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(s.members, key = { it.accountId }) { member ->
                        MemberRow(member = member, onClick = { onOpenMember(member.accountId) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberRow(member: MemberSummary, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(member.fullName, size = 42)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                member.fullName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                member.studentNo?.let { "$it · ${member.email}" } ?: member.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StatusPill(member.status)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDetailScreen(
    accountId: String,
    onBack: () -> Unit,
    vm: MemberDetailViewModel = viewModel(key = "member-$accountId") {
        MemberDetailViewModel(accountId)
    }
) {
    val context = LocalContext.current
    var showAnonymise by remember { mutableStateOf(false) }
    var showPromote by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var tempPassword by remember { mutableStateOf("") }

    // Re-read the member on entry so status/loans/fines changed elsewhere are current.
    LaunchedEffect(Unit) {
        if (vm.state !is MemberDetailUiState.Loading) vm.load()
    }
    LaunchedEffect(vm.notice) {
        vm.notice?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.consumeNotice()
        }
    }

    Scaffold(
        topBar = { LibraryTopAppBar(title = "Membership", onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is MemberDetailUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is MemberDetailUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) { Text(s.message, style = MaterialTheme.typography.bodyMedium) }

            is MemberDetailUiState.Ready -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                IdentityCard(s.detail)

                if (vm.isSelf) {
                    Text(
                        "This is your own account. Status changes are disabled so you cannot lock yourself out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    StatusActions(
                        current = s.detail.summary.status,
                        busy = vm.busy,
                        onSet = { vm.setStatus(it) }
                    )

                    if (s.detail.summary.status == "expired") {
                        OutlinedButton(
                            onClick = { showAnonymise = true },
                            enabled = !vm.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Anonymise records", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    if (vm.isAdmin && s.detail.staffRole == null && s.detail.summary.studentNo != null) {
                        OutlinedButton(
                            onClick = { showPromote = true },
                            enabled = !vm.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Make librarian")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            tempPassword = "Temp" + (1000..9999).random()
                            showPassword = true
                        },
                        enabled = !vm.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Set temporary password")
                    }
                }

                if (s.detail.unpaidFines > 0.0) {
                    Text(
                        "Unpaid fines: RM %.2f".format(s.detail.unpaidFines),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                SectionLabel("Borrowing history")
                if (s.detail.loans.isEmpty()) {
                    Text(
                        "No borrowing records.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    s.detail.loans.forEach { loan -> LoanRow(loan) }
                }
            }
        }
    }

    if (showAnonymise) {
        val ready = vm.state as? MemberDetailUiState.Ready
        AlertDialog(
            onDismissRequest = { if (!vm.busy) showAnonymise = false },
            title = { Text("Anonymise this member?") },
            text = {
                Text(
                    buildString {
                        append("The name, phone, email and login are removed permanently. ")
                        append("Borrowing records stay, under the student number, so reports are unaffected.")
                        ready?.detail?.summary?.studentNo?.let {
                            append("\n\nStudent number kept: ")
                            append(it)
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAnonymise = false
                        vm.anonymise { onBack() }
                    },
                    enabled = !vm.busy
                ) { Text("Anonymise", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showAnonymise = false }, enabled = !vm.busy) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPromote) {
        AlertDialog(
            onDismissRequest = { if (!vm.busy) showPromote = false },
            title = { Text("Make librarian?") },
            text = {
                Text(
                    "This adds a staff row with the librarian role. The student role is kept, " +
                        "so the account can switch between the student app and the staff panel."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPromote = false
                        vm.promote()
                    },
                    enabled = !vm.busy
                ) { Text("Promote") }
            },
            dismissButton = {
                TextButton(onClick = { showPromote = false }, enabled = !vm.busy) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPassword) {
        var pw by remember(tempPassword) { mutableStateOf(tempPassword) }
        AlertDialog(
            onDismissRequest = { if (!vm.busy) showPassword = false },
            title = { Text("Temporary password") },
            text = {
                Column {
                    Text(
                        "Read this to the student at the counter. They log in with it, then " +
                            "change it from Settings."
                    )
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { if (it.length <= 30) pw = it },
                        label = { Text("Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text(
                        "At least 8 characters, with letters and numbers.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.setPassword(pw) { showPassword = false } },
                    enabled = !vm.busy && pw.length >= 8
                ) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showPassword = false }, enabled = !vm.busy) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun IdentityCard(detail: MemberDetail) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(detail.summary.fullName, size = 56)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    detail.summary.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    detail.summary.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                detail.summary.studentNo?.let {
                    Text(
                        "Student $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                detail.phone?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                StatusPill(detail.summary.status)
                detail.staffRole?.let {
                    Text(
                        "Staff · ${it.replaceFirstChar { c -> c.uppercase() }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusActions(current: String, busy: Boolean, onSet: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Membership status")
        when (current) {
            "pending" -> {
                Button(
                    onClick = { onSet("active") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Approve membership") }
                OutlinedButton(
                    onClick = { onSet("suspended") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Reject and suspend") }
            }

            "active" -> {
                OutlinedButton(
                    onClick = { onSet("suspended") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Suspend") }
                OutlinedButton(
                    onClick = { onSet("expired") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Mark as expired") }
            }

            "suspended" -> {
                Button(
                    onClick = { onSet("active") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Reactivate") }
                OutlinedButton(
                    onClick = { onSet("expired") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Mark as expired") }
            }

            else -> {
                Button(
                    onClick = { onSet("active") },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Reactivate") }
            }
        }
    }
}

@Composable
private fun LoanRow(loan: MemberLoan) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(
                loan.bookTitle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                buildString {
                    append(loan.borrowDate ?: "—")
                    append(" → ")
                    append(loan.returnDate ?: loan.dueDate ?: "—")
                    if (loan.returnDate == null) append(" (on loan)")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                loan.status,
                style = MaterialTheme.typography.labelSmall,
                color = if (loan.status == "overdue") {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun StatusPill(status: String) {
    val active = status == "active"
    val danger = status == "suspended" || status == "expired"
    Surface(
        shape = RoundedCornerShape(50),
        color = when {
            active -> MaterialTheme.colorScheme.primaryContainer
            danger -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        }
    ) {
        Text(
            status.replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelSmall,
            color = when {
                active -> MaterialTheme.colorScheme.onPrimaryContainer
                danger -> MaterialTheme.colorScheme.onErrorContainer
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun Avatar(name: String, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials(name),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}

private fun initials(name: String): String {
    val parts = name.split(" ", ".", "_", "-").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.isNotEmpty() -> parts[0].take(2).uppercase()
        else -> "?"
    }
}
