package com.rynance.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.prefs.UserPreferences
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.repo.AuthRepository
import com.rynance.app.domain.model.BaseUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isRegister: Boolean = false,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val occupation: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val baseUrl: String = "",
    val serverStatus: String? = null,
    val testingServer: Boolean = false,
) {
    val emailError: String?
        get() = if (email.isNotBlank() && !email.contains('@')) "Enter a valid email" else null
    val passwordError: String?
        get() = if (isRegister && password.isNotEmpty() && password.length < 8) "At least 8 characters" else null
    val canSubmit: Boolean
        get() = !loading && email.contains('@') && password.isNotEmpty() &&
            (!isRegister || (password.length >= 8 && name.isNotBlank()))
}

class AuthViewModel(
    private val auth: AuthRepository,
    private val prefs: UserPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.effectiveBaseUrl.collect { url -> _state.update { it.copy(baseUrl = url) } }
        }
    }

    fun setMode(register: Boolean) = _state.update { it.copy(isRegister = register, error = null) }
    fun onEmail(v: String) = _state.update { it.copy(email = v.trim(), error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, error = null) }
    fun onName(v: String) = _state.update { it.copy(name = v, error = null) }
    fun onOccupation(v: String) = _state.update { it.copy(occupation = v, error = null) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = if (s.isRegister) {
                auth.register(s.email, s.password, s.name, s.occupation)
            } else {
                auth.login(s.email, s.password)
            }
            // On success the token lands in DataStore and RynanceRoot switches to the app.
            _state.update {
                it.copy(
                    loading = false,
                    error = (result as? ApiResult.Failure)?.error?.message,
                    password = if (result is ApiResult.Success) "" else it.password,
                )
            }
        }
    }

    /** Returns false when the address is not a valid URL. */
    fun saveBaseUrl(raw: String): Boolean {
        val normalized = if (raw.isBlank()) null else (BaseUrl.normalize(raw) ?: return false)
        viewModelScope.launch {
            prefs.setBaseUrlOverride(normalized)
            _state.update { it.copy(serverStatus = null) }
        }
        return true
    }

    fun testServer() {
        _state.update { it.copy(testingServer = true, serverStatus = null) }
        viewModelScope.launch {
            val status = when (val r = auth.checkHealth()) {
                is ApiResult.Success -> "Connected · API v${r.data}"
                is ApiResult.Failure -> r.error.message
            }
            _state.update { it.copy(testingServer = false, serverStatus = status) }
        }
    }
}
