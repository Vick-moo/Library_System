package com.example.librarysystem.ui.borrow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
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
 * M5 student "Book" tab: "My loans" groups borrowed books and active reservations,
 * while "History" shows closed loans. Tapping a row opens the book detail page.
 * The last snapshot stays visible during reloads, and pull-to-refresh re-fetches.
 */
@Composable
fun MyBorrowScreen(
    onOpenCalendar: () -> Unit = {},
    onOpenBook: (String) -> Unit = {},
    vm: MyBorrowViewModel = viewModel()
) {
    var selectedSubpage by rememberSaveable { mutableIntStateOf(0) }
    // Reload every time the tab is entered; cached rows stay visible (no spinner flash).
    LaunchedEffect(Unit) { vm.load() }
    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = "Book",
                actions = {
                    IconButton(onClick = onOpenCalendar) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = "Open calendar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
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
                Column(Modifier.fillMaxSize().padding(padding)) {
                    SecondaryTabRow(selectedTabIndex = selectedSubpage) {
                        Tab(
                            selected = selectedSubpage == 0,
                            onClick = { selectedSubpage = 0 },
                            text = { Text("My loans") }
                        )
                        Tab(
                            selected = selectedSubpage == 1,
                            onClick = { selectedSubpage = 1 },
                            text = { Text("History") }
                        )
                    }
                    PullToRefreshBox(
                        isRefreshing = vm.refreshing,
                        onRefresh = vm::refresh,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        if (selectedSubpage == 0) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                contentPadding = PaddingValues(vertical = 16.dp)
                            ) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Loans and reservations",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${s.activeCount}/$LOAN_LIMIT",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (s.loans.isEmpty() && activeReservations.isEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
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
                                s.loans.forEach { loan ->
                                    item(key = "loan-${loan.borrowId}") {
                                        LoanBookTile(loan, onClick = { onOpenBook(loan.bookId) })
                                    }
                                }
                                activeReservations.forEach { reservation ->
                                    item(key = "res-${reservation.reservation.id}") {
                                        ReservationBookTile(
                                            reservation,
                                            onClick = { onOpenBook(reservation.reservation.bookId) }
                                        )
                                    }
                                }
                                vm.notice?.let { note ->
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        Text(note, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 16.dp)
                            ) {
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
private fun GridBookCover(url: String?, title: String) {
    val coverModifier = Modifier
        .fillMaxWidth()
        .aspectRatio(0.68f)
        .clip(RoundedCornerShape(8.dp))
    if (!url.isNullOrBlank()) {
        AsyncImage(
            model = url,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = coverModifier
        )
    } else {
        Box(
            modifier = coverModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title.take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LoanBookTile(loan: MyLoan, onClick: () -> Unit) {
    val overdue = loan.overdueDays > 0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        GridBookCover(loan.coverUrl, loan.bookTitle)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
            Text(
                loan.bookTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Borrowed ${DueDateText.format(loan.borrowDate)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Due ${DueDateText.format(loan.dueDate)}" +
                    if (overdue) " · ${loan.overdueDays}d overdue" else "",
                style = MaterialTheme.typography.labelSmall,
                color = if (overdue) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReservationBookTile(item: ReservationItem, onClick: () -> Unit) {
    val res = item.reservation
    val ready = res.status == "ready"
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        GridBookCover(item.coverUrl, item.bookTitle)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
            Text(
                item.bookTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (ready) "Ready for pickup"
                else "Reserved" + (item.queuePosition?.let { " · #$it in queue" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            DueDateText.formatIso(res.reservedAt)?.let { reservedOn ->
                Text(
                    "Reserved $reservedOn",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val start = DueDateText.formatIso(res.pickupStartDate)
            val end = DueDateText.formatIso(res.pickupEndDate)
            if (start != null && end != null) {
                Text(
                    "Pick up $start – $end",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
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
