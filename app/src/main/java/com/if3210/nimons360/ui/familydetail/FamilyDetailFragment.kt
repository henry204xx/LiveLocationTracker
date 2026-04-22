package com.if3210.nimons360.ui.familydetail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.if3210.nimons360.MainActivity
import com.if3210.nimons360.ui.common.ReconnectAware
import com.if3210.nimons360.ui.theme.Nimons360Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class FamilyDetailFragment : Fragment(), ReconnectAware {

    private val viewModel: FamilyDetailViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        collectEffects()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                Nimons360Theme(dynamicColor = false) {
                    FamilyDetailRoute(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (activity as? MainActivity)?.setShellChromeVisible(false)
        val state = viewModel.uiState.value
        Timber.tag(TAG).i(
            "event=family_detail_screen_entered family_id=%d source=%s membership=%s member_count=%d has_code=%s",
            state.familyId,
            state.source.name.lowercase(),
            state.isMember,
            state.members.size,
            !state.familyCode.isNullOrBlank(),
        )
    }

    override fun onDestroyView() {
        (activity as? MainActivity)?.setShellChromeVisible(true)
        super.onDestroyView()
    }

    override fun onReconnected() {
        viewModel.refresh()
    }

    private fun collectEffects() {
        lifecycleScope.launch {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is FamilyDetailEffect.PublishMembershipChanged -> {
                        setFragmentResult(
                            FAMILY_DETAIL_RESULT_KEY,
                            bundleOf(
                                FAMILY_DETAIL_RESULT_FAMILY_ID to effect.familyId,
                                FAMILY_DETAIL_RESULT_MEMBERSHIP_CHANGED to effect.membershipChanged,
                            ),
                        )
                    }

                    FamilyDetailEffect.NavigateBack -> {
                        parentFragmentManager.popBackStack()
                    }

                    is FamilyDetailEffect.ShowSnackbar -> Unit
                }
            }
        }
    }

    companion object {
        private const val TAG = "FamilyDetailFragment"

        fun newInstance(
            familyId: Int,
            source: FamilyDetailEntrySource,
            openJoinOnEnter: Boolean,
        ): FamilyDetailFragment {
            return FamilyDetailFragment().apply {
                arguments = familyDetailArguments(
                    familyId = familyId,
                    source = source,
                    openJoinOnEnter = openJoinOnEnter,
                )
            }
        }
    }
}
