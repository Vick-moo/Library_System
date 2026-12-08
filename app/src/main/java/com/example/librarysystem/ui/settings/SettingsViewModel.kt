package com.example.librarysystem.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.AuthRepository
import com.example.librarysystem.data.ErrorText
import kotlinx.coroutines.launch

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Ready(
        val email: String,
        val fullName: String,
        val studentNo: String?,
        val phone: String
    ) : SettingsUiState
    data class Error(val message: String) : SettingsUiState
}

/**
 * Contact details only. The name and student number come from the school
 * roster, so they are displayed but not editable here.
 */
class SettingsViewModel : ViewModel() {

    var state: SettingsUiState by mutableStateOf(SettingsUiState.Loading)
        private set

    var saving: Boolean by mutableStateOf(false)
        private set

    var notice: String? by mutableStateOf(null)
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            state = try {
                val p = AuthRepository.myProfile()
                if (p == null) {
                    SettingsUiState.Error("Could not load your profile. Please login again.")
                } else {
                    SettingsUiState.Ready(
                        email = p.email,
                        fullName = p.fullName,
                        studentNo = try { AuthRepository.myStudentNo() } catch (_: Exception) { null },
                        phone = p.phone.orEmpty()
                    )
                }
            } catch (e: Exception) {
                SettingsUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    /** Signed-in password change; no email involved. */
    fun changePassword(password: String, onDone: () -> Unit = {}) {
        if (password.length < 8 ||
            !password.any { it.isLetter() } ||
            !password.any { it.isDigit() }
        ) {
            notice = "Password must be 8+ chars with letters and numbers"
            return
        }
        saving = true
        notice = null
        viewModelScope.launch {
            try {
                AuthRepository.updatePassword(password)
                notice = "Password changed."
                onDone()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                saving = false
            }
        }
    }

    fun save(phone: String, onSaved: () -> Unit) {
        saving = true
        notice = null
        viewModelScope.launch {
            try {
                AuthRepository.saveMyContact(phone)
                // Keep the cached profile in sync so reopening Settings shows the new number.
                val current = state
                if (current is SettingsUiState.Ready) {
                    state = current.copy(phone = phone.trim())
                }
                onSaved()
            } catch (e: Exception) {
                notice = friendly(e)
            } finally {
                saving = false
            }
        }
    }

    private fun friendly(e: Exception): String {
        val m = (e.message ?: "").lowercase()
        return when {
            "not_authenticated" in m -> "Your session expired. Please login again."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> "Could not save your details. Try again."
        }
    }
}
