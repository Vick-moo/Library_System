package com.example.librarysystem.ui.members

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.AuthRepository
import com.example.librarysystem.data.ErrorText
import com.example.librarysystem.data.MemberDetail
import com.example.librarysystem.data.MemberRepository
import com.example.librarysystem.data.MemberSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface MembersUiState {
    data object Loading : MembersUiState
    data class Ready(val members: List<MemberSummary>) : MembersUiState
    data class Error(val message: String) : MembersUiState
}

/** Staff list of memberships, searchable by name, email or student number. */
class MembersViewModel : ViewModel() {

    var state: MembersUiState by mutableStateOf(MembersUiState.Loading)
        private set

    var query: String by mutableStateOf("")
        private set

    private var job: Job? = null

    init {
        load()
    }

    fun onQueryChange(value: String) {
        query = value
        load()
    }

    fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            state = try {
                MembersUiState.Ready(MemberRepository.search(query))
            } catch (e: Exception) {
                MembersUiState.Error(ErrorText.loadError(e))
            }
        }
    }
}

sealed interface MemberDetailUiState {
    data object Loading : MemberDetailUiState
    data class Ready(val detail: MemberDetail) : MemberDetailUiState
    data class Error(val message: String) : MemberDetailUiState
}

/** One membership: record, borrowing history and status actions. */
class MemberDetailViewModel(private val accountId: String) : ViewModel() {

    var state: MemberDetailUiState by mutableStateOf(MemberDetailUiState.Loading)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    /** True when the signed-in staff member is looking at their own account. */
    var isSelf: Boolean by mutableStateOf(false)
        private set

    /** Only a head librarian (admin) may promote a student. */
    var isAdmin: Boolean by mutableStateOf(false)
        private set

    init {
        load()
        viewModelScope.launch {
            isSelf = try {
                AuthRepository.myAccountId() == accountId
            } catch (_: Exception) {
                false
            }
            isAdmin = try {
                AuthRepository.myStaffRole() == "admin"
            } catch (_: Exception) {
                false
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            state = try {
                val d = MemberRepository.detail(accountId)
                if (d == null) {
                    MemberDetailUiState.Error("This member could not be found.")
                } else {
                    MemberDetailUiState.Ready(d)
                }
            } catch (e: Exception) {
                MemberDetailUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    /** Clear a one-shot toast message after the screen has shown it. */
    fun consumeNotice() {
        notice = null
    }

    /**
     * Staff can move a membership between states. Blocked on your own account,
     * so a staff member cannot lock themselves out mid-demo.
     */
    fun setStatus(status: String, onDone: () -> Unit = {}) {
        if (isSelf) {
            notice = "You cannot change your own membership status."
            return
        }
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                MemberRepository.setStatus(accountId, status)
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    /**
     * Removes the person but keeps their borrowing history.
     * Blocked for your own account and for anyone still holding books.
     */
    fun anonymise(onDone: () -> Unit = {}) {
        if (isSelf) {
            notice = "You cannot anonymise your own account."
            return
        }
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                MemberRepository.anonymise(accountId)
                onDone()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    /**
     * Head librarian only: turns a student account into a librarian.
     * The account keeps its student role, so it becomes dual-role.
     */
    fun promote(onDone: () -> Unit = {}) {
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                val staffNo = MemberRepository.promoteToLibrarian(accountId)
                notice = "Promoted to librarian ($staffNo)."
                onDone()
                load()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    /**
     * Staff-assisted password reset. The temporary password is shown to staff
     * once, so they can hand it to the student at the counter.
     */
    fun setPassword(password: String, onDone: () -> Unit = {}) {
        if (password.length < 8) {
            notice = "Use at least 8 characters."
            return
        }
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                MemberRepository.setPassword(accountId, password)
                notice = "Password set. Give the temporary password to the student."
                onDone()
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
            "head_librarian_only" in m -> "Only the head librarian can promote a student."
            "weak_password" in m -> "Use at least 8 characters."
            "no_login" in m -> "This account has no login record. It may need re-registering."
            "already_staff" in m -> "This account is already staff."
            "not_a_student" in m -> "Only student accounts can be promoted."
            "must_be_expired" in m -> "Only an expired membership can be anonymised."
            "open_loans" in m -> "This member still has books on loan."
            "is_staff" in m -> "Staff accounts cannot be anonymised."
            "staff_only" in m || "row-level security" in m || "permission denied" in m ->
                "Only library staff can change a membership."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> "Could not update this membership. Try again."
        }
    }
}
