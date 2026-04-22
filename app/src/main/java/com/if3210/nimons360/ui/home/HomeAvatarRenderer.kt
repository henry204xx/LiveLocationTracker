package com.if3210.nimons360.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import com.if3210.nimons360.R

internal object HomeAvatarRenderer {

    fun render(
        container: LinearLayout,
        avatars: List<HomeAvatarUiModel>,
        overflowCount: Int,
    ) {
        container.removeAllViews()
        val overlap = container.resources.getDimensionPixelSize(R.dimen.home_avatar_overlap)
        avatars.forEachIndexed { index, avatar ->
            container.addView(
                container.inflateAvatarTextView(
                    avatar = avatar,
                    overlap = overlap,
                    isStacked = index > 0,
                ),
            )
        }

        if (overflowCount > 0) {
            container.addView(
                container.inflateAvatarTextView(
                    avatar = HomeAvatarUiModel(
                        label = "+$overflowCount",
                        style = HomeAvatarStyle.OVERFLOW,
                        isOverflow = true,
                    ),
                    overlap = overlap,
                    isStacked = avatars.isNotEmpty(),
                ),
            )
        }
    }

    private fun LinearLayout.inflateAvatarTextView(
        avatar: HomeAvatarUiModel,
        overlap: Int,
        isStacked: Boolean,
    ): TextView {
        val avatarView = LayoutInflater.from(context)
            .inflate(R.layout.item_member_avatar, this, false) as TextView

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            if (isStacked) {
                marginStart = -overlap
            }
        }

        avatarView.layoutParams = params
        val minAvatarSize = resources.getDimensionPixelSize(R.dimen.home_avatar_size)
        avatarView.minWidth = minAvatarSize
        avatarView.minHeight = minAvatarSize
        avatarView.text = avatar.label
        avatarView.background = AppCompatResources.getDrawable(context, avatar.style.backgroundRes)
        avatarView.setTextColor(ContextCompat.getColor(context, avatar.style.textColorRes))
        avatarView.textSize = 11f
        avatarView.contentDescription = avatar.label
        return avatarView
    }
}
