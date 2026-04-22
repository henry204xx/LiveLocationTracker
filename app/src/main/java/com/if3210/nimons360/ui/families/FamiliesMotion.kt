package com.if3210.nimons360.ui.families

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.if3210.nimons360.R
import kotlinx.coroutines.launch

internal val FamiliesTransferEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val FamiliesPinPopEasing = CubicBezierEasing(0.24f, 0.84f, 0.24f, 1f)
private val FamiliesPinIconEasing = CubicBezierEasing(0.2f, 0.85f, 0.25f, 1f)

private const val PinPopStartScale = 0.82f
private const val PinPopOvershootScale = 1.14f
private const val PinIconCollapsedScale = 0.84f
private const val PinIconDurationMillis = 200
private const val PinPopExpandDurationMillis = 165
private const val PinPopSettleDurationMillis = 135

@Composable
internal fun FamiliesPinButton(
    item: FamilyListItemUiModel,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val popScale = remember { Animatable(1f) }
    val transition = updateTransition(targetState = item.isPinned, label = "familyPinState")
    val iconDurationMillis = if (reducedMotion) 0 else PinIconDurationMillis

    val activeAlpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = iconDurationMillis) },
        label = "activeAlpha",
    ) { isPinned ->
        if (isPinned) 1f else 0f
    }
    val activeScale by transition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = iconDurationMillis,
                easing = FamiliesPinIconEasing,
            )
        },
        label = "activeScale",
    ) { isPinned ->
        if (isPinned) 1f else PinIconCollapsedScale
    }
    val activeRotation by transition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = iconDurationMillis,
                easing = FamiliesPinIconEasing,
            )
        },
        label = "activeRotation",
    ) { isPinned ->
        if (isPinned) 0f else -8f
    }

    val inactiveAlpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = iconDurationMillis) },
        label = "inactiveAlpha",
    ) { isPinned ->
        if (isPinned) 0f else 1f
    }
    val inactiveScale by transition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = iconDurationMillis,
                easing = FamiliesPinIconEasing,
            )
        },
        label = "inactiveScale",
    ) { isPinned ->
        if (isPinned) PinIconCollapsedScale else 1f
    }
    val inactiveRotation by transition.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = iconDurationMillis,
                easing = FamiliesPinIconEasing,
            )
        },
        label = "inactiveRotation",
    ) { isPinned ->
        if (isPinned) 8f else 0f
    }

    val contentDescription = if (item.isPinned) {
        stringResource(R.string.families_unpin_content_description, item.name)
    } else {
        stringResource(R.string.families_pin_content_description, item.name)
    }

    IconButton(
        onClick = {
            if (!reducedMotion) {
                coroutineScope.launch {
                    popScale.stop()
                    popScale.snapTo(PinPopStartScale)
                    popScale.animateTo(
                        targetValue = PinPopOvershootScale,
                        animationSpec = tween(
                            durationMillis = PinPopExpandDurationMillis,
                            easing = FamiliesPinPopEasing,
                        ),
                    )
                    popScale.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = PinPopSettleDurationMillis,
                            easing = FamiliesPinPopEasing,
                        ),
                    )
                }
            }
            onClick()
        },
        enabled = !item.isPinActionInProgress,
        modifier = modifier
            .size(36.dp)
            .semantics {
                this.contentDescription = contentDescription
            },
    ) {
        Box(
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_pin_inactive),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.graphicsLayer {
                        alpha = inactiveAlpha
                        scaleX = inactiveScale
                        scaleY = inactiveScale
                        rotationZ = inactiveRotation
                    },
            )
            Icon(
                painter = painterResource(R.drawable.ic_pin_active),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.graphicsLayer {
                        alpha = activeAlpha
                        scaleX = activeScale
                        scaleY = activeScale
                        rotationZ = activeRotation
                    },
            )
        }
    }
}

@Composable
internal fun rememberFamiliesReducedMotion(): Boolean {
    val context = LocalContext.current.applicationContext
    val inspectionMode = LocalInspectionMode.current

    return remember(context, inspectionMode) {
        if (inspectionMode) {
            false
        } else {
            context.isReducedMotionEnabledForFamilies()
        }
    }
}

private fun Context.isReducedMotionEnabledForFamilies(): Boolean {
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
