package com.if3210.nimons360.ui.families

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.if3210.nimons360.model.FamilyBasic
import com.if3210.nimons360.ui.theme.Nimons360Theme
import org.junit.Rule
import org.junit.Test

class FamiliesScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun searchFiltersVisibleRows() {
        composeRule.setContent {
            var query by mutableStateOf("")
            val uiState = previewUiState(
                selectedTab = FamiliesTab.ALL,
                query = query,
                pendingPinIds = emptySet(),
            )

            Nimons360Theme(dynamicColor = false) {
                FamiliesScreen(
                    uiState = uiState,
                    onQueryChange = { query = it },
                    onTabSelected = {},
                    onRetry = {},
                    onPinClick = {},
                    onFamilyClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("families_search_field").performTextInput("Camp")
        composeRule.onNodeWithText("Camping Trip").assertIsDisplayed()
    }

    @Test
    fun tabSelectionChangesVisibleRows() {
        composeRule.setContent {
            var selectedTab by mutableStateOf(FamiliesTab.ALL)
            val uiState = previewUiState(
                selectedTab = selectedTab,
                query = "",
                pendingPinIds = emptySet(),
            )

            Nimons360Theme(dynamicColor = false) {
                FamiliesScreen(
                    uiState = uiState,
                    onQueryChange = {},
                    onTabSelected = { selectedTab = it },
                    onRetry = {},
                    onPinClick = {},
                    onFamilyClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("families_tab_mine").performClick()
        composeRule.onNodeWithText("Study Group").assertIsDisplayed()
    }

    @Test
    fun pendingPinButtonIsDisabled() {
        composeRule.setContent {
            val uiState = previewUiState(
                selectedTab = FamiliesTab.ALL,
                query = "",
                pendingPinIds = setOf(3),
            )

            Nimons360Theme(dynamicColor = false) {
                FamiliesScreen(
                    uiState = uiState,
                    onQueryChange = {},
                    onTabSelected = {},
                    onRetry = {},
                    onPinClick = {},
                    onFamilyClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("family_pin_button_3").assertIsNotEnabled()
    }

    private fun previewUiState(
        selectedTab: FamiliesTab,
        query: String,
        pendingPinIds: Set<Int>,
    ): FamiliesUiState {
        val sections = buildFamiliesVisibleSections(
            allFamilies = listOf(
                family(id = 1, name = "Maulana Family", iconIndex = 1),
                family(id = 2, name = "Study Group", iconIndex = 2),
                family(id = 3, name = "Camping Trip", iconIndex = 3),
            ),
            myFamilyIds = setOf(1, 2),
            pinnedIds = setOf(1),
            pendingPinIds = pendingPinIds,
            selectedTab = selectedTab,
            query = query,
        )

        return FamiliesUiState(
            searchQuery = query,
            selectedTab = selectedTab,
            pinnedFamilies = sections.pinned,
            otherFamilies = sections.others,
            hasLoadedContent = true,
        )
    }

    private fun family(id: Int, name: String, iconIndex: Int): FamilyBasic {
        return FamilyBasic(
            id = id,
            name = name,
            iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_${iconIndex}.png",
        )
    }
}
