package com.if3210.nimons360.util

import android.view.MotionEvent
import android.view.View
import java.util.Locale

fun View.visible() {
    visibility = View.VISIBLE
}

fun View.invisible() {
    visibility = View.INVISIBLE
}

fun View.gone() {
    visibility = View.GONE
}

fun String.toInitials(maxChars: Int = 2): String {
    val safeMaxChars = maxChars.coerceAtLeast(1)
    val words = trim().split(Regex("\\s+")).filter { it.isNotBlank() }

    if (words.isEmpty()) {
        return ""
    }

    val initials = if (words.size == 1) {
        words.first().take(safeMaxChars)
    } else {
        "${words.first().first()}${words.last().first()}"
    }

    return initials.uppercase(Locale.getDefault()).take(safeMaxChars)
}

fun String.toAvatarInitial(fallback: String = "-"): String {
    return trim()
        .firstOrNull()
        ?.uppercase()
        ?: fallback
}

fun View.enablePressFeedback(
    pressedScale: Float = 0.96f,
    pressedAlpha: Float = 0.9f,
    pressedDurationMillis: Long = 90L,
    releasedDurationMillis: Long = 140L,
) {
    setOnTouchListener { view, motionEvent ->
        when (motionEvent.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                view.animate()
                    .scaleX(pressedScale)
                    .scaleY(pressedScale)
                    .alpha(pressedAlpha)
                    .setDuration(pressedDurationMillis)
                    .start()
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(releasedDurationMillis)
                    .start()
            }
        }
        false
    }
}

