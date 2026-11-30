package com.example.librarysystem.ui.moderation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.ErrorText
import com.example.librarysystem.data.ModerationItem
import com.example.librarysystem.data.ModerationRepository
import kotlinx.coroutines.launch

sealed interface ModerationUiState {
    data object Loading : ModerationUiState
    data class Ready(val items: List<ModerationItem>) : ModerationUiState
    data class Error(val message: String) : ModerationUiState
}

/** Staff queue of flagged and reported reviews. */
class ModerationViewModel : ViewModel() {

    var state: ModerationUiState by mutableStateOf(ModerationUiState.Loading)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    /** Screen calls load() on entry; the ViewModel outlives navigation. */
    fun load() {
        viewModelScope.launch {
            state = try {
                ModerationUiState.Ready(ModerationRepository.queue())
            } catch (e: Exception) {
                ModerationUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    fun act(reviewId: String, status: String, reason: String? = null) {
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                ModerationRepository.act(reviewId, status, reason)
                notice = when (status) {
                    "published" -> "Review restored."
                    "hidden" -> "Review hidden from students."
                    else -> "Review removed."
                }
                load()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    /** Same action applied to several reviews; one reload at the end. */
    fun batchAct(ids: List<String>, status: String, reason: String? = null) {
        if (ids.isEmpty()) return
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                ids.forEach { ModerationRepository.act(it, status, reason) }
                notice = when (status) {
                    "published" -> "${ids.size} reviews restored."
                    "hidden" -> "${ids.size} reviews hidden."
                    else -> "${ids.size} reviews removed."
                }
                load()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    private fun friendly(e: Exception): String {
        val m = (e.message ?: "").lowercase()
        return when {
            "row-level security" in m || "permission denied" in m ->
                "Only library staff can moderate reviews."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> "Could not update this review. Try again."
        }
    }
}
