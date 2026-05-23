package com.example.luxuryhotelmanager.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.luxuryhotelmanager.data.entity.UserEntity
import com.example.luxuryhotelmanager.data.entity.UserRole
import com.example.luxuryhotelmanager.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginState(
    val isLoading: Boolean = false, val error: String? = null,
    val currentUser: UserEntity? = null, val isLoggedIn: Boolean = false,
    val changePasswordSuccess: Boolean = false, val changePasswordError: String? = null
)

class AuthViewModel(private val userRepository: UserRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()

    // Session timeout: 5 minutes in milliseconds
    private val SESSION_TIMEOUT_MS = 5 * 60 * 1000L
    private var lastActivityTime: Long = System.currentTimeMillis()

    init { viewModelScope.launch { ensureDefaultAdmin() } }

    private suspend fun ensureDefaultAdmin() {
        if (userRepository.getUserCount() == 0) {
            userRepository.createUser("admin", "admin123", "Hotel Admin", UserRole.ADMIN)
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val user = userRepository.login(username, password)
            _state.value = if (user != null) {
                lastActivityTime = System.currentTimeMillis()
                _state.value.copy(isLoading = false, currentUser = user, isLoggedIn = true)
            } else {
                _state.value.copy(isLoading = false, error = "Invalid credentials")
            }
        }
    }

    fun logout() { _state.value = LoginState() }

    /** Call this whenever the user interacts with the app */
    fun onUserActivity() {
        lastActivityTime = System.currentTimeMillis()
    }

    /** Returns true if the session has expired */
    fun checkSessionTimeout(): Boolean {
        if (!_state.value.isLoggedIn) return false
        val elapsed = System.currentTimeMillis() - lastActivityTime
        return elapsed >= SESSION_TIMEOUT_MS
    }

    fun changePassword(oldPassword: String, newPassword: String) {
        viewModelScope.launch {
            val currentUser = _state.value.currentUser ?: return@launch
            _state.value = _state.value.copy(changePasswordError = null, changePasswordSuccess = false)
            // Verify old password
            val verified = userRepository.login(currentUser.username, oldPassword)
            if (verified == null) {
                _state.value = _state.value.copy(changePasswordError = "Current password is incorrect")
                return@launch
            }
            if (newPassword.length < 6) {
                _state.value = _state.value.copy(changePasswordError = "New password must be at least 6 characters")
                return@launch
            }
            val updated = currentUser.copy(passwordHash = userRepository.hashPassword(newPassword))
            userRepository.updateUser(updated)
            _state.value = _state.value.copy(changePasswordSuccess = true, currentUser = updated)
        }
    }

    fun clearChangePasswordState() {
        _state.value = _state.value.copy(changePasswordSuccess = false, changePasswordError = null)
    }

    class Factory(private val repo: UserRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(repo) as T
    }
}
