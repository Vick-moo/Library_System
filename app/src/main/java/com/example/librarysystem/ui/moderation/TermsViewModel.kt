package com.example.librarysystem.ui.moderation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.BannedTerm
import com.example.librarysystem.data.ErrorText
import com.example.librarysystem.data.ModerationRepository
import kotlinx.coroutines.launch

sealed interface TermsUiState {
    data object Loading : TermsUiState
    data class Ready(val terms: List<BannedTerm>) : TermsUiState
    data class Error(val message: String) : TermsUiState
}

/** The words that make a review auto-flag. Staff-maintained. */
class TermsViewModel : ViewModel() {

    var state: TermsUiState by mutableStateOf(TermsUiState.Loading)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    fun load() {
        viewModelScope.launch {
            state = try {
                TermsUiState.Ready(ModerationRepository.terms())
            } catch (e: Exception) {
                TermsUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    fun add(term: String, onDone: () -> Unit = {}) {
        val clean = term.trim()
        if (clean.length < 2) {
            notice = "Enter at least 2 characters."
            return
        }
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                ModerationRepository.addTerm(clean)
                notice = "Added \"${clean.lowercase()}\"."
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not add that word.")
            } finally {
                busy = false
            }
        }
    }

    fun delete(id: String) {
        busy = true
        viewModelScope.launch {
            try {
                ModerationRepository.deleteTerm(id)
                load()
            } catch (e: Exception) {
                notice = friendly(e, "Could not remove that word.")
            } finally {
                busy = false
            }
        }
    }

    private fun friendly(e: Exception, fallback: String): String {
        val m = (e.message ?: "").lowercase()
        return when {
            "duplicate key" in m || "unique" in m -> "That word is already on the list."
            "row-level security" in m || "permission denied" in m ->
                "Only library staff can edit this list."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> fallback
        }
    }
}
