package com.if3210.nimons360.ui.families

import com.if3210.nimons360.model.FamilyBasic
import com.if3210.nimons360.util.Constants

private val FAMILY_ICON_INDEX_REGEX = Regex("family_icon_(\\d+)")
private val FAMILIES_ICON_CHIP_PALETTE = listOf(
    FamiliesIconChipStyle.PEACH,
    FamiliesIconChipStyle.SKY,
    FamiliesIconChipStyle.MINT,
    FamiliesIconChipStyle.CREAM,
    FamiliesIconChipStyle.LAVENDER,
    FamiliesIconChipStyle.MINT,
    FamiliesIconChipStyle.PEACH,
    FamiliesIconChipStyle.SKY,
)

internal fun buildFamiliesVisibleSections(
    allFamilies: List<FamilyBasic>,
    myFamilyIds: Set<Int>,
    pinnedIds: Set<Int>,
    pendingPinIds: Set<Int>,
    selectedTab: FamiliesTab,
    query: String,
): FamiliesVisibleSections {
    val normalizedQuery = query.trim()
    val visibleFamilies = allFamilies.filter { family ->
        val matchesTab = selectedTab == FamiliesTab.ALL || myFamilyIds.contains(family.id)
        val matchesQuery = normalizedQuery.isEmpty() || family.name.contains(normalizedQuery, ignoreCase = true)
        matchesTab && matchesQuery
    }

    val visibleItems = visibleFamilies.mapIndexed { index, family ->
        family.toFamilyListItemUiModel(
            fallbackIndex = index,
            pinnedIds = pinnedIds,
            pendingPinIds = pendingPinIds,
        )
    }

    return FamiliesVisibleSections(
        pinned = visibleItems.filter(FamilyListItemUiModel::isPinned),
        others = visibleItems.filterNot(FamilyListItemUiModel::isPinned),
    )
}

private fun FamilyBasic.toFamilyListItemUiModel(
    fallbackIndex: Int,
    pinnedIds: Set<Int>,
    pendingPinIds: Set<Int>,
): FamilyListItemUiModel {
    return FamilyListItemUiModel(
        id = id,
        name = name,
        iconUrl = iconUrl,
        chipStyle = iconUrl.toFamiliesChipStyle(fallbackIndex),
        isPinned = pinnedIds.contains(id),
        isPinActionInProgress = pendingPinIds.contains(id),
    )
}

private fun String.toFamiliesChipStyle(fallbackIndex: Int): FamiliesIconChipStyle {
    return FAMILIES_ICON_CHIP_PALETTE[resolvedIconPaletteIndex(fallbackIndex, FAMILIES_ICON_CHIP_PALETTE.size)]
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
