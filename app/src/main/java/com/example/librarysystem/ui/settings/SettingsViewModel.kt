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
        val phone: String
    ) : SettingsUiState
    data class Error(val message: String) : SettingsUiState
}

/** Loads and saves the caller's own name and phone number. */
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
                        phone = p.phone.orEmpty()
                    )
                }
            } catch (e: Exception) {
                SettingsUiState.Error(ErrorText.loadError(e))
            }
        }
    }

    fun save(fullName: String, phone: String, onSaved: () -> Unit) {
        val name = fullName.trim()
        if (name.length < 2) {
            notice = "Enter your full name (at least 2 characters)."
            return
        }
        saving = true
        notice = null
        viewModelScope.launch {
            try {
                AuthRepository.saveMyProfile(name, phone)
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
            "full_name_invalid" in m -> "Enter your full name (at least 2 characters)."
            "not_authenticated" in m -> "Your session expired. Please login again."
            ErrorText.isNetwork(e) -> ErrorText.OFFLINE
            else -> "Could not save your profile. Try again."
        }
    }
}
