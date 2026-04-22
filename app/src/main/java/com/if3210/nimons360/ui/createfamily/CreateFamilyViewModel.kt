package com.if3210.nimons360.ui.createfamily

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.di.IoDispatcher
import com.if3210.nimons360.util.Result
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@HiltViewModel
class CreateFamilyViewModel @Inject constructor(
    private val familyRepository: FamilyRepository,
    private val savedStateHandle: SavedStateHandle,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        buildCreateFamilyUiState(
            name = currentName(),
            selectedIconUrl = currentSelectedIconUrl(),
            hasNameBeenTouched = hasNameBeenTouched(),
            isDiscardDialogVisible = isDiscardDialogVisible(),
            submissionStatus = CreateFamilySubmissionStatus.Idle,
            hasUnsavedChanges = hasUnsavedChanges(),
        ),
    )
    val uiState: StateFlow<CreateFamilyUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<CreateFamilyEffect>()
    val effects: SharedFlow<CreateFamilyEffect> = _effects.asSharedFlow()

    private var submissionStatus: CreateFamilySubmissionStatus = CreateFamilySubmissionStatus.Idle

    init {
        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_SELECTED_ICON_URL] = currentSelectedIconUrl()
        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_HAS_UNSAVED_CHANGES] = hasUnsavedChanges()
        refreshUiState()
    }

    fun onNameChanged(rawValue: String) {
        if (submissionStatus is CreateFamilySubmissionStatus.Submitting) return

        val didMarkUnsavedChanges = markHasUnsavedChanges()
        val sanitizedValue = sanitizeCreateFamilyNameInput(rawValue)
        if (sanitizedValue == currentName()) {
            if (didMarkUnsavedChanges) {
                refreshUiState()
            }
            return
        }

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_NAME] = sanitizedValue
        refreshUiState()
    }

    fun onNameFieldBlur() {
        if (hasNameBeenTouched()) {
            refreshUiState()
            return
        }

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_NAME_TOUCHED] = true
        refreshUiState()
    }

    fun onIconSelected(iconUrl: String) {
        if (submissionStatus is CreateFamilySubmissionStatus.Submitting) return

        val didMarkUnsavedChanges = markHasUnsavedChanges()
        val sanitizedIconUrl = sanitizeCreateFamilySelectedIconUrl(iconUrl)
        if (sanitizedIconUrl == currentSelectedIconUrl()) {
            if (didMarkUnsavedChanges) {
                refreshUiState()
            }
            return
        }

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_SELECTED_ICON_URL] = sanitizedIconUrl
        refreshUiState()

        Timber.tag(TAG).i(
            "event=create_family_icon_selected icon_index=%d is_dirty=%s",
            createFamilyIconIndex(sanitizedIconUrl),
            uiState.value.isDirty,
        )
    }

    fun onCancelRequested() {
        if (submissionStatus is CreateFamilySubmissionStatus.Submitting) return

        if (uiState.value.isDirty) {
            if (!isDiscardDialogVisible()) {
                savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE] = true
                refreshUiState()
                Timber.tag(TAG).i(
                    "event=create_family_discard_opened name_length=%d icon_index=%d is_dirty=%s",
                    uiState.value.name.trim().length,
                    createFamilyIconIndex(uiState.value.selectedIconUrl),
                    uiState.value.isDirty,
                )
            }
            return
        }

        viewModelScope.launch {
            _effects.emit(CreateFamilyEffect.NavigateBack)
        }
    }

    fun onKeepEditing() {
        onDiscardDismiss()
    }

    fun onDiscardDismiss() {
        if (!isDiscardDialogVisible()) {
            return
        }

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE] = false
        refreshUiState()
    }

    fun onDiscardConfirmed() {
        if (submissionStatus is CreateFamilySubmissionStatus.Submitting) return

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE] = false
        refreshUiState()

        viewModelScope.launch {
            _effects.emit(CreateFamilyEffect.NavigateBack)
        }
    }

    fun onSubmit() {
        if (submissionStatus is CreateFamilySubmissionStatus.Submitting) return

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_NAME_TOUCHED] = true
        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE] = false
        refreshUiState()

        val state = uiState.value
        if (!state.canSubmit) {
            return
        }

        submissionStatus = CreateFamilySubmissionStatus.Submitting
        refreshUiState()

        Timber.tag(TAG).i(
            "event=create_family_submit_start name_length=%d icon_index=%d is_dirty=%s",
            state.name.trim().length,
            createFamilyIconIndex(state.selectedIconUrl),
            state.isDirty,
        )

        viewModelScope.launch {
            when (
                val result = withContext(ioDispatcher) {
                    familyRepository.createFamily(
                        name = state.name,
                        iconUrl = state.selectedIconUrl,
                    )
                }
            ) {
                is Result.Success -> {
                    submissionStatus = CreateFamilySubmissionStatus.Succeeded
                    refreshUiState()
                    Timber.tag(TAG).i(
                        "event=create_family_submit_success family_id=%d icon_index=%d",
                        result.data.id,
                        createFamilyIconIndex(state.selectedIconUrl),
                    )
                    _effects.emit(CreateFamilyEffect.NavigateToCreatedFamily(result.data.id))
                }

                is Result.Error -> {
                    submissionStatus = CreateFamilySubmissionStatus.Failed(CREATE_FAMILY_SUBMIT_ERROR_MESSAGE)
                    refreshUiState()
                    Timber.tag(TAG).e(
                        result.exception,
                        "event=create_family_submit_failed name_length=%d icon_index=%d error_kind=create_family_failed",
                        state.name.trim().length,
                        createFamilyIconIndex(state.selectedIconUrl),
                    )
                }

                Result.Loading -> Unit
            }
        }
    }

    fun onRetrySubmit() {
        if (submissionStatus is CreateFamilySubmissionStatus.Failed) {
            submissionStatus = CreateFamilySubmissionStatus.Idle
            refreshUiState()
        }
        onSubmit()
    }

    fun onDismissSubmitError() {
        if (submissionStatus !is CreateFamilySubmissionStatus.Failed) {
            return
        }
        submissionStatus = CreateFamilySubmissionStatus.Idle
        refreshUiState()
    }

    private fun refreshUiState() {
        _uiState.value = buildCreateFamilyUiState(
            name = currentName(),
            selectedIconUrl = currentSelectedIconUrl(),
            hasNameBeenTouched = hasNameBeenTouched(),
            isDiscardDialogVisible = isDiscardDialogVisible(),
            submissionStatus = submissionStatus,
            hasUnsavedChanges = hasUnsavedChanges(),
        )
    }

    private fun markHasUnsavedChanges(): Boolean {
        if (hasUnsavedChanges()) {
            return false
        }

        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_HAS_UNSAVED_CHANGES] = true
        return true
    }

    private fun currentName(): String {
        return sanitizeCreateFamilyNameInput(
            savedStateHandle.get<String>(SAVED_STATE_KEY_CREATE_FAMILY_NAME).orEmpty(),
        )
    }

    private fun currentSelectedIconUrl(): String {
        return sanitizeCreateFamilySelectedIconUrl(
            savedStateHandle.get<String>(SAVED_STATE_KEY_CREATE_FAMILY_SELECTED_ICON_URL),
        )
    }

    private fun hasNameBeenTouched(): Boolean {
        return savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_NAME_TOUCHED] ?: false
    }

    private fun isDiscardDialogVisible(): Boolean {
        return savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE] ?: false
    }

    private fun hasUnsavedChanges(): Boolean {
        return savedStateHandle.get<Boolean>(SAVED_STATE_KEY_CREATE_FAMILY_HAS_UNSAVED_CHANGES)
            ?: (currentName().isNotEmpty() || currentSelectedIconUrl() != DEFAULT_CREATE_FAMILY_ICON_URL)
    }

    companion object {
        private const val TAG = "CreateFamilyViewModel"
        private const val CREATE_FAMILY_SUBMIT_ERROR_MESSAGE = "Could not create family. Please try again."
    }
}
