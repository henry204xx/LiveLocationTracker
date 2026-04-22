package com.if3210.nimons360.ui.home

import android.animation.ValueAnimator
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.if3210.nimons360.MainActivity
import com.if3210.nimons360.R
import com.if3210.nimons360.databinding.FragmentHomeBinding
import com.if3210.nimons360.ui.familydetail.FAMILY_DETAIL_RESULT_KEY
import com.if3210.nimons360.ui.familydetail.FAMILY_DETAIL_RESULT_MEMBERSHIP_CHANGED
import com.if3210.nimons360.ui.familydetail.FamilyDetailEntrySource
import com.if3210.nimons360.util.gone
import com.if3210.nimons360.util.visible
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private val viewModel: HomeViewModel by viewModels()

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var myFamiliesAdapter: HomeFamilyCardAdapter
    private lateinit var discoverFamiliesAdapter: HomeDiscoverRowAdapter

    private var baseContentBottomPadding = 0
    private var appliedContentBottomPadding = 0
    private var bottomPaddingAnimator: ValueAnimator? = null

    private val bottomPaddingInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
    private val bottomPaddingRequests = MutableSharedFlow<BottomPaddingRequest>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val hostLayoutChangeListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        requestBottomPaddingUpdate(trigger = "layout_change")
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupLayoutMetrics()
        observeBottomPaddingRequests()
        registerBottomPaddingSources()
        registerFamilyDetailResultListener()
        setupRecyclerViews()
        setupInteractions()
        observeUiState()
        requestBottomPaddingUpdate(trigger = "view_created")
    }

    override fun onResume() {
        super.onResume()
        (activity as? MainActivity)?.setTopBarConfig(
            MainActivity.TopBarConfig(
                title = getString(R.string.home),
                isVisible = true,
                showAvatar = true,
                showAddButton = true,
                onAvatarClick = {
                    (activity as? MainActivity)?.navigateToProfileTab()
                },
                onAddClick = {
                    (activity as? MainActivity)?.openCreateFamily()
                },
            ),
        )
        val state = viewModel.uiState.value
        Timber.tag(TAG).i(
            "event=home_screen_entered my_count=%d discover_count=%d is_initial_loading=%s is_refreshing=%s",
            state.myFamilies.size,
            state.discoverFamilies.size,
            state.isInitialLoading,
            state.isRefreshing,
        )
        requestBottomPaddingUpdate(trigger = "resume")
    }

    override fun onDestroyView() {
        unregisterBottomPaddingSources()
        bottomPaddingAnimator?.cancel()
        bottomPaddingAnimator = null
        binding.myFamiliesRecyclerView.adapter = null
        binding.discoverFamiliesRecyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun setupLayoutMetrics() {
        baseContentBottomPadding = binding.homeContentContainer.paddingBottom
        appliedContentBottomPadding = binding.homeContentContainer.paddingBottom
    }

    private fun observeBottomPaddingRequests() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastTargetPadding = Int.MIN_VALUE
                bottomPaddingRequests.collectLatest { request ->
                    if (request.targetPaddingPx == lastTargetPadding) {
                        return@collectLatest
                    }
                    lastTargetPadding = request.targetPaddingPx
                    applyBottomPaddingIncrementally(
                        targetPaddingPx = request.targetPaddingPx,
                        trigger = request.trigger,
                    )
                }
            }
        }
    }

    private fun registerBottomPaddingSources() {
        binding.root.addOnLayoutChangeListener(hostLayoutChangeListener)
        findHostView(R.id.fragment_container)?.addOnLayoutChangeListener(hostLayoutChangeListener)
        findHostView(R.id.bottomNavBar)?.addOnLayoutChangeListener(hostLayoutChangeListener)
        findHostView(R.id.createFamilyFab)?.addOnLayoutChangeListener(hostLayoutChangeListener)
    }

    private fun unregisterBottomPaddingSources() {
        binding.root.removeOnLayoutChangeListener(hostLayoutChangeListener)
        findHostView(R.id.fragment_container)?.removeOnLayoutChangeListener(hostLayoutChangeListener)
        findHostView(R.id.bottomNavBar)?.removeOnLayoutChangeListener(hostLayoutChangeListener)
        findHostView(R.id.createFamilyFab)?.removeOnLayoutChangeListener(hostLayoutChangeListener)
    }

    private fun findHostView(viewId: Int): View? {
        return activity?.findViewById(viewId)
    }

    private fun requestBottomPaddingUpdate(trigger: String) {
        val request = BottomPaddingRequest(
            targetPaddingPx = calculateTargetBottomPaddingPx(),
            trigger = trigger,
        )

        if (!bottomPaddingRequests.tryEmit(request)) {
            viewLifecycleOwner.lifecycleScope.launch {
                bottomPaddingRequests.emit(request)
            }
        }
    }

    private fun calculateTargetBottomPaddingPx(): Int {
        val fragmentContainer = findHostView(R.id.fragment_container) ?: return baseContentBottomPadding
        val fab = findHostView(R.id.createFamilyFab) ?: return baseContentBottomPadding

        if (!fab.isVisible) {
            return baseContentBottomPadding
        }

        val containerRect = Rect()
        val fabRect = Rect()
        val hasContainerRect = fragmentContainer.getGlobalVisibleRect(containerRect)
        val hasFabRect = fab.getGlobalVisibleRect(fabRect)
        if (!hasContainerRect || !hasFabRect) {
            return baseContentBottomPadding
        }

        val overlapPx = (containerRect.bottom - fabRect.top).coerceAtLeast(0)
        if (overlapPx == 0) {
            return baseContentBottomPadding
        }

        val contentGapPx = resources.getDimensionPixelSize(R.dimen.home_bottom_fab_content_gap)
        return baseContentBottomPadding + overlapPx + contentGapPx
    }

    private fun applyBottomPaddingIncrementally(targetPaddingPx: Int, trigger: String) {
        val currentPadding = appliedContentBottomPadding
        if (currentPadding == targetPaddingPx) {
            return
        }

        bottomPaddingAnimator?.cancel()
        val shouldAnimate = !isReducedMotionEnabled() && currentPadding != 0
        if (!shouldAnimate) {
            updateContentBottomPadding(targetPaddingPx)
            Timber.tag(TAG).i(
                "event=home_bottom_padding_applied mode=immediate trigger=%s from_px=%d to_px=%d",
                trigger,
                currentPadding,
                targetPaddingPx,
            )
            return
        }

        bottomPaddingAnimator = ValueAnimator.ofInt(currentPadding, targetPaddingPx).apply {
            duration = BOTTOM_PADDING_ANIMATION_DURATION_MS
            interpolator = bottomPaddingInterpolator
            addUpdateListener { animator ->
                updateContentBottomPadding(animator.animatedValue as Int)
            }
            start()
        }

        Timber.tag(TAG).i(
            "event=home_bottom_padding_applied mode=animated trigger=%s from_px=%d to_px=%d",
            trigger,
            currentPadding,
            targetPaddingPx,
        )
    }

    private fun updateContentBottomPadding(paddingPx: Int) {
        binding.homeContentContainer.updatePadding(bottom = paddingPx)
        appliedContentBottomPadding = paddingPx
    }

    private fun isReducedMotionEnabled(): Boolean {
        val context = context ?: return true
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return true
        }

        val animatorScale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        return animatorScale == 0f
    }

    private fun setupRecyclerViews() {
        myFamiliesAdapter = HomeFamilyCardAdapter(
            onFamilyClick = {
                (activity as? MainActivity)?.openFamilyDetail(
                    familyId = it,
                    source = FamilyDetailEntrySource.HOME_MY_FAMILY,
                )
            },
        )
        discoverFamiliesAdapter = HomeDiscoverRowAdapter(
            onRowClick = {
                (activity as? MainActivity)?.openFamilyDetail(
                    familyId = it,
                    source = FamilyDetailEntrySource.HOME_DISCOVER_ROW,
                )
            },
            onJoinClick = {
                (activity as? MainActivity)?.openFamilyDetail(
                    familyId = it,
                    source = FamilyDetailEntrySource.HOME_DISCOVER_JOIN,
                    openJoinOnEnter = true,
                )
            },
        )

        binding.myFamiliesRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
            adapter = myFamiliesAdapter
            if (itemDecorationCount == 0) {
                addItemDecoration(
                    EndSpacingItemDecoration(
                        spacingPx = resources.getDimensionPixelSize(R.dimen.home_card_gap),
                    ),
                )
            }
        }

        binding.discoverFamiliesRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = discoverFamiliesAdapter
        }
    }

    private fun setupInteractions() {
        binding.homeSwipeRefreshLayout.setOnRefreshListener {
            Timber.tag(TAG).i("event=home_manual_refresh_requested source=swipe_refresh")
            viewModel.refresh()
        }
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun registerFamilyDetailResultListener() {
        parentFragmentManager.setFragmentResultListener(
            FAMILY_DETAIL_RESULT_KEY,
            viewLifecycleOwner,
        ) { _, bundle ->
            val membershipChanged = bundle.getBoolean(FAMILY_DETAIL_RESULT_MEMBERSHIP_CHANGED, false)
            if (membershipChanged) {
                Timber.tag(TAG).i("event=home_membership_changed_refresh_requested")
                viewModel.refreshFromMembershipChanged()
            }
        }
    }

    private fun render(state: HomeUiState) {
        binding.homeSwipeRefreshLayout.isRefreshing = state.isRefreshing

        if (state.isInitialLoading) {
            binding.homeProgressBar.visible()
        } else {
            binding.homeProgressBar.gone()
        }

        binding.homeErrorTextView.text = state.errorMessage.orEmpty()
        if (state.errorMessage.isNullOrBlank()) {
            binding.homeErrorTextView.gone()
        } else {
            binding.homeErrorTextView.visible()
        }

        myFamiliesAdapter.submitList(state.myFamilies)
        discoverFamiliesAdapter.submitList(state.discoverFamilies)

        binding.myFamiliesSection.visibility = if (state.myFamilies.isEmpty()) {
            View.GONE
        } else {
            View.VISIBLE
        }
        binding.discoverFamiliesSection.visibility = if (state.discoverFamilies.isEmpty()) {
            View.GONE
        } else {
            View.VISIBLE
        }
        binding.homeEmptyStateTextView.visibility = if (state.isEmpty && !state.isInitialLoading) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private class EndSpacingItemDecoration(
        private val spacingPx: Int,
    ) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State,
        ) {
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) {
                return
            }
            val isLastItem = position == state.itemCount - 1
            outRect.right = if (isLastItem) 0 else spacingPx
        }
    }

    private data class BottomPaddingRequest(
        val targetPaddingPx: Int,
        val trigger: String,
    )

    private companion object {
        const val TAG = "HomeFragment"
        const val BOTTOM_PADDING_ANIMATION_DURATION_MS = 260L
    }
}
