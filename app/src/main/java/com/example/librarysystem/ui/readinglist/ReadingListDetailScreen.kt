package com.example.librarysystem.ui.readinglist

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.librarysystem.data.model.ReadingListItem
import com.example.librarysystem.data.model.ReadingStatus
import com.example.librarysystem.ui.components.LibraryTopAppBar

/**
 * One folder, presented like the Home shelves: cover first, then title and author.
 * Tapping a cover opens the entry's actions (status, note, remove, open book).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingListDetailScreen(
    listId: String,
    folderName: String,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    vm: ReadingListDetailViewModel = viewModel(key = "rl-$listId") {
        ReadingListDetailViewModel(listId)
    }
) {
    var actionTarget by remember { mutableStateOf<ReadingListItem?>(null) }
    var noteTarget by remember { mutableStateOf<ReadingListItem?>(null) }
    val context = LocalContext.current

    LaunchedEffect(vm.notice) {
        vm.notice?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    // Re-read on entry: books added from the book detail screen would otherwise
    // never appear, because this ViewModel is reused across visits.
    LaunchedEffect(listId) { vm.load() }

    Scaffold(
        topBar = { LibraryTopAppBar(title = folderName, onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is ReadingListDetailUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is ReadingListDetailUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text(s.message, style = MaterialTheme.typography.bodyMedium) }

            is ReadingListDetailUiState.Ready -> {
                if (s.items.isEmpty()) {
                    Box(
                        Modifier.fillMaxSize().padding(padding).padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "This list is empty. Open a book and use \"Save to reading list\".",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(s.items, key = { it.bookId }) { item ->
                            ReadingListCard(item = item, onClick = { actionTarget = item })
                        }
                    }
                }
            }
        }
    }

    actionTarget?.let { item ->
        EntryActionsDialog(
            item = item,
            busy = vm.busy,
            onStatus = { status -> vm.setStatus(item.bookId, status) },
            onNote = { noteTarget = item },
            onRemove = {
                vm.remove(item.bookId)
                actionTarget = null
            },
            onOpenBook = { onOpenBook(item.bookId) },
            onDismiss = { actionTarget = null }
        )
    }

    noteTarget?.let { item ->
        NoteDialog(
            bookTitle = item.title,
            initial = item.note.orEmpty(),
            busy = vm.busy,
            onDismiss = { noteTarget = null },
            onSave = { note ->
                vm.saveNote(item.bookId, note)
                noteTarget = null
            }
        )
    }
}

/** Cover card in the same shape as the Home shelves. */
@Composable
private fun ReadingListCard(item: ReadingListItem, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(Modifier.padding(8.dp)) {
            val cover = item.coverUrl
            if (!cover.isNullOrBlank()) {
                AsyncImage(
                    model = cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        item.title.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                item.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            item.author?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(6.dp))
            StatusPill(item.status)
        }
    }
}

@Composable
private fun StatusPill(status: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            ReadingStatus.label(status),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EntryActionsDialog(
    item: ReadingListItem,
    busy: Boolean,
    onStatus: (String) -> Unit,
    onNote: () -> Unit,
    onRemove: () -> Unit,
    onOpenBook: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                item.author?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    "Reading status",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingStatus.all.forEach { status ->
                        FilterChip(
                            selected = item.status == status,
                            enabled = !busy,
                            onClick = { if (item.status != status) onStatus(status) },
                            label = { Text(shortStatus(status)) }
                        )
                    }
                }

                item.note?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onNote, enabled = !busy) {
                        Icon(
                            Icons.Filled.NoteAdd,
                            contentDescription = if (item.note.isNullOrBlank()) "Add note" else "Edit note"
                        )
                    }
                    IconButton(onClick = onRemove, enabled = !busy) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Remove from list",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenBook) { Text("Open book") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") }
        }
    )
}

private fun shortStatus(status: String): String = when (status) {
    ReadingStatus.WANT -> "Want"
    ReadingStatus.READING -> "Reading"
    ReadingStatus.FINISHED -> "Done"
    else -> status
}

@Composable
private fun NoteDialog(
    bookTitle: String,
    initial: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Note") },
        text = {
            Column {
                Text(bookTitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 500) text = it },
                    label = { Text("Private note") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Text(
                    "${text.length}/500 · only you can see this",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = !busy) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}
