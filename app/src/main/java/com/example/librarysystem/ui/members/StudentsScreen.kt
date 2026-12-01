package com.example.librarysystem.ui.members

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.ui.components.LibraryTopAppBar

/**
 * Staff "Students" tab: who has an account, and who is still only on the roster.
 *
 * Splitting these out of the catalogue keeps the Books tab about books.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentsScreen(
    onOpenMember: (String) -> Unit,
    onOpenModeration: () -> Unit = {},
    membersVm: MembersViewModel = viewModel(key = "students-members"),
    rosterVm: RosterViewModel = viewModel(key = "students-roster")
) {
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = "Students",
                actions = {
                    IconButton(onClick = onOpenModeration) {
                        Icon(Icons.Filled.Flag, contentDescription = "Review moderation")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text("Members") }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("Whitelist") }
                )
            }

            when (tab) {
                0 -> MembersContent(onOpenMember = onOpenMember, vm = membersVm)
                else -> RosterContent(vm = rosterVm)
            }
        }
    }
}
