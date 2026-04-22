package com.if3210.nimons360.ui.families

import com.if3210.nimons360.model.FamilyBasic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamiliesUiMapperTest {

    @Test
    fun buildFamiliesVisibleSections_allTabSplitsPinnedAndPreservesRelativeOrder() {
        val sections = buildFamiliesVisibleSections(
            allFamilies = listOf(
                family(id = 1, name = "Maulana Family", iconIndex = 1),
                family(id = 2, name = "Camping Trip", iconIndex = 3),
                family(id = 3, name = "Study Group", iconIndex = 2),
                family(id = 4, name = "Neighborhood Watch", iconIndex = 4),
            ),
            myFamilyIds = setOf(1, 3),
            pinnedIds = setOf(1, 3),
            pendingPinIds = emptySet(),
            selectedTab = FamiliesTab.ALL,
            query = "",
        )

        assertEquals(listOf(1, 3), sections.pinned.map(FamilyListItemUiModel::id))
        assertEquals(listOf(2, 4), sections.others.map(FamilyListItemUiModel::id))
    }

    @Test
    fun buildFamiliesVisibleSections_myTabOnlyIncludesMembershipIds() {
        val sections = buildFamiliesVisibleSections(
            allFamilies = listOf(
                family(id = 1, name = "Maulana Family", iconIndex = 1),
                family(id = 2, name = "Camping Trip", iconIndex = 3),
                family(id = 3, name = "Study Group", iconIndex = 2),
            ),
            myFamilyIds = setOf(1, 3),
            pinnedIds = setOf(3),
            pendingPinIds = emptySet(),
            selectedTab = FamiliesTab.MINE,
            query = "",
        )

        assertEquals(listOf(3), sections.pinned.map(FamilyListItemUiModel::id))
        assertEquals(listOf(1), sections.others.map(FamilyListItemUiModel::id))
    }

    @Test
    fun buildFamiliesVisibleSections_searchIsCaseInsensitive() {
        val sections = buildFamiliesVisibleSections(
            allFamilies = listOf(
                family(id = 1, name = "Maulana Family", iconIndex = 1),
                family(id = 2, name = "Camping Trip", iconIndex = 3),
                family(id = 3, name = "Study Group", iconIndex = 2),
            ),
            myFamilyIds = emptySet(),
            pinnedIds = emptySet(),
            pendingPinIds = emptySet(),
            selectedTab = FamiliesTab.ALL,
            query = "campING",
        )

        assertTrue(sections.pinned.isEmpty())
        assertEquals(listOf("Camping Trip"), sections.others.map(FamilyListItemUiModel::name))
    }

    @Test
    fun buildFamiliesVisibleSections_usesIconUrlAndFallbackIndexForChipPalette() {
        val sections = buildFamiliesVisibleSections(
            allFamilies = listOf(
                family(id = 1, name = "Neighborhood Watch", iconIndex = 4),
                FamilyBasic(id = 2, name = "Fallback Family", iconUrl = ""),
            ),
            myFamilyIds = emptySet(),
            pinnedIds = emptySet(),
            pendingPinIds = emptySet(),
            selectedTab = FamiliesTab.ALL,
            query = "",
        )

        assertEquals(FamiliesIconChipStyle.CREAM, sections.others[0].chipStyle)
        assertEquals(FamiliesIconChipStyle.SKY, sections.others[1].chipStyle)
    }

    private fun family(id: Int, name: String, iconIndex: Int): FamilyBasic {
        return FamilyBasic(
            id = id,
            name = name,
            iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_${iconIndex}.png",
        )
    }
}
