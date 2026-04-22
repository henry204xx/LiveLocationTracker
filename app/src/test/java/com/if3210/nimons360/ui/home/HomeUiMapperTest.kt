package com.if3210.nimons360.ui.home

import com.if3210.nimons360.model.FamilyDetail
import com.if3210.nimons360.model.MemberInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiMapperTest {

    @Test
    fun memberCountText_formatsSingularAndPlural() {
        assertEquals("1 member", memberCountText(1))
        assertEquals("4 members", memberCountText(4))
    }

    @Test
    fun mapMyFamilies_limitsVisibleAvatarsAndAddsOverflowCount() {
        val uiModels = mapMyFamiliesToUiModels(
            families = listOf(
                FamilyDetail(
                    id = 1,
                    name = "Maulana Family",
                    iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_1.png",
                    isMember = true,
                    members = listOf(
                        MemberInfo(fullName = "Liam", email = "liam@example.com"),
                        MemberInfo(fullName = "Rani", email = "rani@example.com"),
                        MemberInfo(fullName = "Ayu", email = "ayu@example.com"),
                        MemberInfo(fullName = "Bima", email = "bima@example.com"),
                        MemberInfo(fullName = "Nina", email = "nina@example.com"),
                    ),
                ),
            ),
        )

        val card = uiModels.single()
        assertEquals("5 members", card.subtitle)
        assertEquals(3, card.visibleMembers.size)
        assertEquals(2, card.overflowCount)
        assertEquals("L", card.visibleMembers[0].label)
        assertEquals("R", card.visibleMembers[1].label)
        assertEquals("A", card.visibleMembers[2].label)
    }

    @Test
    fun mapDiscoverFamilies_usesFallbackChipStyleWhenIconUrlIsBlank() {
        val uiModels = mapDiscoverFamiliesToUiModels(
            families = listOf(
                com.if3210.nimons360.model.DiscoverFamily(
                    id = 99,
                    name = "Neighborhood Watch",
                    iconUrl = "",
                    createdAt = "2026-04-16T00:00:00Z",
                    members = listOf(
                        MemberInfo(fullName = "Salsa", email = "salsa@example.com"),
                    ),
                ),
            ),
        )

        val discoverRow = uiModels.single()
        assertEquals(HomeDiscoverChipStyle.CREAM, discoverRow.chipStyle)
        assertTrue(discoverRow.iconUrl.isBlank())
        assertEquals(1, discoverRow.visibleMembers.size)
    }
}
