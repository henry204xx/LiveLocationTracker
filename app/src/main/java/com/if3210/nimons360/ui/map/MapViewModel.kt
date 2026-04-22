package com.if3210.nimons360.ui.map

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.if3210.nimons360.data.local.entity.FavoriteLocationEntity
import com.if3210.nimons360.data.repository.FavoriteLocationRepository
import com.if3210.nimons360.data.remote.WebSocketManager
import com.if3210.nimons360.data.repository.FamilyRepository
import com.if3210.nimons360.data.repository.ProfileRepository
import com.if3210.nimons360.model.BatteryInfo
import com.if3210.nimons360.model.FamilyDetail
import com.if3210.nimons360.model.MemberPresence
import com.if3210.nimons360.model.NetworkStatus
import com.if3210.nimons360.model.PresencePayload
import com.if3210.nimons360.model.UserInfo
import com.if3210.nimons360.sensor.BatteryMonitor
import com.if3210.nimons360.sensor.NetworkSensor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.if3210.nimons360.sensor.OrientationSensor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import org.osmdroid.util.GeoPoint
import javax.inject.Inject

data class MapUiState(
    val userLocation: GeoPoint? = null,
    val userRotation: Float = 0f,
    val isPermissionGranted: Boolean = false,
    val zoomLevel: Double = 15.0,
    val centerPoint: GeoPoint = GeoPoint(-6.891, 107.610), // Default: Labpro ITB
    val memberPresences: Map<Int, MemberPresence> = emptyMap(),
    val filteredMemberPresences: Map<Int, MemberPresence> = emptyMap(),
    val currentUserInfo: UserInfo? = null,
    val currentBatteryInfo: BatteryInfo? = null,
    val currentNetworkStatus: NetworkStatus = NetworkStatus.Disconnected,
    val myFamilies: List<FamilyDetail> = emptyList(),
    val selectedFamilyId: Int? = null, // null means "All Families"
    val selectedMember: MemberPresence? = null,
    val favoriteLocations: List<FavoriteLocationEntity> = emptyList(),
    val selectedFavoriteLocation: FavoriteLocationEntity? = null,
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList()
)

data class SearchResult(
    val type: SearchResultType, // FAVORITE, MEMBER, COORDINATE
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val originalData: Any? = null // Untuk referensi tambahan
)

