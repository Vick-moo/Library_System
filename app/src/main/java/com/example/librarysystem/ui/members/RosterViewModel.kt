package com.example.librarysystem.ui.members

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.ErrorText
import com.example.librarysystem.data.RosterEntry
import com.example.librarysystem.data.RosterRepository
import com.example.librarysystem.data.StaffEntry
import kotlinx.coroutines.launch

sealed interface RosterUiState {
    data object Loading : RosterUiState
    data class Ready(val entries: List<RosterEntry>) : RosterUiState
    data class Error(val message: String) : RosterUiState
}

/** Staff view of the school roster. */
class RosterViewModel : ViewModel() {

    var state: RosterUiState by mutableStateOf(RosterUiState.Loading)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    /** Staff accounts, shown under the student roster. */
    var staff: List<StaffEntry> by mutableStateOf(emptyList())
        private set

    fun load() {
        viewModelScope.launch {
            staff = try {
                RosterRepository.staff()
            } catch (_: Exception) {
                emptyList()
            }
            state = try {
                RosterUiState.Ready(RosterRepository.roster())
            } catch (e: Exception) {
                RosterUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    fun add(
        studentNo: String,
        fullName: String,
        email: String,
        dateOfBirth: String,
        onDone: () -> Unit = {}
    ) {
        val no = studentNo.trim()
        val name = fullName.trim()
        val mail = email.trim()
        val dob = dateOfBirth.trim()

        val problem = when {
            no.isEmpty() -> "Enter the student number."
            name.length < 2 -> "Enter the student's full name."
            !mail.contains("@") || !mail.contains(".") -> "Enter a valid email address."
            dob.isNotEmpty() && !Regex("""\d{4}-\d{2}-\d{2}""").matches(dob) ->
                "Enter the date of birth as YYYY-MM-DD."
            else -> null
        }
        if (problem != null) {
            notice = problem
            return
        }

        busy = true
        notice = null
        viewModelScope.launch {
            try {
                RosterRepository.add(no, name, mail, dob.ifBlank { null })
                notice = "Added $name to the roster."
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    fun remove(entry: RosterEntry) {
        busy = true
        viewModelScope.launch {
            try {
                RosterRepository.remove(entry.studentNo)
                notice = if (entry.registered) {
                    "Removed from the roster. ${entry.fullName}'s existing account still works."
                } else {
                    "Invitation removed."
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
            "duplicate key" in m || "unique" in m ->
                "That student number or email is already on the roster."
            "row-level security" in m || "permission denied" in m ->
                "Only library staff can change the roster."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> "Could not update the roster. Try again."
        }
    }
}
