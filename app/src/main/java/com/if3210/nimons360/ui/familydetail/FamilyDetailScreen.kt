@file:OptIn(ExperimentalMaterial3Api::class)

package com.if3210.nimons360.ui.familydetail

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.rememberAsyncImagePainter
import com.if3210.nimons360.R
import com.if3210.nimons360.ui.theme.Nimons360Theme

@Composable
fun FamilyDetailRoute(
    viewModel: FamilyDetailViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is FamilyDetailEffect.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(effect.message)
                }

                FamilyDetailEffect.NavigateBack,
                is FamilyDetailEffect.PublishMembershipChanged,
                -> Unit
            }
        }
    }

    LaunchedEffect(uiState.pendingSnackbarMessage) {
        val pendingMessage = uiState.pendingSnackbarMessage
        if (pendingMessage.isNullOrBlank()) {
            return@LaunchedEffect
        }
        snackbarHostState.showSnackbar(pendingMessage)
        viewModel.onPendingSnackbarConsumed()
    }

    FamilyDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBackClick = viewModel::onBackClick,
        onRetry = viewModel::refresh,
        onJoinClick = viewModel::onJoinClick,
        onJoinCodeChange = viewModel::onJoinCodeChanged,
        onJoinSubmit = viewModel::submitJoin,
        onJoinDismiss = viewModel::dismissJoinDialog,
        onLeaveClick = viewModel::onLeaveClick,
        onLeaveConfirm = viewModel::submitLeave,
        onLeaveDismiss = viewModel::dismissLeaveDialog,
        onCopyCodeClick = {
            uiState.familyCode?.let { clipboardManager.setText(AnnotatedString(it)) }
            viewModel.onCopyCodeClick()
        },
    )
}

@Composable
fun FamilyDetailScreen(
    uiState: FamilyDetailUiState,
    snackbarHostState: SnackbarHostState,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    onJoinClick: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinSubmit: () -> Unit,
    onJoinDismiss: () -> Unit,
    onLeaveClick: () -> Unit,
    onLeaveConfirm: () -> Unit,
    onLeaveDismiss: () -> Unit,
    onCopyCodeClick: () -> Unit,
) {
    val backgroundColor = colorResource(R.color.home_bg)
    val reducedMotion = rememberFamilyDetailReducedMotion()
    val topBarTitle = uiState.familyName.ifBlank { "Family" }
    val backContentDescription = stringResource(R.string.back)

    BackHandler(enabled = true) {
        when (uiState.dialogState) {
            is FamilyDetailDialogState.Join -> onJoinDismiss()
            is FamilyDetailDialogState.Leave -> onLeaveDismiss()
            FamilyDetailDialogState.None -> onBackClick()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = topBarTitle,
                        modifier = Modifier.semantics {
                            contentDescription = "Family detail: $topBarTitle"
                        },
                        style = TextStyle(
                            fontSize = 22.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color.White,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.semantics {
                            contentDescription = backContentDescription
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorResource(R.color.color_21_101_192),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
        containerColor = backgroundColor,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(backgroundColor),
        ) {
            when {
                uiState.isLoading && !uiState.hasLoadedContent -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = colorResource(R.color.color_21_101_192),
                    )
                }

                !uiState.fatalErrorMessage.isNullOrBlank() && !uiState.hasLoadedContent -> {
                    ErrorContent(
                        message = uiState.fatalErrorMessage,
                        onRetry = onRetry,
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item(key = "hero") {
                            FamilyHeroSection(uiState = uiState)
                        }

                        if (uiState.isMember && !uiState.familyCode.isNullOrBlank()) {
                            item(key = "code_card") {
                                FamilyCodeCard(
                                    familyCode = uiState.familyCode.orEmpty(),
                                    onCopyClick = onCopyCodeClick,
                                )
                            }
                        }

                        item(key = "members_header") {
                            Text(
                                text = "MEMBERS",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
                                color = colorResource(R.color.home_muted),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.5.sp,
                            )
                        }

                        item(key = "members_card") {
                            MembersCard(
                                members = uiState.members,
                                isMember = uiState.isMember,
                            )
                        }

                        if (!uiState.inlineMessage.isNullOrBlank()) {
                            item(key = "inline_message") {
                                InlineBannerMessage(message = uiState.inlineMessage)
                            }
                        }

                        if (uiState.isMember) {
                            item(key = "leave_action") {
                                LeaveFamilyAction(onLeaveClick = onLeaveClick)
                            }
                        } else {
                            item(key = "non_member_banner") {
                                NonMemberBanner()
                            }
                            item(key = "join_action") {
                                JoinFamilyAction(onJoinClick = onJoinClick)
                            }
                        }
                    }
                }
            }

            if (uiState.isRefreshing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp)
                        .size(24.dp),
                    strokeWidth = 2.dp,
                    color = colorResource(R.color.color_21_101_192),
                )
            }
        }
    }

    when (val dialogState = uiState.dialogState) {
        is FamilyDetailDialogState.Join -> {
            JoinFamilyDialog(
                dialogState = dialogState,
                reducedMotion = reducedMotion,
                onCodeChange = onJoinCodeChange,
                onDismiss = onJoinDismiss,
                onConfirm = onJoinSubmit,
            )
        }

        is FamilyDetailDialogState.Leave -> {
            LeaveFamilyDialog(
                familyName = uiState.familyName,
                dialogState = dialogState,
                reducedMotion = reducedMotion,
                onDismiss = onLeaveDismiss,
                onConfirm = onLeaveConfirm,
            )
        }

        FamilyDetailDialogState.None -> Unit
    }
}

