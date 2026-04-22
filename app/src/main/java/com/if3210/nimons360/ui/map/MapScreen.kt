package com.if3210.nimons360.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.if3210.nimons360.R
import com.if3210.nimons360.data.local.entity.FavoriteLocationEntity
import com.if3210.nimons360.model.BatteryInfo
import com.if3210.nimons360.model.FamilyDetail
import com.if3210.nimons360.model.MemberPresence
import com.if3210.nimons360.model.NetworkStatus
import com.if3210.nimons360.model.UserInfo
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

private val MapSecondaryTextColor = Color(0xFF49454F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(viewModel: MapViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val memberIcons = remember { mutableStateMapOf<Int, Drawable>() }
    val userIcon = remember { mutableStateOf<Drawable?>(null) }
    
    // Load icons
    LaunchedEffect(uiState.filteredMemberPresences, uiState.currentUserInfo) {
        // Load user icon (with arrow)
        if (userIcon.value == null && uiState.currentUserInfo != null) {
            val drawable = createCircularMarkerIcon(
                context,
                null, 
                uiState.currentUserInfo?.fullName?.firstOrNull()?.toString() ?: "U",
                Color(0xFF1976D2),
                showArrow = true
            )
            userIcon.value = drawable
        }

        // Load member icons (no arrow)
        uiState.filteredMemberPresences.forEach { (userId, presence) ->
            if (!memberIcons.containsKey(userId)) {
                val drawable = createCircularMarkerIcon(
                    context,
                    null,
                    presence.fullName.firstOrNull()?.toString() ?: "?",
                    Color(0xFFD32F2F),
                    showArrow = false
                )
                memberIcons[userId] = drawable
            }
        }
    }

    val sheetState = rememberModalBottomSheetState()
    var showBottomSheet by remember { mutableStateOf(false) }
    var showFavoriteSheet by remember { mutableStateOf(false) }
    var showAddFavoriteDialog by remember { mutableStateOf(false) }
    var pendingFavoriteLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var favoriteLabel by remember { mutableStateOf("") }

    val searchSheetState = rememberModalBottomSheetState()
    var showSearchSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.selectedMember) {
        showBottomSheet = uiState.selectedMember != null
    }

    LaunchedEffect(uiState.selectedFavoriteLocation) {
        showFavoriteSheet = uiState.selectedFavoriteLocation != null
    }

    if (showSearchSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showSearchSheet = false
            },
            sheetState = searchSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            SearchResultsContent(
                results = uiState.searchResults,
                onResultClick = { result ->
                    viewModel.moveCameraTo(result.latitude, result.longitude)
                    when (result.type) {
                        SearchResultType.MEMBER -> {
                            val member = result.originalData as? MemberPresence
                            viewModel.selectMember(member)
                        }
                        SearchResultType.FAVORITE -> {
                            val favorite = result.originalData as? FavoriteLocationEntity
                            viewModel.selectFavoriteLocation(favorite)
                        }
                        SearchResultType.COORDINATE -> {
                            // Already moved camera
                        }
                    }
                    showSearchSheet = false
                    viewModel.clearSearchResults()
                }
            )
        }
    }

    if (showAddFavoriteDialog) {
        AlertDialog(
            onDismissRequest = { showAddFavoriteDialog = false },
            title = { Text("Add Favorite Location") },
            text = {
                Column {
                    Text("Give a name for this location:")
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = favoriteLabel,
                        onValueChange = { favoriteLabel = it },
                        placeholder = { Text("e.g. Home, Office") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingFavoriteLocation?.let {
                            viewModel.addFavoriteLocation(favoriteLabel, it.latitude, it.longitude)
                        }
                        showAddFavoriteDialog = false
                        favoriteLabel = ""
                    },
                    enabled = favoriteLabel.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFavoriteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showFavoriteSheet && uiState.selectedFavoriteLocation != null) {
        ModalBottomSheet(
            onDismissRequest = {
                showFavoriteSheet = false
                viewModel.selectFavoriteLocation(null)
            },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            FavoriteLocationDetailContent(
                favorite = uiState.selectedFavoriteLocation!!,
                onDelete = {
                    viewModel.deleteFavoriteLocation(uiState.selectedFavoriteLocation!!.id)
                    showFavoriteSheet = false
                },
                onClose = {
                    showFavoriteSheet = false
                    viewModel.selectFavoriteLocation(null)
                }
            )
        }
    }

    if (showBottomSheet && uiState.selectedMember != null) {
        ModalBottomSheet(
            onDismissRequest = { 
                showBottomSheet = false
                viewModel.selectMember(null)
            },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            MemberPresenceDetailContent(
                presence = uiState.selectedMember!!,
                onClose = {
                    showBottomSheet = false
                    viewModel.selectMember(null)
                }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real OSM Map
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(uiState.zoomLevel)
                    controller.setCenter(uiState.centerPoint)

                    // Add Events Overlay for Long Press
                    val mReceive = object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            return false
                        }

                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            p?.let {
                                pendingFavoriteLocation = it
                                showAddFavoriteDialog = true
                            }
                            return true
                        }
                    }
                    overlays.add(MapEventsOverlay(mReceive))
                }
            },
            update = { mapView ->
                // Clear existing markers (but keep MapEventsOverlay)
                mapView.overlays.removeAll { it is Marker }

                // Add favorite location markers
                uiState.favoriteLocations.forEach { favorite ->
                    val favoriteMarker = Marker(mapView)
                    favoriteMarker.position = GeoPoint(favorite.latitude, favorite.longitude)
                    favoriteMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    favoriteMarker.title = favorite.label
                    
                    // Specific Icon for Favorite (Yellow Star)
                    val starDrawable = ContextCompat.getDrawable(context, android.R.drawable.btn_star_big_on)
                    favoriteMarker.icon = starDrawable
                    
                    favoriteMarker.setOnMarkerClickListener { _, _ ->
                        viewModel.selectFavoriteLocation(favorite)
                        true
                    }
                    mapView.overlays.add(favoriteMarker)
                }

                // Add user marker
                uiState.userLocation?.let {
                    val userMarker = Marker(mapView)
                    userMarker.position = it
                    userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    userMarker.title = uiState.currentUserInfo?.fullName ?: "Anda"
                    
                    // Set custom icon with profile + arrow
                    userIcon.value?.let { icon ->
                        userMarker.icon = icon
                    } ?: run {
                        val icon = ContextCompat.getDrawable(context, R.drawable.ic_navigation_arrow)
                        userMarker.icon = icon
                    }
                    
                    userMarker.rotation = uiState.userRotation
                    
                    userMarker.setOnMarkerClickListener { marker, _ ->
                        val myPresence = MemberPresence(
                            userId = 0,
                            email = uiState.currentUserInfo?.email ?: "",
                            fullName = uiState.currentUserInfo?.fullName ?: "Anda",
                            latitude = marker.position.latitude,
                            longitude = marker.position.longitude,
                            rotation = uiState.userRotation.toDouble(),
                            batteryLevel = uiState.currentBatteryInfo?.level ?: 0,
                            isCharging = uiState.currentBatteryInfo?.isCharging ?: false,
                            internetStatus = when (val ns = uiState.currentNetworkStatus) {
                                is NetworkStatus.Connected -> ns.type.apiValue
                                else -> "offline"
                            }
                        )
                        viewModel.selectMember(myPresence)
                        true
                    }
                    
                    mapView.overlays.add(userMarker)
                }

                // Add member markers (Filtered)
                uiState.filteredMemberPresences.forEach { (userId, presence) ->
                    val memberMarker = Marker(mapView)
                    memberMarker.position = GeoPoint(presence.latitude, presence.longitude)
                    memberMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    memberMarker.title = presence.fullName
                    memberMarker.snippet = "Battery: ${presence.batteryLevel}% | ${presence.internetStatus}"
                    
                    memberMarker.rotation = 0f // Static for others

                    memberIcons[userId]?.let {
                        memberMarker.icon = it
                    }

                    memberMarker.setOnMarkerClickListener { _, _ ->
                        viewModel.selectMember(presence)
                        true
                    }

                    mapView.overlays.add(memberMarker)
                }

                mapView.invalidate()
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 16.dp)
        ) {
            SearchBar(
                modifier = Modifier.padding(horizontal = 16.dp),
                query = uiState.searchQuery,
                onQueryChange = { viewModel.onSearchQueryChange(it) },
                onSearch = { 
                    viewModel.performSearch(it)
                    showSearchSheet = true
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            FilterChips(
                modifier = Modifier.fillMaxWidth(),
                families = uiState.myFamilies,
                selectedFamilyId = uiState.selectedFamilyId,
                onFamilySelected = { viewModel.selectFamily(it) }
            )
            
            Spacer(modifier = Modifier.weight(1f))

            MemberDetailCard(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                userInfo = uiState.currentUserInfo,
                location = uiState.userLocation,
                batteryInfo = uiState.currentBatteryInfo,
                networkStatus = uiState.currentNetworkStatus
            )
        }
    }
}

