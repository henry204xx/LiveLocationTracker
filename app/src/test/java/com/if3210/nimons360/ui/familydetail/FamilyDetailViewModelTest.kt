package com.if3210.nimons360.ui.familydetail

import androidx.lifecycle.SavedStateHandle
import com.if3210.nimons360.data.remote.ApiService
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.data.repository.ProfileRepository
import com.if3210.nimons360.model.ApiWrapper
import com.if3210.nimons360.model.CreateFamilyRequest
import com.if3210.nimons360.model.DiscoverFamily
import com.if3210.nimons360.model.FamilyBasic
import com.if3210.nimons360.model.FamilyDetail
import com.if3210.nimons360.model.JoinRequest
import com.if3210.nimons360.model.JoinResult
import com.if3210.nimons360.model.LeaveRequest
import com.if3210.nimons360.model.LeaveResult
import com.if3210.nimons360.model.LoginRequest
import com.if3210.nimons360.model.MemberInfo
import com.if3210.nimons360.model.TokenData
import com.if3210.nimons360.model.UpdateProfileRequest
import com.if3210.nimons360.model.UserInfo
import com.if3210.nimons360.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialLoad_success_mapsMemberStateAndYouBadge() = runTest {
        val api = FakeApiService(
            initialIsMember = true,
            initialFamilyCode = "MFA287",
            profileProvider = {
                UserInfo(
                    id = 10,
                    nim = "13521001",
                    email = "labpro@std.stei.itb.ac.id",
                    fullName = "Labpro ITB",
                )
            },
        )
        val viewModel = buildViewModel(api)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isMember)
        assertEquals("MFA287", state.familyCode)
        assertTrue(state.members.first().isYou)
        assertTrue(state.hasLoadedContent)
    }

    @Test
    fun initialLoad_whenProfileFails_keepsFamilyContentWithoutYouBadge() = runTest {
        val api = FakeApiService(
            initialIsMember = true,
            initialFamilyCode = "MFA287",
            profileProvider = { throw IllegalStateException("profile failed") },
        )
        val viewModel = buildViewModel(api)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.hasLoadedContent)
        assertFalse(state.members.any { it.isYou })
        assertEquals(
            "Couldn't identify the active profile. Showing family detail without member highlighting.",
            state.inlineMessage,
        )
    }

    @Test
    fun submitJoin_withBlankCodeShowsValidationError() = runTest {
        val api = FakeApiService(
            initialIsMember = false,
            initialFamilyCode = null,
        )
        val viewModel = buildViewModel(api)

        advanceUntilIdle()
        viewModel.onJoinClick()
        viewModel.submitJoin()

        val dialogState = viewModel.uiState.value.dialogState as FamilyDetailDialogState.Join
        assertTrue(dialogState.isError)
        assertEquals(DEFAULT_JOIN_HELPER_TEXT, dialogState.helperText)
    }

    @Test
    fun submitJoin_successReloadsStateAndPublishesMembershipChange() = runTest {
        val api = FakeApiService(
            initialIsMember = false,
            initialFamilyCode = null,
        )
        val viewModel = buildViewModel(
            apiService = api,
            savedStateHandle = SavedStateHandle(
                mapOf(
                    ARG_FAMILY_ID to 1,
                    ARG_ENTRY_SOURCE to FamilyDetailEntrySource.HOME_DISCOVER_JOIN.name,
                    ARG_OPEN_JOIN_ON_ENTER to false,
                ),
            ),
        )
        val effects = mutableListOf<FamilyDetailEffect>()
        val collectJob = launch {
            viewModel.effects.collect { effects += it }
        }

        advanceUntilIdle()
        viewModel.onJoinClick()
        viewModel.onJoinCodeChanged("mfa287")
        viewModel.submitJoin()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isMember)
        assertEquals("MFA287", state.familyCode)
        assertTrue(effects.any { it is FamilyDetailEffect.PublishMembershipChanged })
        assertTrue(effects.any { it is FamilyDetailEffect.ShowSnackbar && it.message == "Joined family successfully" })

        collectJob.cancel()
    }

    @Test
    fun submitLeave_successReloadsStateAndPublishesMembershipChange() = runTest {
        val api = FakeApiService(
            initialIsMember = true,
            initialFamilyCode = "MFA287",
        )
        val viewModel = buildViewModel(api)
        val effects = mutableListOf<FamilyDetailEffect>()
        val collectJob = launch {
            viewModel.effects.collect { effects += it }
        }

        advanceUntilIdle()
        viewModel.onLeaveClick()
        viewModel.submitLeave()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isMember)
        assertEquals(null, state.familyCode)
        assertTrue(effects.any { it is FamilyDetailEffect.PublishMembershipChanged })
        assertTrue(effects.any { it is FamilyDetailEffect.ShowSnackbar && it.message == "You left the family" })

        collectJob.cancel()
    }

    @Test
    fun initialLoad_withCreateFamilySource_preservesMemberState() = runTest {
        val api = FakeApiService(
            initialIsMember = true,
            initialFamilyCode = "NEW123",
        )
        val viewModel = buildViewModel(
            apiService = api,
            savedStateHandle = SavedStateHandle(
                mapOf(
                    ARG_FAMILY_ID to 1,
                    ARG_ENTRY_SOURCE to FamilyDetailEntrySource.CREATE_FAMILY.name,
                    ARG_OPEN_JOIN_ON_ENTER to false,
                ),
            ),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isMember)
        assertEquals("NEW123", state.familyCode)
        assertEquals("Family created successfully.", state.pendingSnackbarMessage)
        assertEquals(null, state.inlineMessage)

        viewModel.onPendingSnackbarConsumed()
        assertEquals(null, viewModel.uiState.value.pendingSnackbarMessage)
    }

    private fun buildViewModel(
        apiService: FakeApiService,
        savedStateHandle: SavedStateHandle = SavedStateHandle(
            mapOf(
                ARG_FAMILY_ID to 1,
                ARG_ENTRY_SOURCE to FamilyDetailEntrySource.FAMILIES_LIST.name,
                ARG_OPEN_JOIN_ON_ENTER to false,
            ),
        ),
    ): FamilyDetailViewModel {
        return FamilyDetailViewModel(
            familyRepository = FamilyRepository(apiService),
            profileRepository = ProfileRepository(apiService),
            savedStateHandle = savedStateHandle,
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    private class FakeApiService(
        initialIsMember: Boolean,
        initialFamilyCode: String?,
        private val profileProvider: suspend () -> UserInfo = {
            UserInfo(
                id = 10,
                nim = "13521001",
                email = "labpro@std.stei.itb.ac.id",
                fullName = "Labpro ITB",
            )
        },
    ) : ApiService {
        private var isMember: Boolean = initialIsMember
        private var familyCode: String? = initialFamilyCode

        override suspend fun login(request: LoginRequest): ApiWrapper<TokenData> = notImplemented()

        override suspend fun getProfile(): ApiWrapper<UserInfo> = ApiWrapper(profileProvider())

        override suspend fun updateProfile(request: UpdateProfileRequest): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun getAllFamilies(): ApiWrapper<List<FamilyBasic>> = notImplemented()

        override suspend fun getMyFamilies(): ApiWrapper<List<FamilyDetail>> = notImplemented()

        override suspend fun discoverFamilies(): ApiWrapper<List<DiscoverFamily>> = notImplemented()

        override suspend fun getFamilyDetail(familyId: Int): ApiWrapper<FamilyDetail> {
            return ApiWrapper(
                FamilyDetail(
                    id = familyId,
                    name = "Maulana Family",
                    iconUrl = "",
                    isMember = isMember,
                    familyCode = familyCode,
                    createdAt = "2024-03-10T08:30:00Z",
                    members = listOf(
                        MemberInfo(
                            id = 10,
                            fullName = "Labpro ITB",
                            email = "labpro@std.stei.itb.ac.id",
                        ),
                        MemberInfo(
                            id = 11,
                            fullName = "Rafi Naufal",
                            email = "rafi.naufal@example.com",
                        ),
                    ),
                ),
            )
        }

        override suspend fun createFamily(request: CreateFamilyRequest): ApiWrapper<FamilyDetail> = notImplemented()

        override suspend fun joinFamily(request: JoinRequest): ApiWrapper<JoinResult> {
            isMember = true
            familyCode = request.familyCode.uppercase()
            return ApiWrapper(JoinResult(joined = true))
        }

        override suspend fun leaveFamily(request: LeaveRequest): ApiWrapper<LeaveResult> {
            isMember = false
            familyCode = null
            return ApiWrapper(LeaveResult(left = true))
        }

        private fun <T> notImplemented(): ApiWrapper<T> {
            throw UnsupportedOperationException("Not needed for FamilyDetailViewModel tests")
        }
    }
}