@Composable
private fun FamilyHeroSection(
    uiState: FamilyDetailUiState,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        colorResource(R.color.color_21_101_192),
                        colorResource(R.color.family_detail_gradient_end),
                    ),
                ),
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FamilyIconTile(
                iconUrl = uiState.familyIconUrl,
                fallbackEmoji = uiState.familyIconEmoji,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = uiState.familyName,
                    color = Color.White,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = buildString {
                            append(uiState.memberCountText)
                            if (uiState.createdLabel.isNotBlank()) {
                                append(" · ")
                                append(uiState.createdLabel)
                            }
                        },
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (!uiState.isMember) {
                    StatusChip()
                }
            }
        }
    }
}

@Composable
private fun FamilyIconTile(
    iconUrl: String,
    fallbackEmoji: String,
) {
    val painter = rememberAsyncImagePainter(model = iconUrl)
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        if (iconUrl.isNotBlank()) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
        } else {
            Text(
                text = fallbackEmoji,
                fontSize = 28.sp,
                lineHeight = 28.sp,
            )
        }
    }
}

@Composable
private fun StatusChip() {
    val chipTextColor = colorResource(R.color.color_21_101_192)
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_hint),
            contentDescription = null,
            tint = chipTextColor,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = "Not a member",
            color = chipTextColor,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun FamilyCodeCard(
    familyCode: String,
    onCopyClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.home_primary_soft)),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, colorResource(R.color.family_detail_code_card_border)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "FAMILY CODE",
                color = colorResource(R.color.color_21_101_192),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = familyCode,
                    modifier = Modifier.weight(1f),
                    color = colorResource(R.color.color_21_101_192),
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                    fontFamily = FontFamily.Monospace,
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colorResource(R.color.color_21_101_192))
                        .clickable(
                            role = Role.Button,
                            onClick = onCopyClick,
                        )
                        .testTag("family_detail_copy_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = "Copy family code",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "Share this code so others can join your family",
                color = colorResource(R.color.home_muted),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun MembersCard(
    members: List<FamilyMemberUiModel>,
    isMember: Boolean,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.home_surface)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column {
            members.forEachIndexed { index, member ->
                MemberRow(
                    member = member,
                    isMember = isMember,
                )
                if (index != members.lastIndex) {
                    HorizontalDivider(color = colorResource(R.color.home_divider))
                }
            }
        }
    }
}

