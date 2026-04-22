package com.if3210.nimons360.ui.familydetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.data.repository.ProfileRepository
import com.if3210.nimons360.di.IoDispatcher
import com.if3210.nimons360.model.FamilyDetail
import com.if3210.nimons360.model.MemberInfo
import com.if3210.nimons360.model.UserInfo
import com.if3210.nimons360.util.Result
import com.if3210.nimons360.util.toAvatarInitial
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val SAVED_STATE_KEY_JOIN_CODE = "family_detail_join_code"
private const val SAVED_STATE_KEY_ACTIVE_DIALOG = "family_detail_active_dialog"
private const val SAVED_STATE_KEY_MEMBERSHIP_OVERRIDE = "family_detail_membership_override"
private const val SAVED_STATE_KEY_RESULT_SENT = "family_detail_result_sent"
private const val SAVED_STATE_KEY_AUTO_JOIN_CONSUMED = "family_detail_auto_join_consumed"
private const val SAVED_STATE_KEY_CREATE_FAMILY_SUCCESS_SHOWN = "family_detail_create_family_success_shown"

private const val ACTIVE_DIALOG_NONE = "none"
private const val ACTIVE_DIALOG_JOIN = "join"
private const val ACTIVE_DIALOG_LEAVE = "leave"

@HiltViewModel
class FamilyDetailViewModel @Inject constructor(
    private val familyRepository: FamilyRepository,
    private val profileRepository: ProfileRepository,
    private val savedStateHandle: SavedStateHandle,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val familyId: Int = savedStateHandle[ARG_FAMILY_ID] ?: 0
    private val source: FamilyDetailEntrySource = FamilyDetailEntrySource.fromRawValue(savedStateHandle[ARG_ENTRY_SOURCE])
    private val openJoinOnEnter: Boolean = savedStateHandle[ARG_OPEN_JOIN_ON_ENTER] ?: false

    private val _uiState = MutableStateFlow(
        FamilyDetailUiState(
            familyId = familyId,
            source = source,
            isLoading = false,
        ),
    )
    val uiState: StateFlow<FamilyDetailUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<FamilyDetailEffect>()
    val effects: SharedFlow<FamilyDetailEffect> = _effects.asSharedFlow()

    private var familyDetailCache: FamilyDetail? = null
    private var profileCache: UserInfo? = null

    init {
        loadFamilyDetail(isRefresh = false)
    }

    fun refresh() {
        loadFamilyDetail(isRefresh = true)
    }

    fun onPendingSnackbarConsumed() {
        if (uiState.value.pendingSnackbarMessage.isNullOrBlank()) {
            return
        }
        _uiState.update { it.copy(pendingSnackbarMessage = null) }
    }

    fun onBackClick() {
        Timber.tag(TAG).i(
            "event=family_detail_back_pressed family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            familyId,
            source.name.lowercase(Locale.US),
            uiState.value.isMember,
            uiState.value.members.size,
            !uiState.value.familyCode.isNullOrBlank(),
        )
        viewModelScope.launch {
            _effects.emit(FamilyDetailEffect.NavigateBack)
        }
    }

    fun onCopyCodeClick() {
        if (uiState.value.familyCode.isNullOrBlank()) {
            Timber.tag(TAG).w(
                "event=family_detail_copy_code_failed family_id=%d source=%s membership=%s member_count=%d has_code=false error_kind=missing_family_code",
                familyId,
                source.name.lowercase(Locale.US),
                uiState.value.isMember,
                uiState.value.members.size,
            )
            viewModelScope.launch {
                _effects.emit(FamilyDetailEffect.ShowSnackbar(COPY_FAMILY_CODE_FAILED_MESSAGE))
            }
            return
        }

        Timber.tag(TAG).i(
            "event=family_detail_copy_code_success family_id=%d source=%s membership=%s member_count=%d has_code=true",
            familyId,
            source.name.lowercase(Locale.US),
            uiState.value.isMember,
            uiState.value.members.size,
        )
        viewModelScope.launch {
            _effects.emit(FamilyDetailEffect.ShowSnackbar(COPY_FAMILY_CODE_SUCCESS_MESSAGE))
        }
    }

    fun onJoinClick() {
        savedStateHandle[SAVED_STATE_KEY_ACTIVE_DIALOG] = ACTIVE_DIALOG_JOIN
        _uiState.update {
            it.copy(
                dialogState = FamilyDetailDialogState.Join(
                    code = savedStateHandle[SAVED_STATE_KEY_JOIN_CODE] ?: "",
                    helperText = DEFAULT_JOIN_HELPER_TEXT,
                    isError = false,
                    isSubmitting = false,
                ),
            )
        }
        Timber.tag(TAG).i(
            "event=family_detail_join_modal_opened family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            familyId,
            source.name.lowercase(Locale.US),
            uiState.value.isMember,
            uiState.value.members.size,
            !uiState.value.familyCode.isNullOrBlank(),
        )
    }

    fun onJoinCodeChanged(rawValue: String) {
        val currentDialog = uiState.value.dialogState as? FamilyDetailDialogState.Join ?: return
        val normalized = normalizeJoinCode(rawValue)
        savedStateHandle[SAVED_STATE_KEY_JOIN_CODE] = normalized
        _uiState.update {
            it.copy(
                dialogState = currentDialog.copy(
                    code = normalized,
                    helperText = if (currentDialog.isError) DEFAULT_JOIN_HELPER_TEXT else currentDialog.helperText,
                    isError = false,
                ),
            )
        }
    }

    fun dismissJoinDialog() {
        savedStateHandle[SAVED_STATE_KEY_ACTIVE_DIALOG] = ACTIVE_DIALOG_NONE
        _uiState.update { it.copy(dialogState = FamilyDetailDialogState.None) }
    }

    fun dismissLeaveDialog() {
        savedStateHandle[SAVED_STATE_KEY_ACTIVE_DIALOG] = ACTIVE_DIALOG_NONE
        _uiState.update { it.copy(dialogState = FamilyDetailDialogState.None) }
    }

    fun onLeaveClick() {
        savedStateHandle[SAVED_STATE_KEY_ACTIVE_DIALOG] = ACTIVE_DIALOG_LEAVE
        _uiState.update {
            it.copy(
                dialogState = FamilyDetailDialogState.Leave(
                    isSubmitting = false,
                    errorMessage = null,
                ),
            )
        }
        Timber.tag(TAG).i(
            "event=family_detail_leave_modal_opened family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            familyId,
            source.name.lowercase(Locale.US),
            uiState.value.isMember,
            uiState.value.members.size,
            !uiState.value.familyCode.isNullOrBlank(),
        )
    }

    fun submitJoin() {
        val currentDialog = uiState.value.dialogState as? FamilyDetailDialogState.Join ?: return
        if (currentDialog.isSubmitting) {
            return
        }

        val normalizedCode = normalizeJoinCode(currentDialog.code)
        val validationMessage = validateJoinCode(normalizedCode)
        if (validationMessage != null) {
            savedStateHandle[SAVED_STATE_KEY_JOIN_CODE] = normalizedCode
            _uiState.update {
                it.copy(
                    dialogState = currentDialog.copy(
                        code = normalizedCode,
                        helperText = validationMessage,
                        isError = true,
                        isSubmitting = false,
                    ),
                )
            }
            return
        }

        savedStateHandle[SAVED_STATE_KEY_JOIN_CODE] = normalizedCode
        _uiState.update {
            it.copy(
                dialogState = currentDialog.copy(
                    code = normalizedCode,
                    helperText = DEFAULT_JOIN_HELPER_TEXT,
                    isError = false,
                    isSubmitting = true,
                ),
            )
        }

        Timber.tag(TAG).i(
            "event=family_detail_join_submit_start family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            familyId,
            source.name.lowercase(Locale.US),
            uiState.value.isMember,
            uiState.value.members.size,
            !uiState.value.familyCode.isNullOrBlank(),
        )

        viewModelScope.launch {
            when (val result = withContext(ioDispatcher) { familyRepository.joinFamily(familyId, normalizedCode) }) {
                is Result.Success -> {
                    savedStateHandle[SAVED_STATE_KEY_MEMBERSHIP_OVERRIDE] = true
                    savedStateHandle[SAVED_STATE_KEY_ACTIVE_DIALOG] = ACTIVE_DIALOG_NONE
                    savedStateHandle[SAVED_STATE_KEY_JOIN_CODE] = ""
                    _uiState.update {
                        it.copy(
                            isMember = true,
                            dialogState = FamilyDetailDialogState.None,
                        )
                    }
                    publishMembershipChangedOnce()
                    Timber.tag(TAG).i(
                        "event=family_detail_join_submit_success family_id=%d source=%s membership=true member_count=%d has_code=%s",
                        familyId,
                        source.name.lowercase(Locale.US),
                        uiState.value.members.size,
                        !uiState.value.familyCode.isNullOrBlank(),
                    )
                    _effects.emit(FamilyDetailEffect.ShowSnackbar(JOIN_SUCCESS_MESSAGE))
                    loadFamilyDetail(isRefresh = true)
                }

                is Result.Error -> {
                    Timber.tag(TAG).e(
                        result.exception,
                        "event=family_detail_join_submit_failed family_id=%d source=%s membership=%s member_count=%d has_code=%s error_kind=join_failed",
                        familyId,
                        source.name.lowercase(Locale.US),
                        uiState.value.isMember,
                        uiState.value.members.size,
                        !uiState.value.familyCode.isNullOrBlank(),
                    )
                    _uiState.update {
                        it.copy(
                            dialogState = FamilyDetailDialogState.Join(
                                code = normalizedCode,
                                helperText = INVALID_JOIN_HELPER_TEXT,
                                isError = true,
                                isSubmitting = false,
                            ),
                            inlineMessage = null,
                        )
                    }
                }

                Result.Loading -> Unit
            }
        }
    }

    fun submitLeave() {
        val currentDialog = uiState.value.dialogState as? FamilyDetailDialogState.Leave ?: return
        if (currentDialog.isSubmitting) {
            return
        }

        _uiState.update {
            it.copy(
                dialogState = currentDialog.copy(
                    isSubmitting = true,
                    errorMessage = null,
                ),
            )
        }

        Timber.tag(TAG).i(
            "event=family_detail_leave_submit_start family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            familyId,
            source.name.lowercase(Locale.US),
            uiState.value.isMember,
            uiState.value.members.size,
            !uiState.value.familyCode.isNullOrBlank(),
        )

        viewModelScope.launch {
            when (val result = withContext(ioDispatcher) { familyRepository.leaveFamily(familyId) }) {
                is Result.Success -> {
                    savedStateHandle[SAVED_STATE_KEY_MEMBERSHIP_OVERRIDE] = false
                    savedStateHandle[SAVED_STATE_KEY_ACTIVE_DIALOG] = ACTIVE_DIALOG_NONE
                    _uiState.update {
                        it.copy(
                            isMember = false,
                            familyCode = null,
                            dialogState = FamilyDetailDialogState.None,
                        )
                    }
                    publishMembershipChangedOnce()
                    Timber.tag(TAG).i(
                        "event=family_detail_leave_submit_success family_id=%d source=%s membership=false member_count=%d has_code=false",
                        familyId,
                        source.name.lowercase(Locale.US),
                        uiState.value.members.size,
                    )
                    _effects.emit(FamilyDetailEffect.ShowSnackbar(LEAVE_SUCCESS_MESSAGE))
                    loadFamilyDetail(isRefresh = true)
                }

                is Result.Error -> {
                    Timber.tag(TAG).e(
                        result.exception,
                        "event=family_detail_leave_submit_failed family_id=%d source=%s membership=%s member_count=%d has_code=%s error_kind=leave_failed",
                        familyId,
                        source.name.lowercase(Locale.US),
                        uiState.value.isMember,
                        uiState.value.members.size,
                        !uiState.value.familyCode.isNullOrBlank(),
                    )
                    _uiState.update {
                        it.copy(
                            dialogState = FamilyDetailDialogState.Leave(
                                isSubmitting = false,
                                errorMessage = result.message.ifBlank { LEAVE_FAILED_MESSAGE },
                            ),
                        )
                    }
                }

                Result.Loading -> Unit
            }
        }
    }

    private fun loadFamilyDetail(isRefresh: Boolean) {
        val current = uiState.value
        if (current.isLoading || current.isRefreshing) {
            return
        }

        _uiState.update {
            it.copy(
                isLoading = !isRefresh && !current.hasLoadedContent,
                isRefreshing = isRefresh && current.hasLoadedContent,
                fatalErrorMessage = null,
                inlineMessage = null,
            )
        }

        Timber.tag(TAG).i(
            "event=family_detail_load_start family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            familyId,
            source.name.lowercase(Locale.US),
            current.isMember,
            current.members.size,
            !current.familyCode.isNullOrBlank(),
        )

        viewModelScope.launch {
            val previousState = uiState.value
            val (detailResult, profileResult) = withContext(ioDispatcher) {
                supervisorScope {
                    val detailDeferred = async { familyRepository.getFamilyDetail(familyId) }
                    val profileDeferred = async { profileRepository.getProfile() }
                    detailDeferred.await() to profileDeferred.await()
                }
            }

            when (detailResult) {
                is Result.Success -> {
                    familyDetailCache = detailResult.data
                    profileCache = (profileResult as? Result.Success)?.data ?: profileCache

                    if (profileResult is Result.Error) {
                        Timber.tag(TAG).w(
                            profileResult.exception,
                            "event=family_detail_load_partial family_id=%d source=%s membership=%s member_count=%d has_code=%s error_kind=profile_fetch_failed",
                            familyId,
                            source.name.lowercase(Locale.US),
                            resolveMembership(detailResult.data, source),
                            detailResult.data.members.size,
                            !detailResult.data.familyCode.isNullOrBlank(),
                        )
                    }

                    _uiState.value = detailResult.data.toUiState(
                        source = source,
                        currentUser = profileCache,
                        dialogState = restoredDialogState(),
                    ).copy(
                        isLoading = false,
                        isRefreshing = false,
                        fatalErrorMessage = null,
                        inlineMessage = if (profileResult is Result.Error) {
                            PROFILE_PARTIAL_ERROR_MESSAGE
                        } else {
                            null
                        },
                        pendingSnackbarMessage = consumeCreateFamilySuccessMessage(),
                        hasLoadedContent = true,
                    )

                    maybeAutoOpenJoinDialog()

                    Timber.tag(TAG).i(
                        "event=family_detail_load_success family_id=%d source=%s membership=%s member_count=%d has_code=%s",
                        familyId,
                        source.name.lowercase(Locale.US),
                        uiState.value.isMember,
                        uiState.value.members.size,
                        !uiState.value.familyCode.isNullOrBlank(),
                    )
                }

                is Result.Error -> {
                    val hasCachedContent = previousState.hasLoadedContent && familyDetailCache != null
                    if (hasCachedContent) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                inlineMessage = FAMILY_DETAIL_PARTIAL_ERROR_MESSAGE,
                            )
                        }
                        Timber.tag(TAG).w(
                            detailResult.exception,
                            "event=family_detail_load_partial family_id=%d source=%s membership=%s member_count=%d has_code=%s error_kind=family_detail_fetch_failed",
                            familyId,
                            source.name.lowercase(Locale.US),
                            previousState.isMember,
                            previousState.members.size,
                            !previousState.familyCode.isNullOrBlank(),
                        )
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                fatalErrorMessage = detailResult.message.ifBlank { FAMILY_DETAIL_FATAL_ERROR_MESSAGE },
                                hasLoadedContent = false,
                            )
                        }
                        Timber.tag(TAG).e(
                            detailResult.exception,
                            "event=family_detail_load_fatal family_id=%d source=%s membership=%s member_count=%d has_code=%s error_kind=family_detail_fetch_failed",
                            familyId,
                            source.name.lowercase(Locale.US),
                            previousState.isMember,
                            previousState.members.size,
                            !previousState.familyCode.isNullOrBlank(),
                        )
                    }
                }

                Result.Loading -> Unit
            }
        }
    }

    private fun maybeAutoOpenJoinDialog() {
        val dialogRawValue = savedStateHandle.get<String>(SAVED_STATE_KEY_ACTIVE_DIALOG)
        if (dialogRawValue == ACTIVE_DIALOG_JOIN) {
            onJoinClick()
            return
        }

        if (dialogRawValue == ACTIVE_DIALOG_LEAVE) {
            onLeaveClick()
            return
        }

        val autoJoinConsumed = savedStateHandle[SAVED_STATE_KEY_AUTO_JOIN_CONSUMED] ?: false
        if (openJoinOnEnter && !uiState.value.isMember && dialogRawValue == null && !autoJoinConsumed) {
            savedStateHandle[SAVED_STATE_KEY_AUTO_JOIN_CONSUMED] = true
            onJoinClick()
        }
    }

    private fun restoredDialogState(): FamilyDetailDialogState {
        return when (savedStateHandle.get<String>(SAVED_STATE_KEY_ACTIVE_DIALOG)) {
            ACTIVE_DIALOG_JOIN -> FamilyDetailDialogState.Join(
                code = savedStateHandle[SAVED_STATE_KEY_JOIN_CODE] ?: "",
            )

            ACTIVE_DIALOG_LEAVE -> FamilyDetailDialogState.Leave()
            else -> FamilyDetailDialogState.None
        }
    }

    private suspend fun publishMembershipChangedOnce() {
        val resultAlreadySent = savedStateHandle[SAVED_STATE_KEY_RESULT_SENT] ?: false
        if (!resultAlreadySent) {
            savedStateHandle[SAVED_STATE_KEY_RESULT_SENT] = true
            _effects.emit(
                FamilyDetailEffect.PublishMembershipChanged(
                    familyId = familyId,
                    membershipChanged = true,
                ),
            )
        }
    }

    private fun FamilyDetail.toUiState(
        source: FamilyDetailEntrySource,
        currentUser: UserInfo?,
        dialogState: FamilyDetailDialogState,
    ): FamilyDetailUiState {
        val resolvedIsMember = resolveMembership(this, source)
        return FamilyDetailUiState(
            familyId = id,
            source = source,
            isLoading = false,
            isRefreshing = false,
            isMember = resolvedIsMember,
            familyName = name,
            familyIconEmoji = "\uD83C\uDFE0",
            familyIconUrl = iconUrl,
            memberCountText = memberCountLabel(members.size),
            createdLabel = createdAt.toCreatedLabel(),
            familyCode = familyCode.takeUnless { it.isNullOrBlank() },
            members = members.mapIndexed { index, member ->
                member.toUiModel(
                    index = index,
                    currentUserEmail = currentUser?.email,
                )
            },
            dialogState = dialogState,
            fatalErrorMessage = null,
            inlineMessage = null,
            hasLoadedContent = true,
        )
    }

    private fun resolveMembership(
        detail: FamilyDetail,
        source: FamilyDetailEntrySource,
    ): Boolean {
        val override = savedStateHandle.get<Boolean?>(SAVED_STATE_KEY_MEMBERSHIP_OVERRIDE)
        if (override != null) {
            return override
        }
        return detail.isMember ?: if (!detail.familyCode.isNullOrBlank()) {
            true
        } else {
            when (source) {
                FamilyDetailEntrySource.HOME_MY_FAMILY -> true
                FamilyDetailEntrySource.CREATE_FAMILY -> true
                FamilyDetailEntrySource.HOME_DISCOVER_ROW,
                FamilyDetailEntrySource.HOME_DISCOVER_JOIN,
                FamilyDetailEntrySource.FAMILIES_LIST,
                -> false
            }
        }
    }

    private fun consumeCreateFamilySuccessMessage(): String? {
        if (source != FamilyDetailEntrySource.CREATE_FAMILY) {
            return null
        }
        val alreadyShown = savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_SUCCESS_SHOWN] ?: false
        if (alreadyShown) {
            return null
        }
        savedStateHandle[SAVED_STATE_KEY_CREATE_FAMILY_SUCCESS_SHOWN] = true
        return CREATE_FAMILY_SUCCESS_MESSAGE
    }

    private fun MemberInfo.toUiModel(
        index: Int,
        currentUserEmail: String?,
    ): FamilyMemberUiModel {
        return FamilyMemberUiModel(
            id = id,
            name = fullName,
            email = email,
            avatarLabel = fullName.toAvatarInitial(),
            avatarTone = avatarToneAt(index),
            isYou = !currentUserEmail.isNullOrBlank() && email.equals(currentUserEmail, ignoreCase = true),
        )
    }

    private fun avatarToneAt(index: Int): FamilyMemberAvatarTone {
        val palette = FamilyMemberAvatarTone.entries
        return palette[index.mod(palette.size)]
    }

    private fun normalizeJoinCode(value: String): String {
        return value.uppercase(Locale.US)
            .replace(JOIN_CODE_SANITIZE_REGEX, "")
            .take(MAX_JOIN_CODE_INPUT_LENGTH)
    }

    private fun validateJoinCode(code: String): String? {
        if (code.isBlank()) {
            return DEFAULT_JOIN_HELPER_TEXT
        }
        if (code.length !in MIN_JOIN_CODE_LENGTH..MAX_JOIN_CODE_LENGTH) {
            return INVALID_JOIN_HELPER_TEXT
        }
        if (!JOIN_CODE_REGEX.matches(code)) {
            return INVALID_JOIN_HELPER_TEXT
        }
        return null
    }

    private fun memberCountLabel(count: Int): String {
        return if (count == 1) {
            "1 member"
        } else {
            "$count members"
        }
    }

    private fun String?.toCreatedLabel(): String {
        if (this.isNullOrBlank()) {
            return ""
        }

        val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)

        return runCatching {
            "Created ${Instant.parse(this).atOffset(OffsetDateTime.now().offset).format(monthYearFormatter)}"
        }.recoverCatching {
            "Created ${OffsetDateTime.parse(this).format(monthYearFormatter)}"
        }.getOrDefault("")
    }

    companion object {
        private const val TAG = "FamilyDetailViewModel"
        private const val MIN_JOIN_CODE_LENGTH = 6
        private const val MAX_JOIN_CODE_LENGTH = 6
        private const val MAX_JOIN_CODE_INPUT_LENGTH = 6
        private val JOIN_CODE_REGEX = Regex("^[A-Z0-9]+$")
        private val JOIN_CODE_SANITIZE_REGEX = Regex("[^A-Z0-9]")

        private const val FAMILY_DETAIL_PARTIAL_ERROR_MESSAGE = "Couldn't refresh family detail. Showing the latest available data."
        private const val FAMILY_DETAIL_FATAL_ERROR_MESSAGE = "Could not load family detail right now."
        private const val PROFILE_PARTIAL_ERROR_MESSAGE = "Couldn't identify the active profile. Showing family detail without member highlighting."
        private const val COPY_FAMILY_CODE_SUCCESS_MESSAGE = "Family code copied"
        private const val COPY_FAMILY_CODE_FAILED_MESSAGE = "Could not copy family code"
        private const val JOIN_SUCCESS_MESSAGE = "Joined family successfully"
        private const val LEAVE_SUCCESS_MESSAGE = "You left the family"
        private const val LEAVE_FAILED_MESSAGE = "Failed to leave family. Please try again."
        private const val CREATE_FAMILY_SUCCESS_MESSAGE = "Family created successfully."
    }
}
