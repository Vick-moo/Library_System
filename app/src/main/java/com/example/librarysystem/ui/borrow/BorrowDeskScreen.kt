package com.example.librarysystem.ui.borrow

import androidx.compose.runtime.setValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.getValue

import androidx.compose.material.icons.Icons

import com.example.librarysystem.ui.components.ScanIconButton
import com.example.librarysystem.ui.components.QrScannerDialog

import androidx.compose.material3.IconButton

import androidx.compose.material.icons.filled.QrCodeScanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.model.ActiveLoan
import com.example.librarysystem.data.model.AvailableCopy
import com.example.librarysystem.data.model.DamageCopy
import com.example.librarysystem.data.model.DamageReport
import com.example.librarysystem.data.model.FineRow
import com.example.librarysystem.ui.components.LabeledField
import com.example.librarysystem.ui.components.LibraryTopAppBar
import com.example.librarysystem.ui.damage.DamageTab
import com.example.librarysystem.ui.fines.FineTab
import android.content.res.Configuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowDeskScreen(
    onCreateDamage: () -> Unit,
    onEditDamageReport: (DamageReport) -> Unit,
    flashNotice: String? = null,
    onFlashConsumed: () -> Unit = {},
    vm: BorrowDeskViewModel = viewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm.snackbar) {
        vm.snackbar?.let { message ->
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
            vm.consumeSnackbar()
        }
    }

    LaunchedEffect(flashNotice) {
        if (!flashNotice.isNullOrBlank()) {
            vm.showMessage(flashNotice)
            onFlashConsumed()
        }
    }

    // Activity-scoped ViewModel: refresh loans/counters when the desk is re-entered.
    LaunchedEffect(Unit) { vm.onEnterDesk() }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Scaffold(
        topBar = {
            if (!landscape) LibraryTopAppBar(title = "Borrow desk")
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = vm.tab) {
                Tab(
                    selected = vm.tab == 0,
                    onClick = { vm.selectTab(0) },
                    text = { Text("Borrow") }
                )
                Tab(
                    selected = vm.tab == 1,
                    onClick = { vm.selectTab(1) },
                    text = { Text("Return") }
                )
                Tab(
                    selected = vm.tab == 2,
                    onClick = { vm.selectTab(2) },
                    text = { Text("Fines") }
                )
                Tab(
                    selected = vm.tab == 3,
                    onClick = { vm.selectTab(3) },
                    text = { Text("Damage") }
                )
            }

            when (vm.tab) {
                0 -> BorrowTab(vm)
                1 -> ReturnTab(vm)
                2 -> FineTab(
                    onCleared = { fine ->
                        vm.onFineCleared(
                            "Fine RM %.2f cleared for %s. Switch to Return to finish the return."
                                .format(fine.amount, fine.studentName.ifBlank { fine.studentNo })
                        )
                    }
                )
                else -> DamageTab(
                    onCreateNew = onCreateDamage,
                    onEditReport = onEditDamageReport
                )
            }
        }
    }

    vm.confirmReturnLoan?.let { loan ->
        ReturnConfirmDialog(
            loan = loan,
            onConfirm = vm::confirmReturn,
            onDismiss = vm::dismissReturnConfirm
        )
    }

    vm.fineGate?.let { gate ->
        FineGateDialog(
            gate = gate,
            onGoFines = vm::goToFines,
            onDismiss = vm::dismissFineGate
        )
    }
}

