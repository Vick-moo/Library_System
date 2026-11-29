package com.example.librarysystem.ui.readinglist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.librarysystem.data.model.ReadingListFolder

/**
 * Pick which reading lists a book belongs to, or create a new list on the spot.
 * Toggling saves immediately, so there is no separate confirm step per folder.
 */
@Composable
fun AddToReadingListDialog(
    folders: List<ReadingListFolder>,
    selected: Set<String>,
    busy: Boolean,
    onToggle: (listId: String, add: Boolean) -> Unit,
    onCreateAndAdd: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Save to reading list") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (folders.isEmpty()) {
                    Text(
                        "You have no lists yet. Create one below.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !busy) {
                                    onToggle(folder.id, folder.id !in selected)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = folder.id in selected,
                                enabled = !busy,
                                onCheckedChange = { checked ->
                                    onToggle(folder.id, checked)
                                }
                            )
                            Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 60) newName = it },
                        singleLine = true,
                        label = { Text("New list") },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            onCreateAndAdd(newName)
                            newName = ""
                        },
                        enabled = !busy && newName.isNotBlank()
                    ) { Text("Add") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") }
        }
    )
}
