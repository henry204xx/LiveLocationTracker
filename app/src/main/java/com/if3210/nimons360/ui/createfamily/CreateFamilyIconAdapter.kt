package com.if3210.nimons360.ui.createfamily

import android.widget.RadioButton
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil3.load
import com.if3210.nimons360.R
import com.if3210.nimons360.databinding.ItemCreateFamilyIconBinding
import com.if3210.nimons360.util.enablePressFeedback

internal class CreateFamilyIconAdapter(
    private val onIconSelected: (String) -> Unit,
) : ListAdapter<CreateFamilyIconOption, CreateFamilyIconAdapter.CreateFamilyIconViewHolder>(DiffCallback) {

    private var isInteractionEnabled: Boolean = true

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): CreateFamilyIconViewHolder {
        val inflater = android.view.LayoutInflater.from(parent.context)
        val binding = ItemCreateFamilyIconBinding.inflate(inflater, parent, false)
        return CreateFamilyIconViewHolder(binding, ::handleIconSelection)
    }

    override fun onBindViewHolder(holder: CreateFamilyIconViewHolder, position: Int) {
        holder.bind(getItem(position), isInteractionEnabled)
    }

    fun setInteractionEnabled(enabled: Boolean) {
        if (isInteractionEnabled == enabled) {
            return
        }
        isInteractionEnabled = enabled
        notifyItemRangeChanged(0, itemCount)
    }

    private fun handleIconSelection(position: Int) {
        if (!isInteractionEnabled || position == RecyclerView.NO_POSITION) {
            return
        }
        onIconSelected(getItem(position).iconUrl)
    }

    internal class CreateFamilyIconViewHolder(
        private val binding: ItemCreateFamilyIconBinding,
        private val onIconSelected: (Int) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentOption: CreateFamilyIconOption? = null

        init {
            binding.root.enablePressFeedback(pressedScale = 0.94f, pressedAlpha = 1f)
            binding.root.setOnClickListener {
                onIconSelected(bindingAdapterPosition)
            }
            ViewCompat.setAccessibilityDelegate(
                binding.root,
                object : androidx.core.view.AccessibilityDelegateCompat() {
                    override fun onInitializeAccessibilityNodeInfo(
                        host: android.view.View,
                        info: AccessibilityNodeInfoCompat,
                    ) {
                        super.onInitializeAccessibilityNodeInfo(host, info)
                        val option = currentOption ?: return
                        info.className = RadioButton::class.java.name
                        info.isCheckable = true
                        info.isChecked = option.isSelected
                        info.contentDescription = option.contentDescription
                    }
                },
            )
        }

        fun bind(
            option: CreateFamilyIconOption,
            isInteractionEnabled: Boolean,
        ) {
            currentOption = option
            binding.createFamilyIconEmojiTextView.text = option.fallbackEmoji
            binding.createFamilyIconImageView.visibility = android.view.View.GONE
            binding.createFamilyIconEmojiTextView.visibility = android.view.View.VISIBLE
            binding.createFamilyIconImageView.load(option.iconUrl) {
                listener(
                    onSuccess = { _, _ ->
                        binding.createFamilyIconImageView.visibility = android.view.View.VISIBLE
                        binding.createFamilyIconEmojiTextView.visibility = android.view.View.GONE
                    },
                    onError = { _, _ ->
                        binding.createFamilyIconImageView.visibility = android.view.View.GONE
                        binding.createFamilyIconEmojiTextView.visibility = android.view.View.VISIBLE
                    },
                )
            }
            binding.root.contentDescription = option.contentDescription
            binding.root.isEnabled = isInteractionEnabled
            binding.root.alpha = 1f

            val context = binding.root.context
            binding.createFamilyIconCard.strokeColor = ContextCompat.getColor(
                context,
                if (option.isSelected) {
                    R.color.color_21_101_192
                } else {
                    android.R.color.transparent
                },
            )
            binding.createFamilyIconCard.setCardBackgroundColor(
                ContextCompat.getColor(
                    context,
                    if (option.isSelected) {
                        R.color.create_family_selected_container
                    } else {
                        R.color.create_family_surface_container
                    },
                ),
            )
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CreateFamilyIconOption>() {
        override fun areItemsTheSame(oldItem: CreateFamilyIconOption, newItem: CreateFamilyIconOption): Boolean {
            return oldItem.index == newItem.index
        }

        override fun areContentsTheSame(oldItem: CreateFamilyIconOption, newItem: CreateFamilyIconOption): Boolean {
            return oldItem == newItem
        }
    }
}
