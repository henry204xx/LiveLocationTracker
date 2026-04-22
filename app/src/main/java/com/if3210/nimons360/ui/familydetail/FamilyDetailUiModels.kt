package com.if3210.nimons360.ui.familydetail

import androidx.annotation.ColorRes
import androidx.compose.runtime.Immutable
import com.if3210.nimons360.R

@Immutable
data class FamilyDetailUiState(
    val familyId: Int = 0,
    val source: FamilyDetailEntrySource = FamilyDetailEntrySource.FAMILIES_LIST,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isMember: Boolean = false,
    val familyName: String = "",
    val familyIconEmoji: String = "\uD83C\uDFE0",
    val familyIconUrl: String = "",
    val memberCountText: String = "",
    val createdLabel: String = "",
    val familyCode: String? = null,
    val members: List<FamilyMemberUiModel> = emptyList(),
    val dialogState: FamilyDetailDialogState = FamilyDetailDialogState.None,
    val fatalErrorMessage: String? = null,
    val inlineMessage: String? = null,
    val pendingSnackbarMessage: String? = null,
    val hasLoadedContent: Boolean = false,
)

@Immutable
data class FamilyMemberUiModel(
    val id: Int?,
    val name: String,
    val email: String,
    val avatarLabel: String,
    val avatarTone: FamilyMemberAvatarTone,
    val isYou: Boolean,
)

enum class FamilyMemberAvatarTone(
    @get:ColorRes val colorRes: Int,
) {
    BLUE(R.color.color_21_101_192),
    RED(R.color.family_member_red),
    GREEN(R.color.family_member_green),
    ORANGE(R.color.family_member_orange),
    PURPLE(R.color.family_member_purple),
    TEAL(R.color.family_member_teal),
    ;
}

sealed interface FamilyDetailDialogState {
    data object None : FamilyDetailDialogState

    @Immutable
    data class Join(
        val code: String = "",
        val helperText: String = DEFAULT_JOIN_HELPER_TEXT,
        val isError: Boolean = false,
        val isSubmitting: Boolean = false,
    ) : FamilyDetailDialogState

    @Immutable
    data class Leave(
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null,
    ) : FamilyDetailDialogState
}

sealed interface FamilyDetailEffect {
    data class ShowSnackbar(val message: String) : FamilyDetailEffect

    data class PublishMembershipChanged(
        val familyId: Int,
        val membershipChanged: Boolean,
    ) : FamilyDetailEffect

    data object NavigateBack : FamilyDetailEffect
}

const val DEFAULT_JOIN_HELPER_TEXT = "Ask a member of the family for the code"
const val INVALID_JOIN_HELPER_TEXT = "Wrong Family Code!"
