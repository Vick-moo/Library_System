package com.example.librarysystem.ui.readinglist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.ErrorText
import com.example.librarysystem.data.ReadingListRepository
import com.example.librarysystem.data.model.ReadingListItem
import kotlinx.coroutines.launch

sealed interface ReadingListDetailUiState {
    data object Loading : ReadingListDetailUiState
    data class Ready(val items: List<ReadingListItem>) : ReadingListDetailUiState
    data class Error(val message: String) : ReadingListDetailUiState
}

/** Entries inside one folder: change status, edit the note, remove a book. */
class ReadingListDetailViewModel(private val listId: String) : ViewModel() {

    var state: ReadingListDetailUiState by mutableStateOf(ReadingListDetailUiState.Loading)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    /** Screen calls load() on entry; the ViewModel outlives navigation (activity-scoped). */

    fun load() {
        viewModelScope.launch {
            state = try {
                ReadingListDetailUiState.Ready(ReadingListRepository.itemsIn(listId))
            } catch (e: Exception) {
                ReadingListDetailUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    fun setStatus(bookId: String, status: String) {
        busy = true
        viewModelScope.launch {
            try {
                ReadingListRepository.setStatus(listId, bookId, status)
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not change the status. Try again.")
            } finally {
                busy = false
            }
        }
    }

    fun saveNote(bookId: String, note: String?) {
        busy = true
        viewModelScope.launch {
            try {
                ReadingListRepository.setNote(listId, bookId, note)
                notice = if (note.isNullOrBlank()) "Note cleared." else "Note saved."
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not save the note. Try again.")
            } finally {
                busy = false
            }
        }
    }

    fun remove(bookId: String) {
        busy = true
        viewModelScope.launch {
            try {
                ReadingListRepository.removeBook(listId, bookId)
                notice = "Removed from this list."
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not remove the book. Try again.")
            } finally {
                busy = false
            }
        }
    }

    fun rename(name: String, onDone: () -> Unit = {}) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            notice = "Give the list a name."
            return
        }
        busy = true
        viewModelScope.launch {
            try {
                ReadingListRepository.renameFolder(listId, clean)
                onDone()
            } catch (e: Exception) {
                notice = friendly(e, "Could not rename the list. Try again.")
            } finally {
                busy = false
            }
        }
    }

    fun delete(onDone: () -> Unit = {}) {
        busy = true
        viewModelScope.launch {
            try {
                ReadingListRepository.deleteFolder(listId)
                onDone()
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
            "row-level security" in m || "permission denied" in m ->
                "You are not allowed to do that."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> fallback
        }
    }
}
