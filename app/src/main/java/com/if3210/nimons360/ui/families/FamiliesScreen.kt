package com.if3210.nimons360.ui.families

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.core.tween
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.rememberAsyncImagePainter
import com.if3210.nimons360.R

@Composable
fun FamiliesRoute(
    viewModel: FamiliesViewModel,
    onFamilyClick: (Int) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FamiliesScreen(
        uiState = uiState,
        onQueryChange = viewModel::onSearchQueryChange,
        onTabSelected = viewModel::onTabSelected,
        onRetry = viewModel::refresh,
        onPinClick = viewModel::onPinClicked,
        onFamilyClick = onFamilyClick,
    )
}

@Composable
fun FamiliesScreen(
    uiState: FamiliesUiState,
    onQueryChange: (String) -> Unit,
    onTabSelected: (FamiliesTab) -> Unit,
    onRetry: () -> Unit,
    onPinClick: (Int) -> Unit,
    onFamilyClick: (Int) -> Unit,
) {
    val backgroundColor = colorResource(R.color.home_bg)
    val reducedMotion = rememberFamiliesReducedMotion()
    val pinnedSectionTitle = stringResource(R.string.families_section_pinned)
    val pinnedEmptyText = stringResource(R.string.families_empty_pinned)
    val allSectionTitle = stringResource(R.string.families_section_all)
    val allEmptyText = stringResource(R.string.families_empty_all)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
    ) {
        if (uiState.isInitialLoading && !uiState.hasLoadedContent) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = colorResource(R.color.color_21_101_192),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 132.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "controls") {
                Column {
                    FamiliesSearchField(
                        query = uiState.searchQuery,
                        onQueryChange = onQueryChange,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FamiliesTabRow(
                        selectedTab = uiState.selectedTab,
                        onTabSelected = onTabSelected,
                    )
                }
            }

            if (!uiState.fatalErrorMessage.isNullOrBlank()) {
                item(key = "fatal_error") {
                    Spacer(modifier = Modifier.height(16.dp))
                    FamiliesMessageCard(
                        message = uiState.fatalErrorMessage,
                        actionLabel = stringResource(R.string.families_retry),
                        onActionClick = onRetry,
                        accentColor = colorResource(R.color.color_179_38_30),
                    )
                }
            } else {
                if (!uiState.softMessage.isNullOrBlank()) {
                    item(key = "soft_message") {
                        Spacer(modifier = Modifier.height(16.dp))
                        FamiliesMessageCard(
                            message = uiState.softMessage,
                            actionLabel = stringResource(R.string.families_retry),
                            onActionClick = onRetry,
                            accentColor = colorResource(R.color.color_21_101_192),
                        )
                    }
                }

                familiesSection(
                    sectionKey = FamiliesSectionKey.PINNED,
                    title = pinnedSectionTitle,
                    emptyText = pinnedEmptyText,
                    items = uiState.pinnedFamilies,
                    reducedMotion = reducedMotion,
                    onPinClick = onPinClick,
                    onFamilyClick = onFamilyClick,
                )

                familiesSection(
                    sectionKey = FamiliesSectionKey.ALL,
                    title = allSectionTitle,
                    emptyText = allEmptyText,
                    items = uiState.otherFamilies,
                    reducedMotion = reducedMotion,
                    onPinClick = onPinClick,
                    onFamilyClick = onFamilyClick,
                )

                if (uiState.isRefreshing) {
                    item(key = "refreshing_indicator") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colorResource(R.color.color_21_101_192),
                            )
                            Spacer(modifier = Modifier.size(12.dp))
                            Text(
                                text = stringResource(R.string.families_refreshing),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorResource(R.color.home_muted),
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class FamiliesSectionKey(val value: String) {
    PINNED("pinned"),
    ALL("all"),
}

@Composable
private fun FamiliesSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val placeholderColor = colorResource(R.color.home_muted)
    val textColor = colorResource(R.color.color_28_27_31)

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .testTag("families_search_field"),
        singleLine = true,
        textStyle = TextStyle(
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Normal,
            color = textColor,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(28.dp))
                    .background(colorResource(R.color.color_240_236_244))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = placeholderColor,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (query.isBlank()) {
                        Text(
                            text = stringResource(R.string.families_search_placeholder),
                            style = TextStyle(
                                fontSize = 16.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Normal,
                                color = placeholderColor,
                            ),
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

@Composable
private fun FamiliesTabRow(
    selectedTab: FamiliesTab,
    onTabSelected: (FamiliesTab) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FamiliesTabButton(
            modifier = Modifier,
            text = stringResource(R.string.families_tab_all),
            testTag = "families_tab_all",
            isSelected = selectedTab == FamiliesTab.ALL,
            onClick = { onTabSelected(FamiliesTab.ALL) },
        )
        FamiliesTabButton(
            modifier = Modifier,
            text = stringResource(R.string.families_tab_mine),
            testTag = "families_tab_mine",
            isSelected = selectedTab == FamiliesTab.MINE,
            onClick = { onTabSelected(FamiliesTab.MINE) },
        )
    }
}

@Composable
private fun FamiliesTabButton(
    modifier: Modifier = Modifier,
    text: String,
    testTag: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val background = if (isSelected) {
        colorResource(R.color.color_21_101_192)
    } else {
        colorResource(R.color.home_surface)
    }
    val textColor = if (isSelected) {
        colorResource(R.color.white)
    } else {
        colorResource(R.color.color_28_27_31)
    }

    Box(
        modifier = modifier
            .testTag(testTag)
            .border(
                width = 1.dp,
                color = if (isSelected) colorResource(R.color.color_21_101_192) else colorResource(R.color.color_202_196_208),
                shape = RoundedCornerShape(8.dp),
            )
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = if (isSelected) 16.dp else 17.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
        )
    }
}

private fun LazyListScope.familiesSection(
    sectionKey: FamiliesSectionKey,
    title: String,
    emptyText: String,
    items: List<FamilyListItemUiModel>,
    reducedMotion: Boolean,
    onPinClick: (Int) -> Unit,
    onFamilyClick: (Int) -> Unit,
) {
    item(key = "${sectionKey.value}_header") {
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp)
                .testTag("section_${sectionKey.value}"),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colorResource(R.color.home_muted),
            letterSpacing = 0.5.sp,
        )
    }

    if (items.isEmpty()) {
        item(key = "${sectionKey.value}_empty") {
            FamiliesSectionEmptyCard(
                text = emptyText,
            )
        }
    } else {
        itemsIndexed(
            items = items,
            key = { _, item -> item.id },
        ) { index, item ->
            // Stable item keys let LazyColumn animate cross-section moves like a lightweight FLIP.
            FamiliesSectionRow(
                item = item,
                isFirst = index == 0,
                isLast = index == items.lastIndex,
                reducedMotion = reducedMotion,
                onPinClick = { onPinClick(item.id) },
                onRowClick = { onFamilyClick(item.id) },
            )
        }
    }
}

@Composable
private fun LazyItemScope.FamiliesSectionRow(
    item: FamilyListItemUiModel,
    isFirst: Boolean,
    isLast: Boolean,
    reducedMotion: Boolean,
    onPinClick: () -> Unit,
    onRowClick: () -> Unit,
) {
    val surfaceColor = colorResource(R.color.home_surface)
    val shape = when {
        isFirst && isLast -> RoundedCornerShape(12.dp)
        isFirst -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        else -> RoundedCornerShape(0.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .run {
                if (reducedMotion) {
                    this
                } else {
                    animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = tween(
                            durationMillis = 400,
                            easing = FamiliesTransferEasing,
                        ),
                    )
                }
            }
            .clip(shape)
            .background(surfaceColor)
            .clickable(role = Role.Button, onClick = onRowClick)
            .testTag("family_row_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FamiliesIconChip(item = item)
            Text(
                text = item.name,
                modifier = Modifier.weight(1f),
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colorResource(R.color.color_28_27_31),
            )
            FamiliesPinButton(
                item = item,
                reducedMotion = reducedMotion,
                onClick = onPinClick,
                modifier = Modifier.testTag("family_pin_button_${item.id}"),
            )
        }

        if (!isLast) {
            HorizontalDivider(
                color = colorResource(R.color.home_divider),
            )
        }
    }
}

@Composable
private fun FamiliesIconChip(
    item: FamilyListItemUiModel,
) {
    var isImageLoaded by remember(item.iconUrl) { mutableStateOf(false) }
    val painter = rememberAsyncImagePainter(
        model = item.iconUrl,
        onSuccess = { isImageLoaded = true },
        onError = { isImageLoaded = false },
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colorResource(id = resolveChipColor(item.chipStyle))),
        contentAlignment = Alignment.Center,
    ) {
        if (item.iconUrl.isNotBlank() && isImageLoaded) {
            androidx.compose.foundation.Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Text(
                text = item.chipStyle.fallbackEmoji,
                fontSize = 20.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun FamiliesSectionEmptyCard(
    text: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.home_surface)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = colorResource(R.color.color_121_116_126),
        )
    }
}

@Composable
private fun FamiliesMessageCard(
    message: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    accentColor: Color,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.home_surface)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colorResource(R.color.color_28_27_31),
            )
            Text(
                text = actionLabel,
                modifier = Modifier.clickable(onClick = onActionClick),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = accentColor,
            )
        }
    }
}

