package com.example.librarysystem.ui.readinglist

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.librarysystem.data.model.ReadingListFolder
import com.example.librarysystem.ui.components.LibraryTopAppBar

/**
 * Folder list for the signed-in student.
 *
 * Folders are created by the student, not seeded: reading status (want/reading/
 * finished) is a property of the entry, so it stays independent of which folder
 * a book sits in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingListsScreen(
    onBack: () -> Unit,
    onOpenList: (id: String, name: String) -> Unit,
    vm: ReadingListsViewModel = viewModel()
) {
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ReadingListFolder?>(null) }
    val context = LocalContext.current

    LaunchedEffect(vm.notice) {
        vm.notice?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    // The ViewModel is activity-scoped, so re-entering this screen must re-read
    // the folders; otherwise it shows whatever it loaded the first time.
    LaunchedEffect(Unit) { vm.load() }

    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = "My reading lists",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showCreate = true }, enabled = !vm.busy) {
                        Icon(Icons.Filled.Add, contentDescription = "New reading list")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is ReadingListsUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is ReadingListsUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text(s.message, style = MaterialTheme.typography.bodyMedium) }

            is ReadingListsUiState.Ready -> {
                if (s.folders.isEmpty()) {
                    Box(
                        Modifier.fillMaxSize().padding(padding).padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "No reading lists yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Tap New to create one, then add books from any book page.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(s.folders, key = { it.first.id }) { (folder, count) ->
                            FolderRow(
                                folder = folder,
                                count = count,
                                onOpen = { onOpenList(folder.id, folder.name) },
                                onEdit = { editing = folder }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        NameDialog(
            title = "New reading list",
            initial = "",
            busy = vm.busy,
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                vm.createFolder(name) { showCreate = false }
            }
        )
    }

    editing?.let { folder ->
        NameDialog(
            title = "Edit list",
            initial = folder.name,
            busy = vm.busy,
            allowDelete = true,
            onDismiss = { editing = null },
            onConfirm = { name -> vm.renameFolder(folder.id, name) { editing = null } },
            onDelete = { vm.deleteFolder(folder.id) { editing = null } }
        )
    }
}

@Composable
private fun FolderRow(
    folder: ReadingListFolder,
    count: Int,
    onOpen: () -> Unit,
    onEdit: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onOpen() }) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (count == 1) "1 book" else "$count books",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Rename or delete")
            }
        }
    }
}

@Composable
internal fun NameDialog(
    title: String,
    initial: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    allowDelete: Boolean = false,
    onDelete: (() -> Unit)? = null
) {
    var text by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 60) text = it },
                    singleLine = true,
                    label = { Text("List name") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (allowDelete && onDelete != null) {
                    Text(
                        "Deleting removes the list and its entries. The books stay in the catalogue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = !busy && text.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (allowDelete && onDelete != null) {
                    TextButton(onClick = onDelete, enabled = !busy) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
            }
        }
    )
}