fun createCircularMarkerIcon(
    context: android.content.Context,
    bitmap: Bitmap?,
    initial: String,
    backgroundColor: Color,
    showArrow: Boolean = false
): Drawable {
    val size = 100
    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    
    val paint = Paint()
    val centerX = size / 2f
    val centerY = size / 2f
    val radius = size / 3f
    
    paint.isAntiAlias = true
    canvas.drawARGB(0, 0, 0, 0)
    
    if (showArrow) {
        // Draw Navigation Arrow at the TOP
        paint.style = Paint.Style.FILL
        paint.color = backgroundColor.toArgb()
        val path = Path()
        path.moveTo(centerX, 0f) // Tip
        path.lineTo(centerX - 12f, centerY - radius + 5f)
        path.lineTo(centerX + 12f, centerY - radius + 5f)
        path.close()
        canvas.drawPath(path, paint)
        
        // White border for arrow tip
        paint.style = Paint.Style.STROKE
        paint.color = android.graphics.Color.WHITE
        paint.strokeWidth = 2f
        canvas.drawPath(path, paint)
    }

    // Draw Background Circle
    paint.style = Paint.Style.FILL
    paint.color = backgroundColor.toArgb()
    canvas.drawCircle(centerX, centerY, radius, paint)
    
    if (bitmap != null) {
        val rect = Rect((centerX - radius).toInt(), (centerY - radius).toInt(), (centerX + radius).toInt(), (centerY + radius).toInt())
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(bitmap, null, rect, paint)
    } else {
        // Draw Initial text
        paint.color = android.graphics.Color.WHITE
        paint.textSize = radius
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        val fontMetrics = paint.fontMetrics
        val y = centerY - (fontMetrics.ascent + fontMetrics.descent) / 2f
        canvas.drawText(initial, centerX, y, paint)
    }
    
    // Draw white border for circle
    paint.xfermode = null
    paint.style = Paint.Style.STROKE
    paint.color = android.graphics.Color.WHITE
    paint.strokeWidth = 4f
    canvas.drawCircle(centerX, centerY, radius - 2f, paint)
    
    return BitmapDrawable(context.resources, output)
}

