package com.example.librarysystem.ui.moderation

import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.ModerationItem
import com.example.librarysystem.ui.components.LibraryTopAppBar

/**
 * Queue of reviews that need a staff decision: anything already moved out of
 * `published` (auto-flagged, or previously moderated) plus published reviews a
 * student reported.
 *
 * "Select" turns the list into checkboxes so several reviews can be hidden,
 * removed or restored in one action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationScreen(
    onBack: () -> Unit,
    onOpenTerms: () -> Unit = {},
    vm: ModerationViewModel = viewModel()
) {
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var removing by remember { mutableStateOf<List<String>>(emptyList()) }
    val context = LocalContext.current

    LaunchedEffect(vm.notice) {
        vm.notice?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
    LaunchedEffect(Unit) { vm.load() }

    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = if (selecting) "Selected ${selected.size}" else "Moderation",
                onBack = {
                    if (selecting) {
                        selecting = false
                        selected = emptySet()
                    } else {
                        onBack()
                    }
                },
                actions = {
                    if (!selecting) {
                        IconButton(onClick = onOpenTerms) {
                            Icon(Icons.Filled.Block, contentDescription = "Flagged words")
                        }
                        IconButton(onClick = { selecting = true }) {
                            Icon(Icons.Filled.Checklist, contentDescription = "Select reviews")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (selecting) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                vm.batchAct(selected.toList(), "published")
                                selecting = false
                                selected = emptySet()
                            },
                            enabled = selected.isNotEmpty() && !vm.busy
                        ) { Text("Restore") }

                        TextButton(
                            onClick = {
                                vm.batchAct(selected.toList(), "hidden", "Hidden by staff")
                                selecting = false
                                selected = emptySet()
                            },
                            enabled = selected.isNotEmpty() && !vm.busy
                        ) { Text("Hide") }

                        TextButton(
                            onClick = { removing = selected.toList() },
                            enabled = selected.isNotEmpty() && !vm.busy
                        ) { Text("Remove", color = MaterialTheme.colorScheme.error) }

                        Spacer(Modifier.weight(1f))

                        TextButton(onClick = {
                            selecting = false
                            selected = emptySet()
                        }) { Text("Cancel") }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is ModerationUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is ModerationUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) { Text(s.message, style = MaterialTheme.typography.bodyMedium) }

            is ModerationUiState.Ready -> if (s.items.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Nothing to moderate",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Flagged and reported reviews will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(s.items, key = { it.reviewId }) { item ->
                        ModerationCard(
                            item = item,
                            busy = vm.busy,
                            selecting = selecting,
                            checked = item.reviewId in selected,
                            onToggleSelect = {
                                selected = if (item.reviewId in selected) {
                                    selected - item.reviewId
                                } else {
                                    selected + item.reviewId
                                }
                            },
                            onRestore = { vm.act(item.reviewId, "published") },
                            onHide = { vm.act(item.reviewId, "hidden", "Hidden by staff") },
                            onRemove = { removing = listOf(item.reviewId) }
                        )
                    }
                }
            }
        }
    }

    if (removing.isNotEmpty()) {
        ReasonDialog(
            title = if (removing.size == 1) "Remove this review?"
            else "Remove ${removing.size} reviews?",
            subtitle = if (removing.size == 1) {
                (vm.state as? ModerationUiState.Ready)
                    ?.items?.firstOrNull { it.reviewId == removing.first() }?.bookTitle.orEmpty()
            } else "All selected reviews will be removed.",
            onDismiss = { removing = emptyList() },
            onConfirm = { reason ->
                if (removing.size == 1) {
                    vm.act(removing.first(), "removed", reason)
                } else {
                    vm.batchAct(removing, "removed", reason)
                }
                removing = emptyList()
                selecting = false
                selected = emptySet()
            }
        )
    }
}

@Composable
private fun ModerationCard(
    item: ModerationItem,
    busy: Boolean,
    selecting: Boolean,
    checked: Boolean,
    onToggleSelect: () -> Unit,
    onRestore: () -> Unit,
    onHide: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selecting) Modifier.clickable(enabled = !busy) { onToggleSelect() }
                else Modifier
            )
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            if (selecting) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleSelect() },
                    enabled = !busy
                )
                Spacer(Modifier.width(4.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.bookTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${item.reviewerName} · ${item.studentNo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(item.status)
                }

                Text(
                    "${item.rating} ★",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
                item.comment?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (item.reportCount > 0) {
                    Text(
                        buildString {
                            append("${item.reportCount} report")
                            if (item.reportCount != 1) append("s")
                            item.lastReportReason?.takeIf { r -> r.isNotBlank() }?.let {
                                append(" · “$it”")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (!selecting) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onRestore, enabled = !busy) {
                            Icon(
                                Icons.Filled.Restore,
                                contentDescription = "Restore review",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onHide, enabled = !busy) {
                            Icon(
                                Icons.Filled.VisibilityOff,
                                contentDescription = "Hide review"
                            )
                        }
                        IconButton(onClick = onRemove, enabled = !busy) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Remove review",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(status: String) {
    val danger = status == "hidden" || status == "removed"
    Surface(
        shape = RoundedCornerShape(50),
        color = if (danger) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            status.replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelSmall,
            color = if (danger) MaterialTheme.colorScheme.onErrorContainer
            else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ReasonDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 200) reason = it },
                    label = { Text("Reason (shown to the student)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = reason.isNotBlank()) {
                Text("Remove")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