private fun resolveChipColor(style: FamiliesIconChipStyle): Int {
    return when (style) {
        FamiliesIconChipStyle.PEACH -> R.color.home_chip_peach
        FamiliesIconChipStyle.SKY -> R.color.home_chip_sky
        FamiliesIconChipStyle.MINT -> R.color.home_chip_mint
        FamiliesIconChipStyle.CREAM -> R.color.home_chip_cream
        FamiliesIconChipStyle.LAVENDER -> R.color.home_chip_lavender
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF6F5F8)
@Composable
private fun FamiliesScreenPreview() {
    FamiliesScreen(
        uiState = FamiliesUiState(
            pinnedFamilies = listOf(
                FamilyListItemUiModel(
                    id = 1,
                    name = "Maulana Family",
                    iconUrl = "",
                    chipStyle = FamiliesIconChipStyle.PEACH,
                    isPinned = true,
                    isPinActionInProgress = false,
                ),
                FamilyListItemUiModel(
                    id = 2,
                    name = "Study Group",
                    iconUrl = "",
                    chipStyle = FamiliesIconChipStyle.SKY,
                    isPinned = true,
                    isPinActionInProgress = false,
                ),
            ),
            otherFamilies = listOf(
                FamilyListItemUiModel(
                    id = 3,
                    name = "Camping Trip",
                    iconUrl = "",
                    chipStyle = FamiliesIconChipStyle.MINT,
                    isPinned = false,
                    isPinActionInProgress = false,
                ),
                FamilyListItemUiModel(
                    id = 4,
                    name = "Neighborhood Watch",
                    iconUrl = "",
                    chipStyle = FamiliesIconChipStyle.CREAM,
                    isPinned = false,
                    isPinActionInProgress = false,
                ),
            ),
            hasLoadedContent = true,
        ),
        onQueryChange = {},
        onTabSelected = {},
        onRetry = {},
        onPinClick = {},
        onFamilyClick = {},
    )
}
