package com.if3210.nimons360.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.if3210.nimons360.R
import com.if3210.nimons360.MainActivity
import com.if3210.nimons360.databinding.FragmentProfileBinding
import com.if3210.nimons360.ui.common.ReconnectAware
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ProfileFragment : Fragment(), ReconnectAware {
	private val viewModel: ProfileViewModel by viewModels()
	private var _binding: FragmentProfileBinding? = null
	private val binding get() = _binding!!

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View {
		_binding = FragmentProfileBinding.inflate(inflater, container, false)
		return binding.root
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)

		binding.profileSwipeRefreshLayout.setOnRefreshListener {
			viewModel.refresh()
		}

		parentFragmentManager.setFragmentResultListener(
			EditProfile.REQUEST_KEY,
			viewLifecycleOwner,
		) { _, result ->
			val updatedDisplayName = result.getString(EditProfile.BUNDLE_KEY_DISPLAY_NAME).orEmpty()
			if (updatedDisplayName.isNotBlank()) {
				viewModel.updateProfileName(updatedDisplayName)
			}
		}

		parentFragmentManager.setFragmentResultListener(
			SignOutConfirmationDialogFragment.REQUEST_KEY,
			viewLifecycleOwner,
		) { _, result ->
			val isConfirmed = result.getBoolean(SignOutConfirmationDialogFragment.BUNDLE_KEY_CONFIRMED, false)
			if (isConfirmed) {
				viewModel.logout()
			}
		}

		binding.editProfileButton.setOnClickListener {
			val currentDisplayName = viewModel.uiState.value.fullName
			EditProfile
				.newInstance(currentDisplayName)
				.show(parentFragmentManager, EditProfile::class.java.simpleName)
		}

		binding.logoutButton.setOnClickListener {
			if (viewModel.uiState.value.isProfileLoading || viewModel.uiState.value.isUpdatingProfile || viewModel.uiState.value.isLoggingOut) {
				return@setOnClickListener
			}

			SignOutConfirmationDialogFragment().show(
				parentFragmentManager,
				SignOutConfirmationDialogFragment::class.java.simpleName,
			)
		}

		viewLifecycleOwner.lifecycleScope.launch {
			viewModel.uiState.collectLatest { state ->
				binding.profileSwipeRefreshLayout.isRefreshing = state.isRefreshing
				val isBusy = state.isProfileLoading || state.isUpdatingProfile || state.isLoggingOut

				binding.logoutButton.isEnabled = !isBusy
				binding.editProfileButton.isEnabled = !isBusy
				binding.loadingProgressBar.visibility = if (isBusy) View.VISIBLE else View.GONE
				binding.profileNameTextView.text = state.fullName.ifBlank { getString(R.string.profile_name_placeholder) }
				binding.profileEmailTextView.text = state.email.ifBlank { getString(R.string.profile_email_placeholder) }
				binding.profileAvatarTextView.text = state.avatarInitial
				binding.errorTextView.text = state.errorMessage.orEmpty()
				binding.errorTextView.visibility = if (state.errorMessage.isNullOrBlank()) View.GONE else View.VISIBLE
			}
		}
	}

	override fun onResume() {
		super.onResume()
		(activity as? MainActivity)?.setTopBarConfig(
			MainActivity.TopBarConfig(
					title = getString(R.string.profile),
				isVisible = true,
				showBackButton = true,
				onBackClick = {
					(activity as? MainActivity)?.navigateToHomeTab()
				},
			),
		)
	}

	override fun onReconnected() {
		viewModel.refresh()
	}

	override fun onDestroyView() {
		_binding = null
		super.onDestroyView()
	}
}

