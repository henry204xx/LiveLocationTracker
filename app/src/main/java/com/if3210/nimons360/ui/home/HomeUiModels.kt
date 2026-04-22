package com.if3210.nimons360.ui.home

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.if3210.nimons360.R

data class HomeUiState(
    val isInitialLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val myFamilies: List<HomeFamilyCardUiModel> = emptyList(),
    val discoverFamilies: List<HomeDiscoverRowUiModel> = emptyList(),
    val errorMessage: String? = null,
    val isEmpty: Boolean = false,
)

data class HomeFamilyCardUiModel(
    val id: Int,
    val name: String,
    val subtitle: String,
    val iconUrl: String,
    val chipStyle: HomeFamilyChipStyle,
    val visibleMembers: List<HomeAvatarUiModel>,
    val overflowCount: Int,
)

data class HomeDiscoverRowUiModel(
    val id: Int,
    val name: String,
    val iconUrl: String,
    val chipStyle: HomeDiscoverChipStyle,
    val visibleMembers: List<HomeAvatarUiModel>,
    val overflowCount: Int,
    val isJoinEnabled: Boolean,
)

data class HomeAvatarUiModel(
    val label: String,
    val style: HomeAvatarStyle,
    val isOverflow: Boolean = false,
)

enum class HomeFamilyChipStyle(
    @get:DrawableRes val backgroundRes: Int,
    val fallbackEmoji: String,
) {
    PEACH(R.drawable.bg_home_family_chip_peach, "\uD83C\uDFE0"),
    SKY(R.drawable.bg_home_family_chip_sky, "\uD83C\uDFEB"),
    MINT(R.drawable.bg_home_family_chip_mint, "\uD83C\uDFD5\uFE0F"),
    CREAM(R.drawable.bg_home_discover_chip_cream, "\uD83C\uDF1F"),
    LAVENDER(R.drawable.bg_home_discover_chip_lavender, "\uD83C\uDF93"),
}

enum class HomeDiscoverChipStyle(
    @get:DrawableRes val backgroundRes: Int,
    val fallbackEmoji: String,
) {
    PEACH(R.drawable.bg_home_family_chip_peach, "\uD83C\uDFE0"),
    SKY(R.drawable.bg_home_family_chip_sky, "\uD83C\uDFEB"),
    MINT(R.drawable.bg_home_family_chip_mint, "\uD83C\uDFD5\uFE0F"),
    CREAM(R.drawable.bg_home_discover_chip_cream, "\uD83C\uDF1F"),
    LAVENDER(R.drawable.bg_home_discover_chip_lavender, "\uD83C\uDF93"),
}

enum class HomeAvatarStyle(
    @get:DrawableRes val backgroundRes: Int,
    @get:ColorRes val textColorRes: Int,
) {
    BLUE(R.drawable.bg_home_avatar_blue, R.color.white),
    RED(R.drawable.bg_home_avatar_red, R.color.white),
    GREEN(R.drawable.bg_home_avatar_green, R.color.white),
    PURPLE(R.drawable.bg_home_avatar_purple, R.color.white),
    ORANGE(R.drawable.bg_home_avatar_orange, R.color.white),
    MAGENTA(R.drawable.bg_home_avatar_magenta, R.color.white),
    OVERFLOW(R.drawable.bg_home_avatar_overflow, R.color.home_muted),
}
