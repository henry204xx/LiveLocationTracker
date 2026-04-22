package com.if3210.nimons360.ui.home

import com.if3210.nimons360.model.DiscoverFamily
import com.if3210.nimons360.model.FamilyDetail
import com.if3210.nimons360.model.MemberInfo
import com.if3210.nimons360.util.Constants
import com.if3210.nimons360.util.toAvatarInitial

private const val MAX_VISIBLE_AVATARS = 3
private val FAMILY_ICON_INDEX_REGEX = Regex("family_icon_(\\d+)")
private val HOME_CHIP_PALETTE = listOf(
    HomeFamilyChipStyle.PEACH,
    HomeFamilyChipStyle.SKY,
    HomeFamilyChipStyle.MINT,
    HomeFamilyChipStyle.CREAM,
    HomeFamilyChipStyle.LAVENDER,
    HomeFamilyChipStyle.MINT,
    HomeFamilyChipStyle.PEACH,
    HomeFamilyChipStyle.SKY,
)

internal fun mapMyFamiliesToUiModels(families: List<FamilyDetail>): List<HomeFamilyCardUiModel> {
    return families.mapIndexed { index, family -> family.toHomeFamilyCardUiModel(index) }
}

internal fun mapDiscoverFamiliesToUiModels(families: List<DiscoverFamily>): List<HomeDiscoverRowUiModel> {
    return families.mapIndexed { index, family -> family.toHomeDiscoverRowUiModel(index) }
}

internal fun memberCountText(memberCount: Int): String {
    return if (memberCount == 1) {
        "1 member"
    } else {
        "$memberCount members"
    }
}

private fun FamilyDetail.toHomeFamilyCardUiModel(index: Int): HomeFamilyCardUiModel {
    val visibleMembers = members.toVisibleAvatarUiModels()
    return HomeFamilyCardUiModel(
        id = id,
        name = name,
        subtitle = memberCountText(members.size),
        iconUrl = iconUrl,
        chipStyle = iconUrl.toHomeFamilyChipStyle(index),
        visibleMembers = visibleMembers,
        overflowCount = (members.size - visibleMembers.size).coerceAtLeast(0),
    )
}

private fun DiscoverFamily.toHomeDiscoverRowUiModel(index: Int): HomeDiscoverRowUiModel {
    val visibleMembers = members.toVisibleAvatarUiModels()
    return HomeDiscoverRowUiModel(
        id = id,
        name = name,
        iconUrl = iconUrl,
        chipStyle = iconUrl.toHomeDiscoverChipStyle(index),
        visibleMembers = visibleMembers,
        overflowCount = (members.size - visibleMembers.size).coerceAtLeast(0),
        isJoinEnabled = true,
    )
}

private fun List<MemberInfo>.toVisibleAvatarUiModels(): List<HomeAvatarUiModel> {
    return take(MAX_VISIBLE_AVATARS).mapIndexed { index, member ->
        HomeAvatarUiModel(
            label = member.fullName.toAvatarInitial(),
            style = avatarStyleAt(index),
        )
    }
}

private fun avatarStyleAt(index: Int): HomeAvatarStyle {
    val palette = listOf(
        HomeAvatarStyle.BLUE,
        HomeAvatarStyle.RED,
        HomeAvatarStyle.GREEN,
        HomeAvatarStyle.PURPLE,
        HomeAvatarStyle.ORANGE,
        HomeAvatarStyle.MAGENTA,
    )
    return palette[index.mod(palette.size)]
}

private fun String.toHomeFamilyChipStyle(fallbackIndex: Int): HomeFamilyChipStyle {
    return HOME_CHIP_PALETTE[resolvedIconPaletteIndex(fallbackIndex, HOME_CHIP_PALETTE.size)]
}

private fun String.toHomeDiscoverChipStyle(fallbackIndex: Int): HomeDiscoverChipStyle {
    return when (toHomeFamilyChipStyle(fallbackIndex)) {
        HomeFamilyChipStyle.PEACH -> HomeDiscoverChipStyle.PEACH
        HomeFamilyChipStyle.SKY -> HomeDiscoverChipStyle.SKY
        HomeFamilyChipStyle.MINT -> HomeDiscoverChipStyle.MINT
        HomeFamilyChipStyle.CREAM -> HomeDiscoverChipStyle.CREAM
        HomeFamilyChipStyle.LAVENDER -> HomeDiscoverChipStyle.LAVENDER
    }
}

private fun String.resolvedIconPaletteIndex(fallbackIndex: Int, paletteSize: Int): Int {
    val knownIconIndex = Constants.FAMILY_ICON_URLS.indexOf(this).takeIf { it >= 0 }
    val extractedIconIndex = FAMILY_ICON_INDEX_REGEX.find(this)
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()
        ?.minus(1)

    return (knownIconIndex ?: extractedIconIndex ?: fallbackIndex).mod(paletteSize)
}