// -------------------------------------------------------------------- borrow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BorrowTab(vm: BorrowDeskViewModel) {
    val listState = rememberLazyListState()
    var showScanner by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp
                )
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            LabeledField(
                                label = "Student number",
                                value = vm.studentNoInput,
                                onValueChange = vm::onStudentNoChange,
                                placeholder = "e.g. 23WMR00001",
                                maxLength = 20,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = vm::searchStudent,
                                enabled = !vm.studentSearching,
                                modifier = Modifier.padding(bottom = 4.dp)
                            ) {
                                Text(if (vm.studentSearching) "…" else "Search")
                            }
                        }

                        vm.studentCard?.let { card ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        card.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        card.studentNo,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    StudentStatRow("On loan", "${card.activeLoans} / 2")
                                    StudentStatRow("Reserved", "${card.reservedCount} / 2")
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        if (card.unpaidFines > 0) {
                                            "Unpaid fines: RM %.2f".format(card.unpaidFines) +
                                                (card.unpaidReason?.let { " · $it" } ?: "")
                                        } else {
                                            "No unpaid fines"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (card.unpaidFines > 0)
                                            MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (card.atLimit) {
                                        Text(
                                            "Loan + reservation limit reached (2). " +
                                                "No further borrowing.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        LabeledField(
                            label = "Book title or ISBN",
                            value = vm.copyQuery,
                            onValueChange = vm::onCopyQueryChange,
                            placeholder = "e.g. The Hobbit or 9780547928227",
                            maxLength = 100,
                            trailingIcon = {
                                ScanIconButton(onOpen = { showScanner = true })
                            }
                        )

                        if (vm.copyQuery.isBlank()) {
                            Text(
                                "Type a book title or ISBN and the matching copies are listed below. " +
                                    "The full catalogue lives under Manage.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (vm.copiesLoading) {
                            Box(
                                Modifier.fillMaxWidth().height(64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (vm.copies.isEmpty()) {
                            Text(
                                "No available copy matches.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(vm.copies, key = { it.copyId }) { copy ->
                    Spacer(Modifier.height(6.dp))
                    CopyOption(
                        copy = copy,
                        selected = vm.selectedCopy?.copyId == copy.copyId,
                        onClick = { vm.selectCopy(copy) }
                    )
                }

                item { Spacer(Modifier.height(8.dp)) }
            }
        }

        BorrowActionBar(vm)
    }

    if (showScanner) {
        QrScannerDialog(
            onResult = { raw -> vm.onCopyQueryChange(raw) },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun BorrowActionBar(vm: BorrowDeskViewModel) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (landscape) 6.dp else 16.dp)
        ) {
            if (!landscape) {
                val selected = vm.selectedCopy
                if (selected != null) {
                    Text(
                        "${selected.bookTitle} · ${selected.copyNo}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            Button(
                onClick = vm::confirmBorrow,
                enabled = !vm.busy && vm.selectedCopy != null && vm.studentCard != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (vm.busy) "Borrowing…" else "Borrow selected copy")
            }
        }
    }
}

@Composable
private fun StudentStatRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CopyOption(copy: AvailableCopy, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                copy.bookTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${copy.copyNo} · ${copy.bookAuthor}" +
                    (copy.shelf?.let { " · Shelf $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Text("✓", style = MaterialTheme.typography.titleMedium)
        }
    }
}

// -------------------------------------------------------------------- return

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReturnTab(vm: BorrowDeskViewModel) {
    val visible = vm.visibleLoans
    val listState = rememberLazyListState()

    PullToRefreshBox(
        isRefreshing = vm.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp)) {
                    LabeledField(
                        label = "Search by student number",
                        value = vm.loanQuery,
                        onValueChange = vm::onLoanQueryChange,
                        placeholder = "e.g. 23WMR00002",
                        maxLength = 20
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (visible.size == 1) "1 book on loan"
                        else "${visible.size} books on loan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (vm.loansLoading) {
                item {
                    Box(
                        Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (visible.isEmpty()) {
                item {
                    Box(
                        Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (vm.loanQuery.isBlank()) "No books are on loan right now."
                            else "No loans for that student number.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(visible, key = { it.borrowId }) { loan ->
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        LoanRow(
                            loan = loan,
                            busy = vm.busy,
                            onReturn = { vm.onReturnClick(loan) },
                            onDamage = { vm.selectTab(3) }
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun LoanRow(
    loan: ActiveLoan,
    busy: Boolean,
    onReturn: () -> Unit,
    onDamage: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        loan.bookTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${loan.studentName} · ${loan.copyNo}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        dueLine(loan),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (loan.isOverdue) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                LoanStatusPill(overdue = loan.isOverdue)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            if (loan.hasUnpaidFine) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        "Unpaid fine RM %.2f".format(loan.unpaidFine),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    loan.unpaidReason?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onReturn,
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) { Text("Return") }
                OutlinedButton(
                    onClick = onDamage,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Damage") }
            }
        }
    }
}

@Composable
private fun LoanStatusPill(overdue: Boolean) {
    val green = if (isSystemInDarkTheme()) Color(0xFF7BD88F) else Color(0xFF2E7D32)
    Text(
        if (overdue) "Overdue" else "On loan",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = if (overdue) MaterialTheme.colorScheme.onErrorContainer else green,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (overdue) MaterialTheme.colorScheme.errorContainer
                else green.copy(alpha = 0.16f)
            )
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

private fun dueLine(loan: ActiveLoan): String =
    if (loan.isOverdue) {
        "Due ${prettyDate(loan.dueDate)} · " +
            "${loan.overdueDays} ${dayWord(loan.overdueDays)} late"
    } else {
        "Due ${prettyDate(loan.dueDate)}"
    }

/** "2026-11-13" → "13 Nov 2026". */
private fun prettyDate(raw: String): String {
    if (raw.isBlank()) return raw
    return try {
        LocalDate.parse(raw.take(10))
            .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    } catch (_: Exception) {
        raw.take(10)
    }
}

private fun dayWord(days: Int): String = if (days == 1) "day" else "days"

// ------------------------------------------------------------------- dialogs

@Composable
private fun ReturnConfirmDialog(
    loan: ActiveLoan,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return this book?") },
        text = {
            Column {
                Text("\"${loan.bookTitle}\"")
                Spacer(Modifier.height(4.dp))
                Text(
                    "${loan.studentName} (${loan.studentNo}) · copy ${loan.copyNo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (loan.isOverdue) {
                        "Due ${prettyDate(loan.dueDate)} · " +
                            "${loan.overdueDays} ${dayWord(loan.overdueDays)} late"
                    } else {
                        "Due ${prettyDate(loan.dueDate)} · on time"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (loan.isOverdue) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Return book") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun FineGateDialog(
    gate: FineGate,
    onGoFines: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fine must be settled first") },
        text = {
            Column {
                Text(
                    if (gate.overdueDays > 0) {
                        "\"${gate.loan.bookTitle}\" is ${gate.overdueDays} " +
                            "${dayWord(gate.overdueDays)} late."
                    } else {
                        "\"${gate.loan.bookTitle}\" still carries an unpaid fine."
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Collect RM %.2f".format(gate.amount) +
                        (gate.loan.unpaidReason?.let { " ($it)" } ?: "") +
                        " at the counter, then mark it paid in Fines. " +
                        "The book can only be returned after the fine is cleared.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            Button(onClick = onGoFines) { Text("Go to fines") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