@Composable
private fun MemberRow(
    member: FamilyMemberUiModel,
    isMember: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(67.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colorResource(member.avatarTone.colorRes))
                .then(if (isMember) Modifier else Modifier.blur(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = member.avatarLabel,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = if (isMember) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics { }
                },
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (isMember) {
                Text(
                    text = member.name,
                    color = colorResource(R.color.color_28_27_31),
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = member.email,
                    color = colorResource(R.color.home_muted),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Normal,
                )
            } else {
                PlaceholderLine(width = 140.dp, height = 14.dp)
                PlaceholderLine(width = 90.dp, height = 10.dp)
            }
        }
        if (isMember && member.isYou) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(colorResource(R.color.family_detail_you_chip_bg))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "You",
                    color = colorResource(R.color.family_detail_you_chip_text),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PlaceholderLine(
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(colorResource(R.color.color_202_196_208)),
    )
}

@Composable
private fun InlineBannerMessage(message: String?) {
    if (message.isNullOrBlank()) {
        return
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.home_surface)),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, colorResource(R.color.color_202_196_208)),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            color = colorResource(R.color.home_muted),
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun NonMemberBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colorResource(R.color.family_detail_banner_bg))
            .border(1.dp, colorResource(R.color.family_detail_banner_border), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_hint),
            contentDescription = null,
            tint = colorResource(R.color.color_179_38_30),
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "Join this family to see member details and interact with them on the map.",
            color = colorResource(R.color.home_muted),
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun JoinFamilyAction(
    onJoinClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrimaryActionButton(
            text = "Join Family",
            onClick = onJoinClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("family_detail_join_button"),
        )
        Text(
            text = "You'll need the family code to join",
            modifier = Modifier.padding(top = 10.dp),
            color = colorResource(R.color.home_muted),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LeaveFamilyAction(
    onLeaveClick: () -> Unit,
) {
    TextButton(
        onClick = onLeaveClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("family_detail_leave_button"),
        colors = ButtonDefaults.textButtonColors(
            contentColor = colorResource(R.color.color_179_38_30),
        ),
    ) {
        Text(
            text = "Leave Family",
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
        )
    }
}

@Composable
private fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    containerColor: Color = colorResource(R.color.color_21_101_192),
    disabledContainerColor: Color = colorResource(R.color.color_202_196_208),
    contentColor: Color = Color.White,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) containerColor else disabledContainerColor)
            .clickable(
                enabled = enabled && !isLoading,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = contentColor,
            )
        } else {
            Text(
                text = text,
                color = contentColor,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = colorResource(R.color.color_21_101_192),
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(
            contentColor = contentColor,
            disabledContentColor = contentColor.copy(alpha = 0.5f),
        ),
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ErrorContent(
    message: String?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Something went wrong",
            color = colorResource(R.color.color_28_27_31),
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message ?: "Could not load family detail right now.",
            modifier = Modifier.padding(top = 8.dp),
            color = colorResource(R.color.home_muted),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
        PrimaryActionButton(
            text = "Retry",
            onClick = onRetry,
            modifier = Modifier
                .padding(top = 16.dp)
                .width(160.dp),
        )
    }
}

@Composable
private fun JoinFamilyDialog(
    dialogState: FamilyDetailDialogState.Join,
    reducedMotion: Boolean,
    onCodeChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BasicAlertDialog(
        onDismissRequest = { if (!dialogState.isSubmitting) onDismiss() },
    ) {
        DialogSurface(reducedMotion = reducedMotion) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DialogIcon(
                    background = colorResource(R.color.home_primary_soft),
                    iconRes = R.drawable.ic_families_active,
                    tint = colorResource(R.color.color_21_101_192),
                )
                Text(
                    text = "Join Family",
                    color = colorResource(R.color.color_28_27_31),
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Enter the family code shared by a member of the family to join.",
                    color = colorResource(R.color.home_muted),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
                JoinCodeField(
                    dialogState = dialogState,
                    focusRequester = focusRequester,
                    onValueChange = onCodeChange,
                    onConfirm = onConfirm,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SecondaryActionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        enabled = !dialogState.isSubmitting,
                    )
                    PrimaryActionButton(
                        text = "Join",
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        enabled = !dialogState.isSubmitting,
                        isLoading = dialogState.isSubmitting,
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaveFamilyDialog(
    familyName: String,
    dialogState: FamilyDetailDialogState.Leave,
    reducedMotion: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    BasicAlertDialog(
        onDismissRequest = { if (!dialogState.isSubmitting) onDismiss() },
    ) {
        DialogSurface(reducedMotion = reducedMotion) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DialogIcon(
                    background = colorResource(R.color.family_detail_leave_dialog_icon_bg),
                    iconRes = R.drawable.ic_families_leave,
                    tint = colorResource(R.color.color_179_38_30),
                )
                Text(
                    text = "Leave Family",
                    color = colorResource(R.color.color_28_27_31),
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Are you sure you want to leave $familyName?",
                    color = colorResource(R.color.home_muted),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
                AnimatedVisibility(visible = !dialogState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = dialogState.errorMessage.orEmpty(),
                        color = colorResource(R.color.color_179_38_30),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SecondaryActionButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        enabled = !dialogState.isSubmitting,
                        contentColor = colorResource(R.color.color_21_101_192),
                    )
                    PrimaryActionButton(
                        text = "Leave",
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        enabled = !dialogState.isSubmitting,
                        isLoading = dialogState.isSubmitting,
                        containerColor = colorResource(R.color.color_179_38_30),
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogSurface(
    reducedMotion: Boolean,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("family_detail_dialog")
            .then(
                if (reducedMotion) {
                    Modifier
                } else {
                    Modifier.alpha(1f)
                },
            ),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.home_surface)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        content()
    }
}

@Composable
private fun DialogIcon(
    background: Color,
    iconRes: Int,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun JoinCodeField(
    dialogState: FamilyDetailDialogState.Join,
    focusRequester: FocusRequester,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
) {
    val joinErrorColor = colorResource(R.color.color_179_38_30)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        androidx.compose.material3.OutlinedTextField(
            value = dialogState.code,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .testTag("family_detail_join_code_field"),
            label = { Text("Family Code") },
            isError = dialogState.isError,
            singleLine = true,
            enabled = !dialogState.isSubmitting,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedLabelColor = colorResource(R.color.color_28_27_31),
                unfocusedLabelColor = colorResource(R.color.color_28_27_31),
                focusedTextColor = colorResource(R.color.color_28_27_31),
                unfocusedTextColor = colorResource(R.color.color_28_27_31),
                focusedBorderColor = colorResource(R.color.color_28_27_31),
                unfocusedBorderColor = colorResource(R.color.color_28_27_31),
                errorLabelColor = joinErrorColor,
                errorBorderColor = joinErrorColor,
                errorCursorColor = joinErrorColor,
                errorTextColor = joinErrorColor,
                errorPlaceholderColor = joinErrorColor,
            ),
            textStyle = TextStyle(
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                fontFamily = FontFamily.Monospace,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onConfirm() }),
            shape = RoundedCornerShape(16.dp),
        )
        Text(
            text = dialogState.helperText,
            modifier = Modifier.fillMaxWidth(),
            color = if (dialogState.isError) joinErrorColor else colorResource(R.color.home_muted),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (dialogState.isError) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun rememberFamilyDetailReducedMotion(): Boolean {
    val context = LocalContext.current.applicationContext
    val inspectionMode = LocalInspectionMode.current

    return remember(context, inspectionMode) {
        if (inspectionMode) {
            false
        } else {
            context.isReducedMotionEnabledForFamilyDetail()
        }
    }
}

private fun Context.isReducedMotionEnabledForFamilyDetail(): Boolean {
    if (!ValueAnimator.areAnimatorsEnabled()) {
        return true
    }

    val resolver = contentResolver
    val animatorScale = Settings.Global.getFloat(
        resolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    val transitionScale = Settings.Global.getFloat(
        resolver,
        Settings.Global.TRANSITION_ANIMATION_SCALE,
        1f,
    )
    val windowScale = Settings.Global.getFloat(
        resolver,
        Settings.Global.WINDOW_ANIMATION_SCALE,
        1f,
    )

    return animatorScale == 0f || transitionScale == 0f || windowScale == 0f
}

@Preview(showBackground = true, backgroundColor = 0xFFF6F5F8)
@Composable
private fun FamilyDetailMemberPreview() {
    Nimons360Theme(dynamicColor = false) {
        FamilyDetailScreen(
            uiState = FamilyDetailUiState(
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
