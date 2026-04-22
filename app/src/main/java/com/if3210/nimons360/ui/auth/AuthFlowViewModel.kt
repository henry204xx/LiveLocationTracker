package com.if3210.nimons360.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.remote.AuthSessionEvents
import com.if3210.nimons360.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AuthFlowViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthFlowUiState())
    val uiState: StateFlow<AuthFlowUiState> = _uiState.asStateFlow()

    init {
        observeAuthToken()
        observeSessionExpiration()
    }

    private fun observeAuthToken() {
        viewModelScope.launch {
            authRepository.tokenFlow().collect { token ->
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        isAuthenticated = !token.isNullOrBlank(),
                    )
                }
            }
        }
    }

    private fun observeSessionExpiration() {
        viewModelScope.launch {
            AuthSessionEvents.sessionExpiredEvents.collect {
                authRepository.logout()
            }
        }
    }
}

data class AuthFlowUiState(
    val isCheckingAuth: Boolean = true,
    val isAuthenticated: Boolean = false,
)