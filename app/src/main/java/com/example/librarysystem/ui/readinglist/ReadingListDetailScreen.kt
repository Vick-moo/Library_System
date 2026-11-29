package com.example.librarysystem.ui.readinglist

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.model.ReadingListItem
import com.example.librarysystem.data.model.ReadingStatus
import com.example.librarysystem.ui.components.LibraryTopAppBar

/** One folder: each entry can be moved through want/reading/finished, annotated or removed. */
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(s.items, key = { it.bookId }) { item ->
                            EntryCard(
                                item = item,
                                busy = vm.busy,
                                onOpen = { onOpenBook(item.bookId) },
                                onStatus = { status -> vm.setStatus(item.bookId, status) },
                                onNote = { noteTarget = item },
                                onRemove = { vm.remove(item.bookId) }
                            )
                        }
                    }
                }
            }
        }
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

@Composable
private fun EntryCard(
    item: ReadingListItem,
    busy: Boolean,
    onOpen: () -> Unit,
    onStatus: (String) -> Unit,
    onNote: () -> Unit,
    onRemove: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clickable { onOpen() }
            )
            item.author?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReadingStatus.all.forEach { status ->
                    FilterChip(
                        selected = item.status == status,
                        onClick = { if (!busy && item.status != status) onStatus(status) },
                        label = { Text(ReadingStatus.label(status)) },
                        enabled = !busy
                    )
                }
            }

            item.note?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onNote, enabled = !busy) {
                    Text(if (item.note.isNullOrBlank()) "Add note" else "Edit note")
                }
                TextButton(onClick = onRemove, enabled = !busy) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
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
