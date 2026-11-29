package com.example.librarysystem.ui.borrow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.librarysystem.data.model.DueDateText
import com.example.librarysystem.data.model.LoanHistory
import com.example.librarysystem.data.model.MyLoan
import com.example.librarysystem.ui.components.LibraryTopAppBar

/**
 * M5 student "Borrow" tab: one "My loans" list holding borrowed books and active
 * reservations (they share the limit of 2), followed by the closed-loan history.
 * Tapping a row opens the book detail page. The last snapshot is kept while a new
 * one loads, and pull-to-refresh re-fetches on demand.
 */
@Composable
fun MyBorrowScreen(
    onOpenCalendar: () -> Unit = {},
    onOpenBook: (String) -> Unit = {},
    vm: MyBorrowViewModel = viewModel()
) {
    // Reload every time the tab is entered; cached rows stay visible (no spinner flash).
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = "Borrow",
                actions = {
                    TextButton(onClick = onOpenCalendar) { Text("Calendar") }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is MyBorrowUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is MyBorrowUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text(s.message) }

            is MyBorrowUiState.Ready -> {
                val activeReservations = s.reservations.filter {
                    it.reservation.status in ACTIVE_RESERVATION_STATUSES
                }
                PullToRefreshBox(
                    isRefreshing = vm.refreshing,
                    onRefresh = vm::refresh,
                    modifier = Modifier.fillMaxSize().padding(padding)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 16.dp)
                    ) {
                        // ---- loans + reservations ----
                        item {
                            Column {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "My loans",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${s.activeCount}/$LOAN_LIMIT",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "Loans and reservations share the limit of $LOAN_LIMIT.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (s.loans.isEmpty() && activeReservations.isEmpty()) {
                            item {
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(
                                            "No books on loan or reserved.",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (s.unpaidTotal > 0) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "Unpaid fines: RM %.2f — clear at the counter before borrowing."
                                                    .format(s.unpaidTotal),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        items(s.loans, key = { "loan-${it.borrowId}" }) { loan ->
                            LoanRow(loan, onClick = { onOpenBook(loan.bookId) })
                        }
                        items(activeReservations, key = { "res-${it.reservation.id}" }) { item ->
                            ReservationListRow(item, onClick = { onOpenBook(item.reservation.bookId) })
                        }

                        // ---- history ----
                        item {
                            Text(
                                "History",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (s.history.isEmpty()) {
                            item {
                                Card(Modifier.fillMaxWidth()) {
                                    Text(
                                        "No past loans yet.",
                                        Modifier.padding(14.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        items(s.history, key = { "hist-${it.borrowId}" }) { entry ->
                            HistoryRow(entry)
                        }

                        vm.notice?.let { note ->
                            item { Text(note, color = MaterialTheme.colorScheme.primary) }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverThumb(url: String?, title: String, width: Int = 56, height: Int = 84) {
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(width.dp)
                .height(height.dp)
                .clip(RoundedCornerShape(8.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .width(width.dp)
                .height(height.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LoanRow(loan: MyLoan, onClick: () -> Unit) {
    val overdue = loan.overdueDays > 0
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = if (overdue) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverThumb(loan.coverUrl, loan.bookTitle)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    loan.bookTitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Borrowed ${DueDateText.format(loan.borrowDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Due ${DueDateText.format(loan.dueDate)}" +
                        if (overdue) " · ${loan.overdueDays}d overdue" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReservationListRow(item: ReservationItem, onClick: () -> Unit) {
    val res = item.reservation
    val ready = res.status == "ready"
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = if (ready) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        else CardDefaults.cardColors()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverThumb(item.coverUrl, item.bookTitle)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.bookTitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (ready) "Ready for pickup"
                    else "Reserved" + (item.queuePosition?.let { " · #$it in queue" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                DueDateText.formatIso(res.reservedAt)?.let { reservedOn ->
                    Text(
                        "Reserved $reservedOn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val start = DueDateText.formatIso(res.pickupStartDate)
                val end = DueDateText.formatIso(res.pickupEndDate)
                if (start != null && end != null) {
                    Text(
                        "Pick up $start – $end",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: LoanHistory) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverThumb(entry.coverUrl, entry.bookTitle, width = 44, height = 66)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.bookTitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${DueDateText.format(entry.borrowDate)} → " +
                        (entry.returnDate?.let { DueDateText.format(it) } ?: "—"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Fine RM %.2f".format(entry.fines) +
                        if (entry.fineReason.isNotBlank()) " · ${entry.fineReason}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.hasFine) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
