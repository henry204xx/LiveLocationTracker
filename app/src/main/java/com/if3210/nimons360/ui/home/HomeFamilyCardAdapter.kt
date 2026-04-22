package com.if3210.nimons360.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil3.load
import com.if3210.nimons360.databinding.ItemHomeFamilyCardBinding
import com.if3210.nimons360.util.gone
import com.if3210.nimons360.util.visible

internal class HomeFamilyCardAdapter(
    private val onFamilyClick: (Int) -> Unit,
) : ListAdapter<HomeFamilyCardUiModel, HomeFamilyCardAdapter.HomeFamilyCardViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HomeFamilyCardViewHolder {
        val binding = ItemHomeFamilyCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HomeFamilyCardViewHolder(binding, onFamilyClick)
    }

    override fun onBindViewHolder(holder: HomeFamilyCardViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    internal class HomeFamilyCardViewHolder(
        private val binding: ItemHomeFamilyCardBinding,
        private val onFamilyClick: (Int) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: HomeFamilyCardUiModel) {
            binding.homeFamilyChipView.setBackgroundResource(item.chipStyle.backgroundRes)
            binding.homeFamilyTitleTextView.text = item.name
            binding.homeFamilySubtitleTextView.text = item.subtitle
            HomeAvatarRenderer.render(
                container = binding.homeFamilyAvatarContainer,
                avatars = item.visibleMembers,
                overflowCount = item.overflowCount,
            )
            bindChipIcon(
                imageView = binding.homeFamilyIconImageView,
                emojiTextView = binding.homeFamilyEmojiTextView,
                iconUrl = item.iconUrl,
                fallbackEmoji = item.chipStyle.fallbackEmoji,
            )
            binding.root.setOnClickListener { onFamilyClick(item.id) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<HomeFamilyCardUiModel>() {
        override fun areItemsTheSame(oldItem: HomeFamilyCardUiModel, newItem: HomeFamilyCardUiModel): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HomeFamilyCardUiModel, newItem: HomeFamilyCardUiModel): Boolean {
            return oldItem == newItem
        }
    }
}

internal fun bindChipIcon(
    imageView: ImageView,
    emojiTextView: TextView,
    iconUrl: String,
    fallbackEmoji: String,
) {
    emojiTextView.text = fallbackEmoji
    if (iconUrl.isBlank()) {
        imageView.setImageDrawable(null)
        imageView.gone()
        emojiTextView.visible()
        return
    }

    imageView.visible()
    emojiTextView.gone()
    imageView.load(iconUrl) {
        listener(
            onError = { _, _ ->
                imageView.setImageDrawable(null)
                imageView.visibility = View.GONE
                emojiTextView.visibility = View.VISIBLE
            },
            onSuccess = { _, _ ->
                imageView.visibility = View.VISIBLE
                emojiTextView.visibility = View.GONE
            },
        )
    }
}
