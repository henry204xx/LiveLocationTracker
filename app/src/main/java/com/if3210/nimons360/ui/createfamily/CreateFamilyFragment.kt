package com.if3210.nimons360.ui.createfamily

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.widget.doAfterTextChanged
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import coil3.load
import com.if3210.nimons360.MainActivity
import com.if3210.nimons360.R
import com.if3210.nimons360.databinding.FragmentCreateFamilyBinding
import com.if3210.nimons360.ui.familydetail.FamilyDetailEntrySource
import com.if3210.nimons360.util.enablePressFeedback
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class CreateFamilyFragment : Fragment() {

    private var _binding: FragmentCreateFamilyBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CreateFamilyViewModel by lazy(LazyThreadSafetyMode.NONE) {
        viewModelOverrideFactory?.invoke()
            ?: ViewModelProvider(this, defaultViewModelProviderFactory)[CreateFamilyViewModel::class.java]
    }

    private lateinit var iconAdapter: CreateFamilyIconAdapter
    private lateinit var backPressedCallback: OnBackPressedCallback

    private var isSyncingNameProgrammatically = false
    private var hasNameFieldBeenFocused = false
    private var baseTopBarPaddingTop = 0
    private var baseTopBarPaddingLeft = 0
    private var baseTopBarPaddingRight = 0
    private var baseContentPaddingLeft = 0
    private var baseContentPaddingRight = 0
    private var baseContentPaddingBottom = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        collectEffects()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCreateFamilyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupLayoutMetrics()
        setupInsets()
        setupBackPressedCallback()
        setupIconGrid()
        setupInteractions()
        registerDiscardDialogResultListener()
        observeUiState()
    }

    override fun onResume() {
        super.onResume()
        (activity as? MainActivity)?.setShellChromeVisible(false)
        val state = viewModel.uiState.value
        Timber.tag(TAG).i(
            "event=create_family_screen_entered name_length=%d icon_index=%d is_dirty=%s",
            state.name.trim().length,
            createFamilyIconIndex(state.selectedIconUrl),
            state.isDirty,
        )
    }

    override fun onDestroyView() {
        (activity as? MainActivity)?.setShellChromeVisible(true)
        binding.createFamilyIconRecyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun collectEffects() {
        lifecycleScope.launch {
            viewModel.effects.collect { effect ->
                when (effect) {
                    CreateFamilyEffect.NavigateBack -> {
                        parentFragmentManager.popBackStack()
                    }

                    is CreateFamilyEffect.NavigateToCreatedFamily -> {
                        val hostActivity = activity as? MainActivity
                        setFragmentResult(
                            CREATE_FAMILY_RESULT_KEY,
                            bundleOf(
                                CREATE_FAMILY_RESULT_CREATED to true,
                                CREATE_FAMILY_RESULT_FAMILY_ID to effect.familyId,
                            ),
                        )
                        parentFragmentManager.popBackStackImmediate()
                        hostActivity?.openFamilyDetail(
                            familyId = effect.familyId,
                            source = FamilyDetailEntrySource.CREATE_FAMILY,
                        )
                    }
                }
            }
        }
    }

    private fun setupLayoutMetrics() {
        baseTopBarPaddingTop = binding.createFamilyTopBar.paddingTop
        baseTopBarPaddingLeft = binding.createFamilyTopBar.paddingStart
        baseTopBarPaddingRight = binding.createFamilyTopBar.paddingEnd
        baseContentPaddingLeft = binding.createFamilyContentContainer.paddingStart
        baseContentPaddingRight = binding.createFamilyContentContainer.paddingEnd
        baseContentPaddingBottom = binding.createFamilyContentContainer.paddingBottom
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBarsInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = maxOf(systemBarsInsets.bottom, imeInsets.bottom)

            binding.createFamilyTopBar.updatePadding(
                left = baseTopBarPaddingLeft + systemBarsInsets.left,
                top = baseTopBarPaddingTop + systemBarsInsets.top,
                right = baseTopBarPaddingRight + systemBarsInsets.right,
            )
            binding.createFamilyContentContainer.updatePadding(
                left = baseContentPaddingLeft + systemBarsInsets.left,
                right = baseContentPaddingRight + systemBarsInsets.right,
                bottom = baseContentPaddingBottom + bottomInset,
            )
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupBackPressedCallback() {
        backPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                viewModel.onCancelRequested()
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backPressedCallback)
    }

    private fun setupIconGrid() {
        iconAdapter = CreateFamilyIconAdapter(
            onIconSelected = { iconUrl ->
                viewModel.onIconSelected(iconUrl)
            },
        )
        binding.createFamilyIconRecyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), ICON_GRID_WIDE_SPAN_COUNT)
            adapter = iconAdapter
            doOnLayout { updateIconGridSpanCount() }
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                updateIconGridSpanCount()
            }
        }
    }

    private fun setupInteractions() {
        binding.createFamilyCancelAction.setOnClickListener {
            viewModel.onCancelRequested()
        }
        binding.createFamilyCreateActionContainer.setOnClickListener {
            viewModel.onSubmit()
        }
        binding.createFamilyRetryAction.setOnClickListener {
            viewModel.onRetrySubmit()
        }
        binding.createFamilyDismissErrorAction.setOnClickListener {
            viewModel.onDismissSubmitError()
        }

        binding.createFamilyCancelAction.enablePressFeedback(pressedScale = 0.96f, pressedAlpha = 0.9f)
        binding.createFamilyCreateActionContainer.enablePressFeedback(pressedScale = 0.96f, pressedAlpha = 0.9f)
        binding.createFamilyRetryAction.enablePressFeedback(pressedScale = 0.97f, pressedAlpha = 0.92f)
        binding.createFamilyDismissErrorAction.enablePressFeedback(pressedScale = 0.97f, pressedAlpha = 0.92f)

        binding.createFamilyNameEditText.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                hasNameFieldBeenFocused = true
            } else if (hasNameFieldBeenFocused) {
                viewModel.onNameFieldBlur()
            }
        }
        binding.createFamilyNameEditText.setOnEditorActionListener { textView, actionId, _ ->
            if (actionId != EditorInfo.IME_ACTION_DONE) {
                return@setOnEditorActionListener false
            }
            val state = viewModel.uiState.value
            if (state.canSubmit) {
                viewModel.onSubmit()
            } else {
                viewModel.onNameFieldBlur()
                textView.clearFocus()
            }
            true
        }
        binding.createFamilyNameEditText.doAfterTextChanged { text ->
            if (!isSyncingNameProgrammatically) {
                viewModel.onNameChanged(text?.toString().orEmpty())
            }
        }
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun registerDiscardDialogResultListener() {
        childFragmentManager.setFragmentResultListener(
            CreateFamilyDiscardDialogFragment.REQUEST_KEY,
            viewLifecycleOwner,
        ) { _, bundle ->
            when (bundle.getString(CreateFamilyDiscardDialogFragment.RESULT_ACTION)) {
                CreateFamilyDiscardDialogFragment.ACTION_KEEP_EDITING -> {
                    viewModel.onKeepEditing()
                }

                CreateFamilyDiscardDialogFragment.ACTION_DISCARD -> {
                    viewModel.onDiscardConfirmed()
                }

                CreateFamilyDiscardDialogFragment.ACTION_DISMISS -> {
                    viewModel.onDiscardDismiss()
                }
            }
        }
    }

    private fun render(state: CreateFamilyUiState) {
        backPressedCallback.isEnabled = !state.isDiscardDialogVisible

        renderTopBar(state)
        renderNameField(state)
        renderSubmissionState(state)
        renderHeroBadge(state)

        iconAdapter.setInteractionEnabled(!state.isSubmitting)
        iconAdapter.submitList(state.iconOptions)

        syncDiscardDialog(state.isDiscardDialogVisible)
    }

    private fun renderTopBar(state: CreateFamilyUiState) {
        binding.createFamilyCancelAction.isEnabled = !state.isSubmitting
        binding.createFamilyCancelAction.alpha = if (state.isSubmitting) DISABLED_ACTION_ALPHA else 1f

        binding.createFamilyCreateActionContainer.isEnabled = state.canSubmit
        binding.createFamilyCreateActionContainer.alpha = if (state.canSubmit || state.isSubmitting) 1f else DISABLED_ACTION_ALPHA
        binding.createFamilyCreateActionTextView.isInvisible = state.isSubmitting
        binding.createFamilyCreateActionProgress.isVisible = state.isSubmitting
    }

    private fun renderHeroBadge(state: CreateFamilyUiState) {
        val selectedIcon = state.iconOptions.firstOrNull { it.iconUrl == state.selectedIconUrl }
            ?: defaultIconOptions().first()
        binding.createFamilyHeroEmojiTextView.text = selectedIcon.fallbackEmoji
        binding.createFamilyHeroIconImageView.visibility = View.GONE
        binding.createFamilyHeroEmojiTextView.visibility = View.VISIBLE
        binding.createFamilyHeroIconImageView.load(selectedIcon.iconUrl) {
            listener(
                onSuccess = { _, _ ->
                    binding.createFamilyHeroIconImageView.visibility = View.VISIBLE
                    binding.createFamilyHeroEmojiTextView.visibility = View.GONE
                },
                onError = { _, _ ->
                    binding.createFamilyHeroIconImageView.visibility = View.GONE
                    binding.createFamilyHeroEmojiTextView.visibility = View.VISIBLE
                },
            )
        }
        binding.createFamilyHeroBadge.contentDescription = selectedIcon.contentDescription
    }

    private fun renderSubmissionState(state: CreateFamilyUiState) {
        binding.createFamilyLoadingStatusContainer.isGone = true
        binding.createFamilyErrorStatusContainer.isGone = true
        binding.createFamilySuccessStatusContainer.isGone = true

        when (val submissionStatus = state.submissionStatus) {
            CreateFamilySubmissionStatus.Idle -> Unit

            CreateFamilySubmissionStatus.Submitting -> {
                binding.createFamilyLoadingStatusContainer.isVisible = true
            }

            is CreateFamilySubmissionStatus.Failed -> {
                binding.createFamilyErrorStatusContainer.isVisible = true
                binding.createFamilyErrorStatusTextView.text = submissionStatus.message
            }

            CreateFamilySubmissionStatus.Succeeded -> {
                binding.createFamilySuccessStatusContainer.isVisible = true
            }
        }
    }

    private fun renderNameField(state: CreateFamilyUiState) {
        binding.createFamilyNameEditText.isEnabled = !state.isSubmitting
        syncNameFieldText(state.name)

        binding.createFamilyNameCounterTextView.text = getString(
            R.string.create_family_name_counter,
            state.nameCount,
            state.maxNameLength,
        )
        binding.createFamilyNameErrorTextView.isVisible = state.isNameErrorVisible
        binding.createFamilyNameFieldContainer.setBackgroundResource(
            if (state.isNameErrorVisible) {
                R.drawable.bg_create_family_name_field_error
            } else {
                R.drawable.bg_create_family_name_field
            },
        )
    }

    private fun syncNameFieldText(expectedText: String) {
        val editText = binding.createFamilyNameEditText
        val currentText = editText.text?.toString().orEmpty()
        if (currentText == expectedText) {
            return
        }

        val selectionStart = editText.selectionStart.coerceAtLeast(0)
        isSyncingNameProgrammatically = true
        editText.setText(expectedText)
        editText.setSelection(selectionStart.coerceAtMost(expectedText.length))
        isSyncingNameProgrammatically = false
    }

    private fun updateIconGridSpanCount() {
        val layoutManager = binding.createFamilyIconRecyclerView.layoutManager as? GridLayoutManager ?: return
        val availableWidthPx = binding.createFamilyIconRecyclerView.width -
            binding.createFamilyIconRecyclerView.paddingLeft -
            binding.createFamilyIconRecyclerView.paddingRight
        if (availableWidthPx <= 0) {
            return
        }

        val availableWidthDp = availableWidthPx / resources.displayMetrics.density
        val spanCount = if (availableWidthDp < ICON_GRID_COMPACT_THRESHOLD_DP) {
            ICON_GRID_COMPACT_SPAN_COUNT
        } else {
            ICON_GRID_WIDE_SPAN_COUNT
        }

        if (layoutManager.spanCount != spanCount) {
            layoutManager.spanCount = spanCount
        }
    }

    private fun syncDiscardDialog(isVisible: Boolean) {
        val existingDialog = childFragmentManager.findFragmentByTag(CreateFamilyDiscardDialogFragment.TAG)
            as? CreateFamilyDiscardDialogFragment

        if (isVisible) {
            if (existingDialog == null) {
                CreateFamilyDiscardDialogFragment().show(
                    childFragmentManager,
                    CreateFamilyDiscardDialogFragment.TAG,
                )
            }
        } else {
            existingDialog?.dismissAllowingStateLoss()
        }
    }

    companion object {
        private const val TAG = "CreateFamilyFragment"
        private const val ICON_GRID_COMPACT_THRESHOLD_DP = 340f
        private const val ICON_GRID_COMPACT_SPAN_COUNT = 4
        private const val ICON_GRID_WIDE_SPAN_COUNT = 5
        private const val DISABLED_ACTION_ALPHA = 0.38f

        @Volatile
        internal var viewModelOverrideFactory: (() -> CreateFamilyViewModel)? = null
    }
}
