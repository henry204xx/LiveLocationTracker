package com.if3210.nimons360.ui.families

import androidx.lifecycle.SavedStateHandle
import com.if3210.nimons360.data.local.dao.PinnedFamilyDao
import com.if3210.nimons360.data.local.entity.PinnedFamilyEntity
import com.if3210.nimons360.data.remote.ApiService
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.data.repository.PinnedFamilyRepository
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FamiliesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialLoad_whenApisSucceed_populatesSections() = runTest {
        val (viewModel, _) = buildViewModel(
            allFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyBasic(id = 1, name = "Maulana Family", iconIndex = 1),
                        familyBasic(id = 2, name = "Camping Trip", iconIndex = 3),
                    ),
                )
            },
            myFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyDetail(id = 1, name = "Maulana Family", iconIndex = 1),
                    ),
                )
            },
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertFalse(state.isRefreshing)
        assertEquals(listOf(1, 2), (state.pinnedFamilies + state.otherFamilies).map(FamilyListItemUiModel::id))
        assertNull(state.fatalErrorMessage)
        assertNull(state.softMessage)
    }

    @Test
    fun initialLoad_whenMyFamiliesFails_keepsAllFamiliesAndShowsSoftMessage() = runTest {
        val (viewModel, _) = buildViewModel(
            allFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyBasic(id = 1, name = "Maulana Family", iconIndex = 1),
                        familyBasic(id = 2, name = "Camping Trip", iconIndex = 3),
                    ),
                )
            },
            myFamiliesProvider = {
                throw IllegalStateException("my families failed")
            },
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.pinnedFamilies.isEmpty())
        assertEquals(listOf(1, 2), state.otherFamilies.map(FamilyListItemUiModel::id))
        assertEquals("Couldn't refresh all sections. Showing the latest available data.", state.softMessage)
        assertNull(state.fatalErrorMessage)
    }

    @Test
    fun initialLoad_whenAllFamiliesFailWithoutCachedContent_setsFatalError() = runTest {
        val (viewModel, _) = buildViewModel(
            allFamiliesProvider = { throw IllegalStateException("all families failed") },
            myFamiliesProvider = { ApiWrapper(emptyList()) },
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("all families failed", state.fatalErrorMessage)
        assertFalse(state.hasLoadedContent)
    }

    @Test
    fun refresh_whenAllFamiliesFail_preservesExistingContent() = runTest {
        var shouldFailRefresh = false
        val (viewModel, _) = buildViewModel(
            allFamiliesProvider = {
                if (shouldFailRefresh) {
                    throw IllegalStateException("refresh failed")
                }
                ApiWrapper(
                    listOf(
                        familyBasic(id = 1, name = "Maulana Family", iconIndex = 1),
                        familyBasic(id = 2, name = "Camping Trip", iconIndex = 3),
                    ),
                )
            },
            myFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyDetail(id = 1, name = "Maulana Family", iconIndex = 1),
                    ),
                )
            },
        )

        advanceUntilIdle()
        shouldFailRefresh = true

        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(1, 2), (state.pinnedFamilies + state.otherFamilies).map(FamilyListItemUiModel::id))
        assertEquals("Couldn't refresh all sections. Showing the latest available data.", state.softMessage)
    }

    @Test
    fun savedState_restoresQueryAndTab() = runTest {
        val (viewModel, _) = buildViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    SAVED_STATE_KEY_FAMILIES_QUERY to "study",
                    SAVED_STATE_KEY_FAMILIES_TAB to FamiliesTab.MINE.name,
                ),
            ),
            allFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyBasic(id = 1, name = "Maulana Family", iconIndex = 1),
                        familyBasic(id = 2, name = "Study Group", iconIndex = 2),
                    ),
                )
            },
            myFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyDetail(id = 2, name = "Study Group", iconIndex = 2),
                    ),
                )
            },
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("study", state.searchQuery)
        assertEquals(FamiliesTab.MINE, state.selectedTab)
        assertEquals(listOf(2), state.otherFamilies.map(FamilyListItemUiModel::id))
    }

    @Test
    fun pinSuccess_movesFamilyIntoPinnedSection() = runTest {
        val (viewModel, pinnedFamilyDao) = buildViewModel(
            allFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyBasic(id = 1, name = "Maulana Family", iconIndex = 1),
                    ),
                )
            },
            myFamiliesProvider = { ApiWrapper(emptyList()) },
        )

        advanceUntilIdle()
        viewModel.onPinClicked(1)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(1), state.pinnedFamilies.map(FamilyListItemUiModel::id))
        assertTrue(pinnedFamilyDao.getPinnedFamilyIdsFlowValue().contains(1))
    }

    @Test
    fun pinFailure_clearsPendingStateAndShowsSoftMessage() = runTest {
        val (viewModel, pinnedFamilyDao) = buildViewModel(
            allFamiliesProvider = {
                ApiWrapper(
                    listOf(
                        familyBasic(id = 1, name = "Maulana Family", iconIndex = 1),
                    ),
                )
            },
            myFamiliesProvider = { ApiWrapper(emptyList()) },
        )

        advanceUntilIdle()
        pinnedFamilyDao.shouldFailUpsert = true

        viewModel.onPinClicked(1)
        runCurrent()
        assertTrue(viewModel.uiState.value.otherFamilies.single().isPinActionInProgress)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.otherFamilies.single().isPinActionInProgress)
        assertEquals("Couldn't update the pinned family. Please try again.", state.softMessage)
    }

    private fun buildViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        allFamiliesProvider: suspend () -> ApiWrapper<List<FamilyBasic>>,
        myFamiliesProvider: suspend () -> ApiWrapper<List<FamilyDetail>>,
    ): Pair<FamiliesViewModel, FakePinnedFamilyDao> {
        val apiService = FakeApiService(
            allFamiliesProvider = allFamiliesProvider,
            myFamiliesProvider = myFamiliesProvider,
        )
        val pinnedFamilyDao = FakePinnedFamilyDao()
        val viewModel = FamiliesViewModel(
            familyRepository = FamilyRepository(apiService),
            pinnedFamilyRepository = PinnedFamilyRepository(pinnedFamilyDao),
            savedStateHandle = savedStateHandle,
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
        return viewModel to pinnedFamilyDao
    }

    private class FakeApiService(
        private val allFamiliesProvider: suspend () -> ApiWrapper<List<FamilyBasic>>,
        private val myFamiliesProvider: suspend () -> ApiWrapper<List<FamilyDetail>>,
    ) : ApiService {
        override suspend fun login(request: LoginRequest): ApiWrapper<TokenData> = notImplemented()

        override suspend fun getProfile(): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun updateProfile(request: UpdateProfileRequest): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun getAllFamilies(): ApiWrapper<List<FamilyBasic>> = allFamiliesProvider()

        override suspend fun getMyFamilies(): ApiWrapper<List<FamilyDetail>> = myFamiliesProvider()

        override suspend fun discoverFamilies(): ApiWrapper<List<DiscoverFamily>> = notImplemented()

        override suspend fun getFamilyDetail(familyId: Int): ApiWrapper<FamilyDetail> = notImplemented()

        override suspend fun createFamily(request: CreateFamilyRequest): ApiWrapper<FamilyDetail> = notImplemented()

        override suspend fun joinFamily(request: JoinRequest): ApiWrapper<JoinResult> = notImplemented()

        override suspend fun leaveFamily(request: LeaveRequest): ApiWrapper<LeaveResult> = notImplemented()

        private fun <T> notImplemented(): ApiWrapper<T> {
            throw UnsupportedOperationException("Not needed for FamiliesViewModel tests")
        }
    }

    private class FakePinnedFamilyDao : PinnedFamilyDao {
        private val pinnedFamiliesState = MutableStateFlow<List<PinnedFamilyEntity>>(emptyList())
        var shouldFailUpsert: Boolean = false

        override suspend fun upsertPinnedFamily(entity: PinnedFamilyEntity) {
            delay(1)
            if (shouldFailUpsert) {
                throw IllegalStateException("pin failed")
            }
            pinnedFamiliesState.value = pinnedFamiliesState.value
                .filterNot { pinned -> pinned.familyId == entity.familyId } + entity
        }

        override suspend fun deletePinnedFamily(entity: PinnedFamilyEntity) {
            pinnedFamiliesState.value = pinnedFamiliesState.value.filterNot { pinned -> pinned.familyId == entity.familyId }
        }

        override suspend fun deleteByFamilyId(familyId: Int) {
            pinnedFamiliesState.value = pinnedFamiliesState.value.filterNot { pinned -> pinned.familyId == familyId }
        }

        override fun getPinnedFamiliesFlow(): Flow<List<PinnedFamilyEntity>> = pinnedFamiliesState

        override fun getPinnedFamilyIdsFlow(): Flow<List<Int>> = pinnedFamiliesState.map { entities ->
            entities.map(PinnedFamilyEntity::familyId)
        }

        fun getPinnedFamilyIdsFlowValue(): List<Int> = pinnedFamiliesState.value.map(PinnedFamilyEntity::familyId)
    }

    private fun familyBasic(id: Int, name: String, iconIndex: Int): FamilyBasic {
        return FamilyBasic(
            id = id,
            name = name,
            iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_${iconIndex}.png",
        )
    }

    private fun familyDetail(id: Int, name: String, iconIndex: Int): FamilyDetail {
        return FamilyDetail(
            id = id,
            name = name,
            iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_${iconIndex}.png",
            isMember = true,
            members = listOf(
                MemberInfo(
                    fullName = "Member $id",
                    email = "member$id@example.com",
                ),
            ),
        )
    }
}
