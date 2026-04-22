package com.if3210.nimons360.ui.families

import androidx.annotation.DrawableRes
import com.if3210.nimons360.R

data class FamiliesUiState(
    val searchQuery: String = "",
    val selectedTab: FamiliesTab = FamiliesTab.ALL,
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val pinnedFamilies: List<FamilyListItemUiModel> = emptyList(),
    val otherFamilies: List<FamilyListItemUiModel> = emptyList(),
    val fatalErrorMessage: String? = null,
    val softMessage: String? = null,
    val hasLoadedContent: Boolean = false,
)

enum class FamiliesTab {
    ALL,
    MINE,
    ;

    companion object {
        fun fromSavedValue(value: String): FamiliesTab {
            return entries.firstOrNull { it.name == value } ?: ALL
        }
    }
}

data class FamilyListItemUiModel(
    val id: Int,
    val name: String,
    val iconUrl: String,
    val chipStyle: FamiliesIconChipStyle,
    val isPinned: Boolean,
    val isPinActionInProgress: Boolean,
)

data class FamiliesVisibleSections(
    val pinned: List<FamilyListItemUiModel> = emptyList(),
    val others: List<FamilyListItemUiModel> = emptyList(),
)

enum class FamiliesIconChipStyle(
    @get:DrawableRes val backgroundRes: Int,
    val fallbackEmoji: String,
) {
    PEACH(R.drawable.bg_home_family_chip_peach, "\uD83C\uDFE0"),
    SKY(R.drawable.bg_home_family_chip_sky, "\uD83C\uDFEB"),
    MINT(R.drawable.bg_home_family_chip_mint, "\uD83C\uDFD5\uFE0F"),
    CREAM(R.drawable.bg_home_discover_chip_cream, "\uD83C\uDF1F"),
    LAVENDER(R.drawable.bg_home_discover_chip_lavender, "\uD83C\uDF93"),
}
