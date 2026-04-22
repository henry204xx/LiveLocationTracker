package com.if3210.nimons360.ui.home

import com.if3210.nimons360.data.remote.ApiService
import com.if3210.nimons360.data.repository.FamilyRepository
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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialLoad_whenBothApisSucceed_populatesBothSections() = runTest {
        val viewModel = buildViewModel(
            myFamiliesResult = ApiWrapper(listOf(sampleFamilyDetail(id = 1, name = "Maulana Family"))),
            discoverFamiliesResult = ApiWrapper(listOf(sampleDiscoverFamily(id = 2, name = "Neighborhood Watch"))),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertFalse(state.isRefreshing)
        assertEquals(1, state.myFamilies.size)
        assertEquals(1, state.discoverFamilies.size)
        assertFalse(state.isEmpty)
        assertNull(state.errorMessage)
    }

    @Test
    fun initialLoad_whenMyFamiliesSucceedsAndDiscoverFails_keepsPartialContentAndShowsError() = runTest {
        val viewModel = buildViewModel(
            myFamiliesResult = ApiWrapper(listOf(sampleFamilyDetail(id = 1, name = "Maulana Family"))),
            discoverFamiliesFailure = IllegalStateException("discover failed"),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.myFamilies.size)
        assertTrue(state.discoverFamilies.isEmpty())
        assertEquals("Couldn't refresh all sections. Showing the latest available data.", state.errorMessage)
    }

    @Test
    fun initialLoad_whenDiscoverSucceedsAndMyFamiliesFails_keepsPartialContentAndShowsError() = runTest {
        val viewModel = buildViewModel(
            myFamiliesFailure = IllegalStateException("my families failed"),
            discoverFamiliesResult = ApiWrapper(listOf(sampleDiscoverFamily(id = 2, name = "Neighborhood Watch"))),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.myFamilies.isEmpty())
        assertEquals(1, state.discoverFamilies.size)
        assertEquals("Couldn't refresh all sections. Showing the latest available data.", state.errorMessage)
    }

    @Test
    fun initialLoad_whenBothApisFail_setsEmptyStateAndUsesFirstErrorMessage() = runTest {
        val viewModel = buildViewModel(
            myFamiliesFailure = IllegalStateException("my families failed"),
            discoverFamiliesFailure = IllegalStateException("discover failed"),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.myFamilies.isEmpty())
        assertTrue(state.discoverFamilies.isEmpty())
        assertTrue(state.isEmpty)
        assertEquals("my families failed", state.errorMessage)
    }

    @Test
    fun initialLoad_whenBothApisReturnEmpty_setsEmptyStateWithoutError() = runTest {
        val viewModel = buildViewModel(
            myFamiliesResult = ApiWrapper(emptyList()),
            discoverFamiliesResult = ApiWrapper(emptyList()),
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isEmpty)
        assertNull(state.errorMessage)
    }

    @Test
    fun refresh_updatesRefreshingFlagWhileReloading() = runTest {
        val service = FakeApiService(
            myFamiliesProvider = { ApiWrapper(listOf(sampleFamilyDetail(id = 1, name = "Maulana Family"))) },
            discoverFamiliesProvider = { ApiWrapper(listOf(sampleDiscoverFamily(id = 2, name = "Neighborhood Watch"))) },
        )
        val viewModel = HomeViewModel(FamilyRepository(service))

        advanceUntilIdle()
        viewModel.refresh()

        assertTrue(viewModel.uiState.value.isRefreshing)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(1, viewModel.uiState.value.myFamilies.size)
        assertEquals(1, viewModel.uiState.value.discoverFamilies.size)
    }

    private fun buildViewModel(
        myFamiliesResult: ApiWrapper<List<FamilyDetail>> = ApiWrapper(emptyList()),
        discoverFamiliesResult: ApiWrapper<List<DiscoverFamily>> = ApiWrapper(emptyList()),
        myFamiliesFailure: Throwable? = null,
        discoverFamiliesFailure: Throwable? = null,
    ): HomeViewModel {
        val apiService = FakeApiService(
            myFamiliesProvider = {
                myFamiliesFailure?.let { throw it }
                myFamiliesResult
            },
            discoverFamiliesProvider = {
                discoverFamiliesFailure?.let { throw it }
                discoverFamiliesResult
            },
        )
        return HomeViewModel(FamilyRepository(apiService))
    }

    private class FakeApiService(
        private val myFamiliesProvider: suspend () -> ApiWrapper<List<FamilyDetail>>,
        private val discoverFamiliesProvider: suspend () -> ApiWrapper<List<DiscoverFamily>>,
    ) : ApiService {

        override suspend fun login(request: LoginRequest): ApiWrapper<TokenData> = notImplemented()

        override suspend fun getProfile(): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun updateProfile(request: UpdateProfileRequest): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun getAllFamilies(): ApiWrapper<List<FamilyBasic>> = notImplemented()

        override suspend fun getMyFamilies(): ApiWrapper<List<FamilyDetail>> = myFamiliesProvider()

        override suspend fun discoverFamilies(): ApiWrapper<List<DiscoverFamily>> = discoverFamiliesProvider()

        override suspend fun getFamilyDetail(familyId: Int): ApiWrapper<FamilyDetail> = notImplemented()

        override suspend fun createFamily(request: CreateFamilyRequest): ApiWrapper<FamilyDetail> = notImplemented()

        override suspend fun joinFamily(request: JoinRequest): ApiWrapper<JoinResult> = notImplemented()

        override suspend fun leaveFamily(request: LeaveRequest): ApiWrapper<LeaveResult> = notImplemented()

        private fun <T> notImplemented(): ApiWrapper<T> {
            throw UnsupportedOperationException("Not needed for HomeViewModel tests")
        }
    }

    private fun sampleFamilyDetail(id: Int, name: String): FamilyDetail {
        return FamilyDetail(
            id = id,
            name = name,
            iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_1.png",
            isMember = true,
            members = listOf(
                MemberInfo(fullName = "Liam", email = "liam@example.com"),
                MemberInfo(fullName = "Rani", email = "rani@example.com"),
                MemberInfo(fullName = "Ayu", email = "ayu@example.com"),
                MemberInfo(fullName = "Bima", email = "bima@example.com"),
            ),
        )
    }

    private fun sampleDiscoverFamily(id: Int, name: String): DiscoverFamily {
        return DiscoverFamily(
            id = id,
            name = name,
            iconUrl = "https://mad.labpro.hmif.dev/assets/family_icon_2.png",
            createdAt = "2026-04-16T00:00:00Z",
            members = listOf(
                MemberInfo(fullName = "Salsa", email = "salsa@example.com"),
                MemberInfo(fullName = "Jaya", email = "jaya@example.com"),
                MemberInfo(fullName = "Lana", email = "lana@example.com"),
            ),
        )
    }
}
