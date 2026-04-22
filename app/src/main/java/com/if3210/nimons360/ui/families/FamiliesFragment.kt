package com.if3210.nimons360.ui.families

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import com.if3210.nimons360.MainActivity
import com.if3210.nimons360.R
import com.if3210.nimons360.ui.common.ReconnectAware
import com.if3210.nimons360.ui.createfamily.CREATE_FAMILY_RESULT_CREATED
import com.if3210.nimons360.ui.createfamily.CREATE_FAMILY_RESULT_KEY
import com.if3210.nimons360.ui.familydetail.FAMILY_DETAIL_RESULT_KEY
import com.if3210.nimons360.ui.familydetail.FAMILY_DETAIL_RESULT_MEMBERSHIP_CHANGED
import com.if3210.nimons360.ui.familydetail.FamilyDetailEntrySource
import com.if3210.nimons360.ui.theme.Nimons360Theme
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber

@AndroidEntryPoint
class FamiliesFragment : Fragment(), ReconnectAware {

    private val viewModel: FamiliesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        parentFragmentManager.setFragmentResultListener(
            FAMILY_DETAIL_RESULT_KEY,
            this,
        ) { _, bundle ->
            val membershipChanged = bundle.getBoolean(FAMILY_DETAIL_RESULT_MEMBERSHIP_CHANGED, false)
            if (membershipChanged) {
                viewModel.refresh()
            }
        }
        parentFragmentManager.setFragmentResultListener(
            CREATE_FAMILY_RESULT_KEY,
            this,
        ) { _, bundle ->
            val wasCreated = bundle.getBoolean(CREATE_FAMILY_RESULT_CREATED, false)
            if (wasCreated) {
                viewModel.refresh()
            }
        }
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
                    FamiliesRoute(
                        viewModel = viewModel,
                        onFamilyClick = { familyId ->
                            (activity as? MainActivity)?.openFamilyDetail(
                                familyId = familyId,
                                source = FamilyDetailEntrySource.FAMILIES_LIST,
                            )
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Timber.tag(TAG).i("event=families_screen_entered")
        (activity as? MainActivity)?.setTopBarConfig(
            MainActivity.TopBarConfig(
                title = getString(R.string.families),
                isVisible = true,
                showAddButton = true,
                onAddClick = {
                    (activity as? MainActivity)?.openCreateFamily()
                },
            ),
        )
    }

    override fun onReconnected() {
        Timber.tag(TAG).i("event=families_reconnect_refresh_requested")
        viewModel.refreshFromReconnect()
    }

    private companion object {
        const val TAG = "FamiliesFragment"
    }
}