enum class SearchResultType {
    FAVORITE, MEMBER, COORDINATE
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val webSocketManager: WebSocketManager,
    private val profileRepository: ProfileRepository,
    private val familyRepository: FamilyRepository,
    private val favoriteLocationRepository: FavoriteLocationRepository,
    private val batteryMonitor: BatteryMonitor,
    private val networkSensor: NetworkSensor,
    private val orientationSensor: OrientationSensor,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MapUiState())
    val uiState = _uiState.asStateFlow()

    init {
        fetchInitialData()
        observeSensors()
        observeWebSocket()
        observeFavoriteLocations()
    }

    private fun fetchInitialData() {
        viewModelScope.launch {
            val profileResult = profileRepository.getProfile()
            if (profileResult is com.if3210.nimons360.util.Result.Success) {
                _uiState.update { it.copy(currentUserInfo = profileResult.data) }
            }

            val familiesResult = familyRepository.getMyFamilies()
            if (familiesResult is com.if3210.nimons360.util.Result.Success) {
                _uiState.update { it.copy(myFamilies = familiesResult.data) }
            }
        }
    }

    private fun observeSensors() {
        viewModelScope.launch {
            orientationSensor.azimuth.collect { azimuth ->
                _uiState.update { it.copy(userRotation = azimuth) }
            }
        }

        viewModelScope.launch {
            batteryMonitor.batteryInfo.collect { battery ->
                _uiState.update { it.copy(currentBatteryInfo = battery) }
            }
        }

        viewModelScope.launch {
            networkSensor.networkStatus.collect { network ->
                _uiState.update { it.copy(currentNetworkStatus = network) }
            }
        }

        viewModelScope.launch {
            combine(
                _uiState.map { it.userLocation }.distinctUntilChanged(),
                _uiState.map { it.currentUserInfo }.distinctUntilChanged(),
                _uiState.map { it.currentBatteryInfo }.distinctUntilChanged(),
                _uiState.map { it.currentNetworkStatus }.distinctUntilChanged(),
                _uiState.map { it.userRotation }.distinctUntilChanged()
            ) { location, user, battery, network, rotation ->
                if (location != null && user != null && battery != null) {
                    val internetStatus = when (network) {
                        is NetworkStatus.Connected -> network.type.apiValue
                        else -> "offline"
                    }

                    PresencePayload(
                        name = user.fullName,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        rotation = rotation.toDouble(),
                        batteryLevel = battery.level,
                        isCharging = battery.isCharging,
                        internetStatus = internetStatus
                    )
                } else {
                    null
                }
            }.collect { payload ->
                payload?.let { webSocketManager.updatePresencePayload(it) }
            }
        }
    }

    fun startOrientationSensor() {
        orientationSensor.start()
    }

    fun stopOrientationSensor() {
        orientationSensor.stop()
    }

    private fun observeWebSocket() {
        viewModelScope.launch {
            combine(
                webSocketManager.memberPresences,
                _uiState.map { it.selectedFamilyId }.distinctUntilChanged(),
                _uiState.map { it.myFamilies }.distinctUntilChanged()
            ) { presences, selectedId, families ->
                if (selectedId == null) {
                    presences
                } else {
                    val family = families.find { it.id == selectedId }
                    val memberEmails = family?.members?.map { it.email }?.toSet() ?: emptySet()
                    presences.filter { it.value.email in memberEmails }
                }
            }.collect { filteredPresences ->
                _uiState.update { 
                    it.copy(
                        memberPresences = webSocketManager.memberPresences.value,
                        filteredMemberPresences = filteredPresences
                    ) 
                }
            }
        }
    }

    fun selectFamily(familyId: Int?) {
        _uiState.update { it.copy(selectedFamilyId = familyId) }
    }

    fun selectMember(member: MemberPresence?) {
        _uiState.update { it.copy(selectedMember = member) }
    }

    fun connectWebSocket() {
        viewModelScope.launch {
            webSocketManager.grantLocationSharingConsentAndEnableSharing()
            webSocketManager.connect()
        }
    }

    fun disconnectWebSocket() {
        webSocketManager.disconnect()
    }

    fun updateUserLocation(location: Location) {
        val geoPoint = GeoPoint(location.latitude, location.longitude)
        _uiState.update { state ->
            state.copy(userLocation = geoPoint)
        }
    }

    private fun observeFavoriteLocations() {
        viewModelScope.launch {
            favoriteLocationRepository.getAllFavoriteLocationsFlow().collect { locations ->
                _uiState.update { it.copy(favoriteLocations = locations) }
            }
        }
    }

    fun addFavoriteLocation(label: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            favoriteLocationRepository.saveFavoriteLocation(latitude, longitude, label)
        }
    }

    fun deleteFavoriteLocation(id: Int) {
        viewModelScope.launch {
            favoriteLocationRepository.deleteFavoriteLocation(id)
            if (_uiState.value.selectedFavoriteLocation?.id == id) {
                _uiState.update { it.copy(selectedFavoriteLocation = null) }
            }
        }
    }

    fun selectFavoriteLocation(favorite: FavoriteLocationEntity?) {
        _uiState.update { it.copy(selectedFavoriteLocation = favorite) }
    }

    fun updatePermissionStatus(granted: Boolean) {
        _uiState.update { state ->
            state.copy(isPermissionGranted = granted)
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        if (query.length >= 2) {
            performSearch(query)
        } else {
            _uiState.update { it.copy(searchResults = emptyList()) }
        }
    }

    fun performSearch(query: String) {
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList()) }
            return
        }

        val results = mutableListOf<SearchResult>()

        // 1. Search favorite locations
        val favorites = _uiState.value.favoriteLocations.filter {
            it.label.contains(query, ignoreCase = true)
        }.map {
            SearchResult(
                type = SearchResultType.FAVORITE,
                title = it.label,
                subtitle = "Favorite Location",
                latitude = it.latitude,
                longitude = it.longitude,
                originalData = it
            )
        }
        results.addAll(favorites)

        // 2. Search family members (active)
        val currentUserId = _uiState.value.currentUserInfo?.id ?: -1
        val members = _uiState.value.memberPresences.values.filter {
            it.userId != currentUserId && it.fullName.contains(query, ignoreCase = true)
        }.map {
            SearchResult(
                type = SearchResultType.MEMBER,
                title = it.fullName,
                subtitle = "Member • ${it.email}",
                latitude = it.latitude,
                longitude = it.longitude,
                originalData = it
            )
        }
        results.addAll(members)

        // 3. Parse coordinates
        parseCoordinates(query)?.let { (lat, lng) ->
            results.add(
                SearchResult(
                    type = SearchResultType.COORDINATE,
                    title = "Coordinates",
                    subtitle = "$lat, $lng",
                    latitude = lat,
                    longitude = lng
                )
            )
        }

        _uiState.update { it.copy(searchResults = results) }
    }

    private fun parseCoordinates(query: String): Pair<Double, Double>? {
        val pattern = Regex("""(-?\d+\.?\d*)\s*[, ]\s*(-?\d+\.?\d*)""")
        val cleanedQuery = query.replace("lat:", "", ignoreCase = true)
            .replace("lng:", "", ignoreCase = true)
            .replace("long:", "", ignoreCase = true)
        
        val match = pattern.find(cleanedQuery)
        return match?.destructured?.let { (lat, lng) ->
            val latVal = lat.toDoubleOrNull()
            val lngVal = lng.toDoubleOrNull()
            if (latVal != null && lngVal != null) latVal to lngVal else null
        }
    }

    fun clearSearchResults() {
        _uiState.update { it.copy(searchResults = emptyList(), searchQuery = "") }
    }

    fun moveCameraTo(latitude: Double, longitude: Double) {
        _uiState.update { it.copy(centerPoint = GeoPoint(latitude, longitude), zoomLevel = 15.0) }
    }
}