@Composable
fun SearchBar(
    modifier: Modifier = Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        shadowElevation = 4.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = MapSecondaryTextColor)
            Spacer(modifier = Modifier.width(8.dp))
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = "Search location or member...",
                        color = MapSecondaryTextColor,
                        fontSize = 16.sp
                    )
                },
                modifier = Modifier.weight(1f),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    onSearch(query)
                    focusManager.clearFocus()
                })
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = MapSecondaryTextColor)
                }
            }
        }
    }
}

@Composable
fun SearchResultsContent(
    results: List<SearchResult>,
    onResultClick: (SearchResult) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = "Search Results",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )

        if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No results found", color = MapSecondaryTextColor)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth()
            ) {
                items(results) { result ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onResultClick(result) }
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = when (result.type) {
                            SearchResultType.FAVORITE -> Icons.Default.Star
                            SearchResultType.MEMBER -> Icons.Default.Person
                            SearchResultType.COORDINATE -> Icons.Default.LocationOn
                        }
                        val iconColor = when (result.type) {
                            SearchResultType.FAVORITE -> Color(0xFFFFC107)
                            SearchResultType.MEMBER -> Color(0xFFD32F2F)
                            SearchResultType.COORDINATE -> Color(0xFF1976D2)
                        }

                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = iconColor.copy(alpha = 0.1f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
                            }
                        }
                        
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        Column {
                            Text(
                                text = result.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = result.subtitle,
                                color = MapSecondaryTextColor,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilterChips(
    modifier: Modifier = Modifier,
    families: List<FamilyDetail>,
    selectedFamilyId: Int?,
    onFamilySelected: (Int?) -> Unit
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            val isSelected = selectedFamilyId == null
            FilterChipItem(
                text = "All Families",
                isSelected = isSelected,
                onClick = { onFamilySelected(null) }
            )
        }
        items(families) { family ->
            val isSelected = selectedFamilyId == family.id
            FilterChipItem(
                text = family.name,
                isSelected = isSelected,
                onClick = { onFamilySelected(family.id) }
            )
        }
    }
}

