package com.if3210.nimons360.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.di.IoDispatcher
import com.if3210.nimons360.util.Result
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import timber.log.Timber

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val familyRepository: FamilyRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private enum class LoadSource(val logValue: String) {
        INITIAL("initial"),
        MANUAL_REFRESH("manual_refresh"),
        MEMBERSHIP_CHANGED("membership_changed"),
    }

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadHome(source = LoadSource.INITIAL)
    }

    fun refresh() {
        loadHome(source = LoadSource.MANUAL_REFRESH)
    }

    fun refreshFromMembershipChanged() {
        loadHome(source = LoadSource.MEMBERSHIP_CHANGED)
    }

    private fun loadHome(source: LoadSource) {
        val currentState = _uiState.value
        if (currentState.isInitialLoading || currentState.isRefreshing) {
            Timber.tag(TAG).d(
                "event=home_load_skipped source=%s reason=in_flight",
                source.logValue,
            )
            return
        }

        val hasExistingContent = currentState.myFamilies.isNotEmpty() || currentState.discoverFamilies.isNotEmpty()
        val isRefresh = source != LoadSource.INITIAL
        _uiState.update {
            it.copy(
                isInitialLoading = !isRefresh && !hasExistingContent,
                isRefreshing = isRefresh,
                errorMessage = null,
            )
        }

        Timber.tag(TAG).i(
            "event=home_load_start source=%s has_existing_content=%s",
            source.logValue,
            hasExistingContent,
        )

        viewModelScope.launch {
            val previousState = currentState
            val (myFamiliesResult, discoverFamiliesResult) = withContext(ioDispatcher) {
                supervisorScope {
                    val myFamiliesDeferred = async { familyRepository.getMyFamilies() }
                    val discoverFamiliesDeferred = async { familyRepository.discoverFamilies() }
                    myFamiliesDeferred.await() to discoverFamiliesDeferred.await()
                }
            }

            val myFamiliesError = myFamiliesResult as? Result.Error
            val discoverFamiliesError = discoverFamiliesResult as? Result.Error

            if (myFamiliesError != null) {
                Timber.tag(TAG).e(
                    myFamiliesError.exception,
                    "event=home_my_families_failed message=%s",
                    myFamiliesError.message,
                )
            }
            if (discoverFamiliesError != null) {
                Timber.tag(TAG).e(
                    discoverFamiliesError.exception,
                    "event=home_discover_families_failed message=%s",
                    discoverFamiliesError.message,
                )
            }

            val resolvedMyFamilies = myFamiliesResult.toMyFamilies(previousState, isRefresh)
            val resolvedDiscoverFamilies = discoverFamiliesResult.toDiscoverFamilies(previousState, isRefresh)
            val errors = listOfNotNull(
                myFamiliesError?.message,
                discoverFamiliesError?.message,
            )
            val failedSectionsCount = listOfNotNull(myFamiliesError, discoverFamiliesError).size

            when {
                failedSectionsCount == 0 -> {
                    Timber.tag(TAG).i(
                        "event=home_load_success source=%s my_count=%d discover_count=%d",
                        source.logValue,
                        resolvedMyFamilies.size,
                        resolvedDiscoverFamilies.size,
                    )
                }

                resolvedMyFamilies.isNotEmpty() || resolvedDiscoverFamilies.isNotEmpty() -> {
                    Timber.tag(TAG).w(
                        "event=home_load_partial source=%s my_count=%d discover_count=%d failed_sections=%d",
                        source.logValue,
                        resolvedMyFamilies.size,
                        resolvedDiscoverFamilies.size,
                        failedSectionsCount,
                    )
                }

                else -> {
                    val fatalException = myFamiliesError?.exception ?: discoverFamiliesError?.exception
                    Timber.tag(TAG).e(
                        fatalException,
                        "event=home_load_fatal source=%s failed_sections=%d",
                        source.logValue,
                        failedSectionsCount,
                    )
                }
            }

            _uiState.update {
                it.copy(
                    isInitialLoading = false,
                    isRefreshing = false,
                    myFamilies = resolvedMyFamilies,
                    discoverFamilies = resolvedDiscoverFamilies,
                    errorMessage = resolveErrorMessage(
                        errors = errors,
                        myFamilies = resolvedMyFamilies,
                        discoverFamilies = resolvedDiscoverFamilies,
                    ),
                    isEmpty = resolvedMyFamilies.isEmpty() && resolvedDiscoverFamilies.isEmpty(),
                )
            }
        }
    }

    private fun Result<List<com.if3210.nimons360.model.FamilyDetail>>.toMyFamilies(
        previousState: HomeUiState,
        isRefresh: Boolean,
    ): List<HomeFamilyCardUiModel> {
        return when (this) {
            is Result.Success -> mapMyFamiliesToUiModels(data)
            is Result.Error -> if (isRefresh) previousState.myFamilies else emptyList()
            Result.Loading -> previousState.myFamilies
        }
    }

    private fun Result<List<com.if3210.nimons360.model.DiscoverFamily>>.toDiscoverFamilies(
        previousState: HomeUiState,
        isRefresh: Boolean,
    ): List<HomeDiscoverRowUiModel> {
        return when (this) {
            is Result.Success -> mapDiscoverFamiliesToUiModels(data)
            is Result.Error -> if (isRefresh) previousState.discoverFamilies else emptyList()
            Result.Loading -> previousState.discoverFamilies
        }
    }

    private fun resolveErrorMessage(
        errors: List<String>,
        myFamilies: List<HomeFamilyCardUiModel>,
        discoverFamilies: List<HomeDiscoverRowUiModel>,
    ): String? {
        if (errors.isEmpty()) {
            return null
        }

        val hasContent = myFamilies.isNotEmpty() || discoverFamilies.isNotEmpty()
        if (hasContent) {
            return "Couldn't refresh all sections. Showing the latest available data."
        }

        return errors.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: "Something went wrong while loading Home."
    }

    private companion object {
        const val TAG = "HomeViewModel"
    }
}
