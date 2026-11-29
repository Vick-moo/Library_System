package com.example.librarysystem.ui.readinglist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.AuthRepository
import com.example.librarysystem.data.ErrorText
import com.example.librarysystem.data.ReadingListRepository
import com.example.librarysystem.data.model.ReadingListFolder
import kotlinx.coroutines.launch

sealed interface ReadingListsUiState {
    data object Loading : ReadingListsUiState
    data class Ready(val folders: List<Pair<ReadingListFolder, Int>>) : ReadingListsUiState
    data class Error(val message: String) : ReadingListsUiState
}

/**
 * Folder-level state for "My reading lists".
 *
 * RLS scopes every query to the signed-in student, so no student filter is
 * needed here — the database refuses anything else.
 */
class ReadingListsViewModel : ViewModel() {

    var state: ReadingListsUiState by mutableStateOf(ReadingListsUiState.Loading)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    /** Screen calls load() on entry; the ViewModel outlives navigation (activity-scoped). */

    fun load() {
        viewModelScope.launch {
            state = try {
                ReadingListsUiState.Ready(ReadingListRepository.myFoldersWithCounts())
            } catch (e: Exception) {
                ReadingListsUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    fun createFolder(name: String, onDone: () -> Unit = {}) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            notice = "Give the list a name."
            return
        }
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                if (!AuthRepository.accountIsActive()) {
                    notice = "Your membership is not active, so you cannot create new lists."
                    return@launch
                }
                ReadingListRepository.createFolder(clean)
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not create the list. Try again.")
            } finally {
                busy = false
            }
        }
    }

    fun renameFolder(listId: String, name: String, onDone: () -> Unit = {}) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            notice = "Give the list a name."
            return
        }
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                ReadingListRepository.renameFolder(listId, clean)
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not rename the list. Try again.")
            } finally {
                busy = false
            }
        }
    }

    fun deleteFolder(listId: String, onDone: () -> Unit = {}) {
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                ReadingListRepository.deleteFolder(listId)
                notice = "List deleted."
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not delete the list. Try again.")
            } finally {
                busy = false
            }
        }
    }

    private fun friendly(e: Exception, fallback: String): String {
        val m = (e.message ?: "").lowercase()
        return when {
            "not_student" in m -> "Only student accounts can keep reading lists."
            "duplicate key" in m || "unique" in m -> "You already have a list with that name."
            "row-level security" in m || "permission denied" in m ->
                "You are not allowed to do that."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> fallback
        }
    }
}