@Composable
fun FilterChipItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) Color(0xFF1976D2) else Color.White,
        tonalElevation = 2.dp,
        modifier = Modifier.height(36.dp),
        onClick = onClick
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = text,
                color = if (isSelected) Color.White else Color.Black,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun FavoriteLocationDetailContent(
    favorite: FavoriteLocationEntity,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            color = Color(0xFFFFC107) // Yellow for Favorite
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = favorite.label,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )
        Text(
            text = "Favorite Location",
            color = MapSecondaryTextColor,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        DetailInfoItem(
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Default.LocationOn,
            iconColor = Color(0xFFD32F2F),
            value = String.format("%.5f, %.5f", favorite.latitude, favorite.longitude),
            label = "Coordinates"
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White)
        ) {
            Icon(Icons.Default.Delete, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Delete Favorite")
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Close", color = MapSecondaryTextColor)
        }
    }
}

@Composable
fun MemberPresenceDetailContent(
    presence: MemberPresence,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            color = Color(0xFFD32F2F) // Red for others
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = presence.fullName.firstOrNull()?.toString() ?: "?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = presence.fullName,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )
        Text(
            text = presence.email,
            color = MapSecondaryTextColor,
            fontSize = 14.sp
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailInfoItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.BatteryFull,
                iconColor = Color(0xFF4CAF50),
                value = "${presence.batteryLevel}%",
                label = if (presence.isCharging) "Charging" else "Battery"
            )
            DetailInfoItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.LocationOn,
                iconColor = Color(0xFFD32F2F),
                value = String.format("%.3f, %.3f", presence.latitude, presence.longitude),
                label = "Location"
            )
            val networkLabel = presence.internetStatus.replaceFirstChar { it.uppercase() }
            DetailInfoItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Language,
                iconColor = Color(0xFF2196F3),
                value = networkLabel,
                label = "Network"
            )
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            border = BorderStroke(1.dp, Color.LightGray)
        ) {
            Text("Close")
        }
    }
}

@Composable
fun MemberDetailCard(
    modifier: Modifier = Modifier,
    userInfo: UserInfo?,
    location: GeoPoint?,
    batteryInfo: BatteryInfo?,
    networkStatus: NetworkStatus
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = Color(0xFF1976D2)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = userInfo?.fullName?.firstOrNull()?.toString() ?: "?",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = userInfo?.fullName ?: "Loading...",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = userInfo?.email ?: "...",
                        color = MapSecondaryTextColor,
                        fontSize = 14.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailInfoItem(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.BatteryFull,
                    iconColor = Color(0xFF4CAF50),
                    value = if (batteryInfo != null) "${batteryInfo.level}%" else "...",
                    label = if (batteryInfo?.isCharging == true) "Charging" else "Battery"
                )
                DetailInfoItem(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.LocationOn,
                    iconColor = Color(0xFFD32F2F),
                    value = if (location != null) String.format("%.3f, %.3f", location.latitude, location.longitude) else "Searching...",
                    label = "Location"
                )
                val networkLabel = when (networkStatus) {
                    is NetworkStatus.Connected -> networkStatus.type.apiValue.replaceFirstChar { it.uppercase() }
                    else -> "Offline"
                }
                DetailInfoItem(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Language,
                    iconColor = Color(0xFF2196F3),
                    value = networkLabel,
                    label = "Network"
                )
            }
        }
    }
}

@Composable
fun DetailInfoItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconColor: Color,
    value: String,
    label: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF5F5F5)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 2,
                lineHeight = 14.sp
            )
            Text(
                text = label,
                color = MapSecondaryTextColor,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}
