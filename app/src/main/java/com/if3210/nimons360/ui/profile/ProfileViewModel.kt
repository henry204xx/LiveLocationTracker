package com.if3210.nimons360.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.repository.AuthRepository
import com.if3210.nimons360.data.repository.ProfileRepository
import com.if3210.nimons360.model.UserInfo
import com.if3210.nimons360.util.Result
import com.if3210.nimons360.util.toAvatarInitial
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val _events = MutableSharedFlow<ProfileEvent>()
    private val _uiState = MutableStateFlow(ProfileUiState())
    val events: SharedFlow<ProfileEvent> = _events.asSharedFlow()
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        if (_uiState.value.isProfileLoading || _uiState.value.isRefreshing) {
            return
        }

        fetchProfile(isRefresh = false)
    }

    fun refresh() {
        if (_uiState.value.isProfileLoading || _uiState.value.isRefreshing || _uiState.value.isUpdatingProfile || _uiState.value.isLoggingOut) {
            return
        }

        fetchProfile(isRefresh = true)
    }

    private fun fetchProfile(isRefresh: Boolean) {

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProfileLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    errorMessage = null,
                )
            }

            when (val result = profileRepository.getProfile()) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isProfileLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            fullName = result.data.fullName,
                            email = result.data.email,
                            avatarInitial = avatarInitialFrom(result.data),
                        )
                    }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isProfileLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                        )
                    }
                }

                Result.Loading -> {
                    _uiState.update {
                        it.copy(
                            isProfileLoading = !isRefresh,
                            isRefreshing = isRefresh,
                        )
                    }
                }
            }
        }
    }

    fun updateProfileName(fullName: String) {
        if (_uiState.value.isUpdatingProfile || _uiState.value.isLoggingOut) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingProfile = true, errorMessage = null) }

            when (val result = profileRepository.updateProfile(fullName)) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingProfile = false,
                            errorMessage = null,
                            fullName = result.data.fullName,
                            email = result.data.email,
                            avatarInitial = avatarInitialFrom(result.data),
                        )
                    }
                    _events.emit(ProfileEvent.ProfileUpdated)
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isUpdatingProfile = false,
                            errorMessage = result.message,
                        )
                    }
                }

                Result.Loading -> {
                    _uiState.update { it.copy(isUpdatingProfile = true) }
                }
            }
        }
    }

    fun logout() {
        if (_uiState.value.isLoggingOut || _uiState.value.isUpdatingProfile) {
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true, errorMessage = null) }

            when (val result = authRepository.logout()) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoggingOut = false, errorMessage = null) }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoggingOut = false,
                            errorMessage = result.message,
                        )
                    }
                }

                Result.Loading -> {
                    _uiState.update { it.copy(isLoggingOut = true) }
                }
            }
        }
    }

    private fun avatarInitialFrom(userInfo: UserInfo): String {
        return userInfo.fullName.toAvatarInitial()
    }
}

sealed interface ProfileEvent {
    data object ProfileUpdated : ProfileEvent
}

data class ProfileUiState(
    val isProfileLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isUpdatingProfile: Boolean = false,
    val isLoggingOut: Boolean = false,
    val fullName: String = "",
    val email: String = "",
    val avatarInitial: String = "-",
    val errorMessage: String? = null,
)