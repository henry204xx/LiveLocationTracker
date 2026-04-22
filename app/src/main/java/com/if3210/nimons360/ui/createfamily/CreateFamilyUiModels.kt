package com.if3210.nimons360.ui.createfamily

import androidx.compose.runtime.Immutable
import com.if3210.nimons360.util.Constants

const val CREATE_FAMILY_RESULT_KEY = "create_family_result"
const val CREATE_FAMILY_RESULT_CREATED = "create_family_result_created"
const val CREATE_FAMILY_RESULT_FAMILY_ID = "create_family_result_family_id"

const val SAVED_STATE_KEY_CREATE_FAMILY_NAME = "create_family_name"
const val SAVED_STATE_KEY_CREATE_FAMILY_SELECTED_ICON_URL = "create_family_selected_icon_url"
const val SAVED_STATE_KEY_CREATE_FAMILY_NAME_TOUCHED = "create_family_name_touched"
const val SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE = "create_family_discard_visible"
const val SAVED_STATE_KEY_CREATE_FAMILY_HAS_UNSAVED_CHANGES = "create_family_has_unsaved_changes"

const val CREATE_FAMILY_MAX_NAME_LENGTH = 40

private const val DEFAULT_CREATE_FAMILY_ICON_INDEX = 0
private val CREATE_FAMILY_CONTROL_CHARACTER_REGEX = Regex("[\\p{Cntrl}]")
private val CREATE_FAMILY_ICON_LABELS = listOf(
    "House",
    "Family",
    "Camping",
    "School",
    "Sports",
    "Graduation",
    "Star",
    "Celebration",
)
private val CREATE_FAMILY_ICON_EMOJIS = listOf(
    "\uD83C\uDFE0",
    "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66",
    "\uD83C\uDFD5️",
    "\uD83C\uDFEB",
    "⚽",
    "\uD83C\uDF93",
    "\uD83C\uDF1F",
    "\uD83C\uDF89",
)

val DEFAULT_CREATE_FAMILY_ICON_URL: String = Constants.FAMILY_ICON_URLS[DEFAULT_CREATE_FAMILY_ICON_INDEX]

@Immutable
data class CreateFamilyIconOption(
    val index: Int,
    val iconUrl: String,
    val label: String,
    val contentDescription: String,
    val fallbackEmoji: String,
    val isSelected: Boolean,
)

@Immutable
data class CreateFamilyUiState(
    val name: String = "",
    val nameCount: Int = 0,
    val maxNameLength: Int = CREATE_FAMILY_MAX_NAME_LENGTH,
    val hasNameBeenTouched: Boolean = false,
    val isNameErrorVisible: Boolean = false,
    val selectedIconUrl: String = DEFAULT_CREATE_FAMILY_ICON_URL,
    val iconOptions: List<CreateFamilyIconOption> = defaultIconOptions(),
    val isDiscardDialogVisible: Boolean = false,
    val canSubmit: Boolean = false,
    val submissionStatus: CreateFamilySubmissionStatus = CreateFamilySubmissionStatus.Idle,
    val isDirty: Boolean = false,
) {
    val isSubmitting: Boolean
        get() = submissionStatus is CreateFamilySubmissionStatus.Submitting
}

sealed interface CreateFamilySubmissionStatus {
    data object Idle : CreateFamilySubmissionStatus

    data object Submitting : CreateFamilySubmissionStatus

    @Immutable
    data class Failed(val message: String) : CreateFamilySubmissionStatus

    data object Succeeded : CreateFamilySubmissionStatus
}

sealed interface CreateFamilyEffect {
    data object NavigateBack : CreateFamilyEffect

    data class NavigateToCreatedFamily(val familyId: Int) : CreateFamilyEffect
}

fun defaultIconOptions(
    selectedIconUrl: String = DEFAULT_CREATE_FAMILY_ICON_URL,
): List<CreateFamilyIconOption> {
    val sanitizedSelectedIconUrl = sanitizeCreateFamilySelectedIconUrl(selectedIconUrl)
    return Constants.FAMILY_ICON_URLS.mapIndexed { index, iconUrl ->
        val label = CREATE_FAMILY_ICON_LABELS[index]
        CreateFamilyIconOption(
            index = index,
            iconUrl = iconUrl,
            label = label,
            contentDescription = "$label icon",
            fallbackEmoji = CREATE_FAMILY_ICON_EMOJIS[index],
            isSelected = iconUrl == sanitizedSelectedIconUrl,
        )
    }
}

internal fun sanitizeCreateFamilyNameInput(rawValue: String): String {
    return rawValue
        .replace(CREATE_FAMILY_CONTROL_CHARACTER_REGEX, "")
        .take(CREATE_FAMILY_MAX_NAME_LENGTH)
}

internal fun sanitizeCreateFamilySelectedIconUrl(rawValue: String?): String {
    val normalizedValue = rawValue?.trim().orEmpty()
    return normalizedValue.takeIf { it in Constants.FAMILY_ICON_URLS } ?: DEFAULT_CREATE_FAMILY_ICON_URL
}

internal fun buildCreateFamilyUiState(
    name: String,
    selectedIconUrl: String,
    hasNameBeenTouched: Boolean,
    isDiscardDialogVisible: Boolean,
    submissionStatus: CreateFamilySubmissionStatus,
    hasUnsavedChanges: Boolean = false,
): CreateFamilyUiState {
    val sanitizedSelectedIconUrl = sanitizeCreateFamilySelectedIconUrl(selectedIconUrl)
    val trimmedName = name.trim()
    return CreateFamilyUiState(
        name = name,
        nameCount = name.length,
        maxNameLength = CREATE_FAMILY_MAX_NAME_LENGTH,
        hasNameBeenTouched = hasNameBeenTouched,
        isNameErrorVisible = hasNameBeenTouched && trimmedName.isEmpty(),
        selectedIconUrl = sanitizedSelectedIconUrl,
        iconOptions = defaultIconOptions(sanitizedSelectedIconUrl),
        isDiscardDialogVisible = isDiscardDialogVisible,
        canSubmit = submissionStatus !is CreateFamilySubmissionStatus.Submitting && trimmedName.isNotEmpty(),
        submissionStatus = submissionStatus,
        isDirty = hasUnsavedChanges,
    )
}

internal fun createFamilyIconIndex(iconUrl: String): Int {
    return Constants.FAMILY_ICON_URLS.indexOf(iconUrl).takeIf { it >= 0 } ?: DEFAULT_CREATE_FAMILY_ICON_INDEX
}
