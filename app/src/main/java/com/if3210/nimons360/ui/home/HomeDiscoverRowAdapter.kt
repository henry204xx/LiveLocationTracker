package com.if3210.nimons360.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.if3210.nimons360.R
import com.if3210.nimons360.databinding.ItemHomeDiscoverRowBinding

internal class HomeDiscoverRowAdapter(
    private val onRowClick: (Int) -> Unit,
    private val onJoinClick: (Int) -> Unit,
) : ListAdapter<HomeDiscoverRowUiModel, HomeDiscoverRowAdapter.HomeDiscoverRowViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HomeDiscoverRowViewHolder {
        val binding = ItemHomeDiscoverRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HomeDiscoverRowViewHolder(binding, onRowClick, onJoinClick)
    }

    override fun onBindViewHolder(holder: HomeDiscoverRowViewHolder, position: Int) {
        holder.bind(getItem(position), isLastItem = position == currentList.lastIndex)
    }

    internal class HomeDiscoverRowViewHolder(
        private val binding: ItemHomeDiscoverRowBinding,
        private val onRowClick: (Int) -> Unit,
        private val onJoinClick: (Int) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(
            item: HomeDiscoverRowUiModel,
            isLastItem: Boolean,
        ) {
            binding.homeDiscoverChipView.setBackgroundResource(item.chipStyle.backgroundRes)
            binding.homeDiscoverTitleTextView.text = item.name
            binding.homeJoinTextView.isEnabled = true
            binding.homeJoinTextView.isClickable = item.isJoinEnabled
            binding.homeJoinTextView.isFocusable = item.isJoinEnabled
            binding.homeJoinTextView.alpha = 1f
            binding.homeJoinTextView.contentDescription = binding.root.context.getString(
                R.string.home_join_family_content_description,
                item.name,
            )
            HomeAvatarRenderer.render(
                container = binding.homeDiscoverAvatarContainer,
                avatars = item.visibleMembers,
                overflowCount = item.overflowCount,
            )
            bindChipIcon(
                imageView = binding.homeDiscoverIconImageView,
                emojiTextView = binding.homeDiscoverEmojiTextView,
                iconUrl = item.iconUrl,
                fallbackEmoji = item.chipStyle.fallbackEmoji,
            )

            binding.homeDiscoverDividerView.visibility = if (isLastItem) {
                android.view.View.GONE
            } else {
                android.view.View.VISIBLE
            }

            binding.homeDiscoverRowClickableArea.setOnClickListener { onRowClick(item.id) }
            if (item.isJoinEnabled) {
                binding.homeJoinTextView.setOnClickListener { onJoinClick(item.id) }
            } else {
                binding.homeJoinTextView.setOnClickListener(null)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<HomeDiscoverRowUiModel>() {
        override fun areItemsTheSame(oldItem: HomeDiscoverRowUiModel, newItem: HomeDiscoverRowUiModel): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HomeDiscoverRowUiModel, newItem: HomeDiscoverRowUiModel): Boolean {
            return oldItem == newItem
        }
    }
}
