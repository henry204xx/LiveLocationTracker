package com.if3210.nimons360.ui.familydetail

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.if3210.nimons360.ui.theme.Nimons360Theme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FamilyDetailScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun memberState_showsCodeCardAndLeaveAction() {
        composeRule.setContent {
            Nimons360Theme(dynamicColor = false) {
                FamilyDetailScreen(
                    uiState = previewMemberState(),
                    snackbarHostState = remember { SnackbarHostState() },
                    onBackClick = {},
                    onRetry = {},
                    onJoinClick = {},
                    onJoinCodeChange = {},
                    onJoinSubmit = {},
                    onJoinDismiss = {},
                    onLeaveClick = {},
                    onLeaveConfirm = {},
                    onLeaveDismiss = {},
                    onCopyCodeClick = {},
                )
            }
        }

        composeRule.onNodeWithText("FAMILY CODE").assertIsDisplayed()
        composeRule.onNodeWithTag("family_detail_copy_button").assertIsDisplayed()
        composeRule.onNodeWithTag("family_detail_leave_button").assertIsDisplayed()
    }

    @Test
    fun nonMemberState_showsBannerAndJoinAction() {
        composeRule.setContent {
            Nimons360Theme(dynamicColor = false) {
                FamilyDetailScreen(
                    uiState = previewNonMemberState(),
                    snackbarHostState = remember { SnackbarHostState() },
                    onBackClick = {},
                    onRetry = {},
                    onJoinClick = {},
                    onJoinCodeChange = {},
                    onJoinSubmit = {},
                    onJoinDismiss = {},
                    onLeaveClick = {},
                    onLeaveConfirm = {},
                    onLeaveDismiss = {},
                    onCopyCodeClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Not a member").assertIsDisplayed()
        composeRule.onNodeWithText("Join this family to see member details and interact with them on the map.").assertIsDisplayed()
        composeRule.onNodeWithTag("family_detail_join_button").assertIsDisplayed()
    }

    @Test
    fun joinDialog_errorStateIsRendered() {
        composeRule.setContent {
            Nimons360Theme(dynamicColor = false) {
                FamilyDetailScreen(
                    uiState = previewNonMemberState().copy(
                        dialogState = FamilyDetailDialogState.Join(
                            code = "BAD",
                            helperText = INVALID_JOIN_HELPER_TEXT,
                            isError = true,
                            isSubmitting = false,
                        ),
                    ),
                    snackbarHostState = remember { SnackbarHostState() },
                    onBackClick = {},
                    onRetry = {},
                    onJoinClick = {},
                    onJoinCodeChange = {},
                    onJoinSubmit = {},
                    onJoinDismiss = {},
                    onLeaveClick = {},
                    onLeaveConfirm = {},
                    onLeaveDismiss = {},
                    onCopyCodeClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("family_detail_join_code_field").assertIsDisplayed()
        composeRule.onNodeWithText(INVALID_JOIN_HELPER_TEXT).assertIsDisplayed()
    }

    @Test
    fun backButton_invokesCallback() {
        var wasClicked = false
        composeRule.setContent {
            Nimons360Theme(dynamicColor = false) {
                FamilyDetailScreen(
                    uiState = previewMemberState(),
                    snackbarHostState = remember { SnackbarHostState() },
                    onBackClick = { wasClicked = true },
                    onRetry = {},
                    onJoinClick = {},
                    onJoinCodeChange = {},
                    onJoinSubmit = {},
                    onJoinDismiss = {},
                    onLeaveClick = {},
                    onLeaveConfirm = {},
                    onLeaveDismiss = {},
                    onCopyCodeClick = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertTrue(wasClicked)
    }

    private fun previewMemberState(): FamilyDetailUiState {
        return FamilyDetailUiState(
            familyId = 1,
            source = FamilyDetailEntrySource.FAMILIES_LIST,
            isLoading = false,
            isMember = true,
            familyName = "Maulana Family",
            familyIconUrl = "",
            memberCountText = "4 members",
            createdLabel = "Created Mar 2024",
            familyCode = "MFA287",
            members = listOf(
                FamilyMemberUiModel(1, "Labpro ITB", "labpro@std.stei.itb.ac.id", "L", FamilyMemberAvatarTone.BLUE, true),
                FamilyMemberUiModel(2, "Rafi Naufal", "rafi.naufal@example.com", "R", FamilyMemberAvatarTone.RED, false),
            ),
            hasLoadedContent = true,
        )
    }

    private fun previewNonMemberState(): FamilyDetailUiState {
        return previewMemberState().copy(
            isMember = false,
            familyCode = null,
            dialogState = FamilyDetailDialogState.None,
        )
    }
}
