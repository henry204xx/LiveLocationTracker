package com.if3210.nimons360.ui.families

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.data.repository.PinnedFamilyRepository
import com.if3210.nimons360.di.IoDispatcher
import com.if3210.nimons360.model.FamilyBasic
import com.if3210.nimons360.util.Result
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import timber.log.Timber

internal const val SAVED_STATE_KEY_FAMILIES_QUERY = "families_query"
internal const val SAVED_STATE_KEY_FAMILIES_TAB = "families_tab"

@HiltViewModel
class FamiliesViewModel @Inject constructor(
    private val familyRepository: FamilyRepository,
    private val pinnedFamilyRepository: PinnedFamilyRepository,
    private val savedStateHandle: SavedStateHandle,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val searchQueryFlow = savedStateHandle.getStateFlow(SAVED_STATE_KEY_FAMILIES_QUERY, "")
    private val selectedTabFlow = savedStateHandle.getStateFlow(
        SAVED_STATE_KEY_FAMILIES_TAB,
        FamiliesTab.ALL.name,
    ).map(FamiliesTab::fromSavedValue)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = FamiliesTab.ALL,
        )

    private val pinnedIdsFlow = pinnedFamilyRepository.getPinnedIdsFlow()
        .catch { throwable ->
            Timber.tag(TAG).w(throwable, "event=families_pinned_ids_flow_failed")
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptySet(),
        )

    private val remoteState = MutableStateFlow(FamiliesRemoteState())
    private val loadingState = MutableStateFlow(FamiliesLoadingState())
    private val pendingPinIds = MutableStateFlow<Set<Int>>(emptySet())
    private val fatalErrorMessage = MutableStateFlow<String?>(null)
    private val softMessage = MutableStateFlow<String?>(null)

    private val baseUiStateFlow = combine(
        searchQueryFlow,
        selectedTabFlow,
        pinnedIdsFlow,
        remoteState,
        loadingState,
    ) { query, selectedTab, pinnedIds, remote, loading ->
        FamiliesBaseUiState(
            query = query,
            selectedTab = selectedTab,
            pinnedIds = pinnedIds,
            remote = remote,
            loading = loading,
        )
    }

    val uiState: StateFlow<FamiliesUiState> = baseUiStateFlow
        .combine(pendingPinIds) { base, pendingPins -> base to pendingPins }
        .combine(fatalErrorMessage) { (base, pendingPins), fatalError ->
            Triple(base, pendingPins, fatalError)
        }
        .combine(softMessage) { (base, pendingPins, fatalError), soft ->
        val sections = buildFamiliesVisibleSections(
            allFamilies = base.remote.allFamilies,
            myFamilyIds = base.remote.myFamilyIds,
            pinnedIds = base.pinnedIds,
            pendingPinIds = pendingPins,
            selectedTab = base.selectedTab,
            query = base.query,
        )

        FamiliesUiState(
            searchQuery = base.query,
            selectedTab = base.selectedTab,
            isInitialLoading = base.loading.isInitialLoading,
            isRefreshing = base.loading.isRefreshing,
            pinnedFamilies = sections.pinned,
            otherFamilies = sections.others,
            fatalErrorMessage = fatalError.takeIf { base.remote.allFamilies.isEmpty() },
            softMessage = soft.takeUnless { fatalError != null && base.remote.allFamilies.isEmpty() },
            hasLoadedContent = base.remote.allFamilies.isNotEmpty(),
        )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = FamiliesUiState(isInitialLoading = true),
        )

    init {
        loadFamilies(source = LoadSource.INITIAL)
    }

    fun onSearchQueryChange(query: String) {
        val sanitizedQuery = query
            .replace(CONTROL_CHARACTER_REGEX, "")
            .take(MAX_QUERY_LENGTH)

        if (sanitizedQuery == searchQueryFlow.value) {
            return
        }

        savedStateHandle[SAVED_STATE_KEY_FAMILIES_QUERY] = sanitizedQuery
        Timber.tag(TAG).i("event=families_search_changed query_length=%d", sanitizedQuery.trim().length)
    }

    fun onTabSelected(tab: FamiliesTab) {
        if (tab == selectedTabFlow.value) {
            return
        }

        savedStateHandle[SAVED_STATE_KEY_FAMILIES_TAB] = tab.name
        Timber.tag(TAG).i("event=families_tab_changed tab=%s", tab.name.lowercase())
    }

    fun refresh() {
        loadFamilies(source = LoadSource.MANUAL_REFRESH)
    }

    fun refreshFromReconnect() {
        loadFamilies(source = LoadSource.RECONNECT)
    }

    fun onPinClicked(familyId: Int) {
        if (pendingPinIds.value.contains(familyId)) {
            return
        }

        val isPinned = pinnedIdsFlow.value.contains(familyId)
        val action = if (isPinned) PinAction.UNPIN else PinAction.PIN

        softMessage.value = null
        pendingPinIds.update { current -> current + familyId }
        Timber.tag(TAG).i(
            "event=family_pin_start family_id=%d action=%s",
            familyId,
            action.logValue,
        )

        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                when (action) {
                    PinAction.PIN -> pinnedFamilyRepository.pinFamily(familyId)
                    PinAction.UNPIN -> pinnedFamilyRepository.unpinFamily(familyId)
                }
            }

            when (result) {
                is Result.Success -> {
                    Timber.tag(TAG).i(
                        "event=family_pin_success family_id=%d action=%s",
                        familyId,
                        action.logValue,
                    )
                }

                is Result.Error -> {
                    Timber.tag(TAG).e(
                        result.exception,
                        "event=family_pin_failed family_id=%d action=%s",
                        familyId,
                        action.logValue,
                    )
                    softMessage.value = PIN_UPDATE_FAILED_MESSAGE
                }

                Result.Loading -> Unit
            }

            pendingPinIds.update { current -> current - familyId }
        }
    }

    private fun loadFamilies(source: LoadSource) {
        val currentLoading = loadingState.value
        if (currentLoading.isInitialLoading || currentLoading.isRefreshing) {
            return
        }

        val hasExistingContent = remoteState.value.allFamilies.isNotEmpty()
        loadingState.value = FamiliesLoadingState(
            isInitialLoading = !hasExistingContent,
            isRefreshing = hasExistingContent,
        )
        fatalErrorMessage.value = null
        softMessage.value = null

        Timber.tag(TAG).i("event=families_load_start source=%s", source.logValue)

        viewModelScope.launch {
            val previousRemoteState = remoteState.value
            val previousHasContent = previousRemoteState.allFamilies.isNotEmpty()

            val (allFamiliesResult, myFamiliesResult) = withContext(ioDispatcher) {
                supervisorScope {
                    val allFamiliesDeferred = async { familyRepository.getAllFamilies() }
                    val myFamiliesDeferred = async { familyRepository.getMyFamilies() }
                    allFamiliesDeferred.await() to myFamiliesDeferred.await()
                }
            }

            when (allFamiliesResult) {
                is Result.Success -> {
                    val resolvedMyFamilyIds = when (myFamiliesResult) {
                        is Result.Success -> myFamiliesResult.data.mapTo(linkedSetOf()) { family -> family.id }
                        is Result.Error -> previousRemoteState.myFamilyIds
                        Result.Loading -> previousRemoteState.myFamilyIds
                    }

                    remoteState.value = FamiliesRemoteState(
                        allFamilies = allFamiliesResult.data,
                        myFamilyIds = resolvedMyFamilyIds,
                    )

                    if (myFamiliesResult is Result.Error) {
                        softMessage.value = PARTIAL_ERROR_MESSAGE
                        Timber.tag(TAG).w(
                            myFamiliesResult.exception,
                            "event=families_load_partial all_count=%d my_count=%d pinned_count=%d reason=my_families_failed",
                            allFamiliesResult.data.size,
                            resolvedMyFamilyIds.size,
                            pinnedIdsFlow.value.size,
                        )
                    } else {
                        Timber.tag(TAG).i(
                            "event=families_load_success all_count=%d my_count=%d pinned_count=%d",
                            allFamiliesResult.data.size,
                            resolvedMyFamilyIds.size,
                            pinnedIdsFlow.value.size,
                        )
                    }
                }

                is Result.Error -> {
                    if (previousHasContent) {
                        softMessage.value = PARTIAL_ERROR_MESSAGE
                        Timber.tag(TAG).w(
                            allFamiliesResult.exception,
                            "event=families_load_partial all_count=%d my_count=%d pinned_count=%d reason=all_families_failed",
                            previousRemoteState.allFamilies.size,
                            previousRemoteState.myFamilyIds.size,
                            pinnedIdsFlow.value.size,
                        )
                    } else {
                        fatalErrorMessage.value = allFamiliesResult.message.ifBlank { GENERIC_ERROR_MESSAGE }
                        Timber.tag(TAG).e(
                            allFamiliesResult.exception,
                            "event=families_load_fatal source=%s",
                            source.logValue,
                        )
                    }
                }

                Result.Loading -> Unit
            }

            loadingState.value = FamiliesLoadingState()
        }
    }

    private enum class LoadSource(val logValue: String) {
        INITIAL("initial"),
        MANUAL_REFRESH("manual_refresh"),
        RECONNECT("reconnect"),
    }

    private enum class PinAction(val logValue: String) {
        PIN("pin"),
        UNPIN("unpin"),
    }

    private data class FamiliesRemoteState(
        val allFamilies: List<FamilyBasic> = emptyList(),
        val myFamilyIds: Set<Int> = emptySet(),
    )

    private data class FamiliesLoadingState(
        val isInitialLoading: Boolean = false,
        val isRefreshing: Boolean = false,
    )

    private data class FamiliesBaseUiState(
        val query: String,
        val selectedTab: FamiliesTab,
        val pinnedIds: Set<Int>,
        val remote: FamiliesRemoteState,
        val loading: FamiliesLoadingState,
    )

    private companion object {
        const val TAG = "FamiliesViewModel"
        const val MAX_QUERY_LENGTH = 100
        val CONTROL_CHARACTER_REGEX = Regex("[\\p{Cntrl}]")
        const val PARTIAL_ERROR_MESSAGE = "Couldn't refresh all sections. Showing the latest available data."
        const val GENERIC_ERROR_MESSAGE = "Something went wrong while loading Families."
        const val PIN_UPDATE_FAILED_MESSAGE = "Couldn't update the pinned family. Please try again."
    }
}
