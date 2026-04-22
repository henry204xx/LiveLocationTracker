package com.if3210.nimons360.ui.createfamily

import androidx.lifecycle.SavedStateHandle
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
import com.if3210.nimons360.util.Constants
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateFamilyViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialState_usesDefaultIconAndRestoresSavedState() = runTest {
        val viewModel = buildViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    SAVED_STATE_KEY_CREATE_FAMILY_NAME to "Weekend Gang",
                    SAVED_STATE_KEY_CREATE_FAMILY_SELECTED_ICON_URL to Constants.FAMILY_ICON_URLS[3],
                    SAVED_STATE_KEY_CREATE_FAMILY_NAME_TOUCHED to true,
                    SAVED_STATE_KEY_CREATE_FAMILY_DISCARD_VISIBLE to true,
                ),
            ),
        )

        val state = viewModel.uiState.value
        assertEquals("Weekend Gang", state.name)
        assertEquals(Constants.FAMILY_ICON_URLS[3], state.selectedIconUrl)
        assertTrue(state.hasNameBeenTouched)
        assertTrue(state.isDiscardDialogVisible)
    }

    @Test
    fun cancel_whenPristine_emitsNavigateBack() = runTest {
        val viewModel = buildViewModel()
        val effectDeferred = backgroundScope.async { viewModel.effects.first() }

        viewModel.onCancelRequested()
        advanceUntilIdle()

        assertEquals(CreateFamilyEffect.NavigateBack, effectDeferred.await())
    }

    @Test
    fun cancel_whenDirty_showsDiscardDialog_andDiscardNavigatesBack() = runTest {
        val viewModel = buildViewModel()
        val effectDeferred = backgroundScope.async { viewModel.effects.first() }

        viewModel.onNameChanged("Weekend Gang")
        viewModel.onCancelRequested()
        assertTrue(viewModel.uiState.value.isDiscardDialogVisible)

        viewModel.onDiscardConfirmed()
        advanceUntilIdle()

        assertEquals(CreateFamilyEffect.NavigateBack, effectDeferred.await())
    }

    @Test
    fun submit_success_normalizesName_andEmitsNavigationEffect() = runTest {
        val apiService = FakeApiService()
        val viewModel = buildViewModel(apiService = apiService)
        val effectDeferred = backgroundScope.async {
            viewModel.effects.first { it is CreateFamilyEffect.NavigateToCreatedFamily }
        }

        viewModel.onNameChanged("  Weekend   Gang  ")
        viewModel.onSubmit()
        advanceUntilIdle()

        assertEquals("Weekend Gang", apiService.lastCreateRequest?.name)
        assertEquals(Constants.FAMILY_ICON_URLS.first(), apiService.lastCreateRequest?.iconUrl)
        assertEquals(
            CreateFamilyEffect.NavigateToCreatedFamily(familyId = 77),
            effectDeferred.await(),
        )
    }

    @Test
    fun submit_failure_keepsUserInput_andShowsPersistentErrorStatus() = runTest {
        val apiService = FakeApiService().apply {
            createFamilyFailure = IllegalStateException("create failed")
        }
        val viewModel = buildViewModel(apiService = apiService)

        viewModel.onNameChanged("Weekend Gang")
        viewModel.onSubmit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Weekend Gang", state.name)
        assertFalse(state.isSubmitting)
        assertTrue(state.submissionStatus is CreateFamilySubmissionStatus.Failed)
        assertEquals(
            "Could not create family. Please try again.",
            (state.submissionStatus as CreateFamilySubmissionStatus.Failed).message,
        )
    }

    @Test
    fun retrySubmit_afterFailure_retriesRequestAndNavigatesOnSuccess() = runTest {
        val apiService = FakeApiService().apply {
            createFamilyFailure = IllegalStateException("create failed")
        }
        val viewModel = buildViewModel(apiService = apiService)

        viewModel.onNameChanged("Weekend Gang")
        viewModel.onSubmit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.submissionStatus is CreateFamilySubmissionStatus.Failed)

        apiService.createFamilyFailure = null
        val effectDeferred = backgroundScope.async {
            viewModel.effects.first { it is CreateFamilyEffect.NavigateToCreatedFamily }
        }

        viewModel.onRetrySubmit()
        advanceUntilIdle()

        assertEquals(2, apiService.createFamilyCalls)
        assertEquals(
            CreateFamilyEffect.NavigateToCreatedFamily(familyId = 77),
            effectDeferred.await(),
        )
    }

    @Test
    fun dismissSubmitError_clearsFailedStatus() = runTest {
        val apiService = FakeApiService().apply {
            createFamilyFailure = IllegalStateException("create failed")
        }
        val viewModel = buildViewModel(apiService = apiService)

        viewModel.onNameChanged("Weekend Gang")
        viewModel.onSubmit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.submissionStatus is CreateFamilySubmissionStatus.Failed)

        viewModel.onDismissSubmitError()

        assertEquals(CreateFamilySubmissionStatus.Idle, viewModel.uiState.value.submissionStatus)
    }

    @Test
    fun submit_whenAlreadySubmitting_callsRepositoryOnce() = runTest {
        val apiService = FakeApiService()
        val gate = CompletableDeferred<Unit>()
        apiService.createFamilyGate = gate
        val viewModel = buildViewModel(apiService = apiService)

        viewModel.onNameChanged("Weekend Gang")
        viewModel.onSubmit()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSubmitting)

        viewModel.onSubmit()
        runCurrent()

        assertEquals(1, apiService.createFamilyCalls)

        gate.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun nameInput_stripsControlCharacters_capsAtForty_andMarksTouchedOnBlur() = runTest {
        val viewModel = buildViewModel()

        viewModel.onNameChanged("Weekend\nGang\r\t1234567890123456789012345678901234567890")
        viewModel.onNameFieldBlur()

        val state = viewModel.uiState.value
        assertEquals("WeekendGang12345678901234567890123456789", state.name)
        assertEquals(40, state.name.length)
        assertTrue(state.hasNameBeenTouched)
    }

    @Test
    fun dirtyState_staysTrueAfterUserRevertsBackToInitialValues() = runTest {
        val viewModel = buildViewModel()

        assertFalse(viewModel.uiState.value.isDirty)

        viewModel.onNameChanged("Weekend Gang")
        assertTrue(viewModel.uiState.value.isDirty)

        viewModel.onNameChanged("")
        assertTrue(viewModel.uiState.value.isDirty)
    }

    @Test
    fun iconSelection_marksDirtyEvenWhenSelectingCurrentIcon() = runTest {
        val viewModel = buildViewModel()

        assertFalse(viewModel.uiState.value.isDirty)

        viewModel.onIconSelected(DEFAULT_CREATE_FAMILY_ICON_URL)

        assertTrue(viewModel.uiState.value.isDirty)
    }

    private fun buildViewModel(
        apiService: FakeApiService = FakeApiService(),
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): CreateFamilyViewModel {
        return CreateFamilyViewModel(
            familyRepository = FamilyRepository(apiService),
            savedStateHandle = savedStateHandle,
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    private class FakeApiService : ApiService {
        var createFamilyFailure: Throwable? = null
        var lastCreateRequest: CreateFamilyRequest? = null
        var createFamilyCalls: Int = 0
        var createFamilyGate: CompletableDeferred<Unit>? = null

        override suspend fun login(request: LoginRequest): ApiWrapper<TokenData> = notImplemented()

        override suspend fun getProfile(): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun updateProfile(request: UpdateProfileRequest): ApiWrapper<UserInfo> = notImplemented()

        override suspend fun getAllFamilies(): ApiWrapper<List<FamilyBasic>> = notImplemented()

        override suspend fun getMyFamilies(): ApiWrapper<List<FamilyDetail>> = notImplemented()

        override suspend fun discoverFamilies(): ApiWrapper<List<DiscoverFamily>> = notImplemented()

        override suspend fun getFamilyDetail(familyId: Int): ApiWrapper<FamilyDetail> = notImplemented()

        override suspend fun createFamily(request: CreateFamilyRequest): ApiWrapper<FamilyDetail> {
            createFamilyCalls += 1
            lastCreateRequest = request
            createFamilyGate?.await()
            createFamilyFailure?.let { throw it }
            return ApiWrapper(
                FamilyDetail(
                    id = 77,
                    name = request.name,
                    iconUrl = request.iconUrl,
                    isMember = true,
                    familyCode = "ABC123",
                    members = listOf(
                        MemberInfo(
                            id = 10,
                            fullName = "Labpro ITB",
                            email = "labpro@std.stei.itb.ac.id",
                        ),
                    ),
                ),
            )
        }

        override suspend fun joinFamily(request: JoinRequest): ApiWrapper<JoinResult> = notImplemented()

        override suspend fun leaveFamily(request: LeaveRequest): ApiWrapper<LeaveResult> = notImplemented()

        private fun <T> notImplemented(): ApiWrapper<T> {
            throw UnsupportedOperationException("Not needed for CreateFamilyViewModel tests")
        }
    }
}
