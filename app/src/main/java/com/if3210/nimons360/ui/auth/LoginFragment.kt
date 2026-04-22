package com.if3210.nimons360.ui.auth

import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.if3210.nimons360.R
import com.if3210.nimons360.databinding.FragmentLoginBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LoginFragment : Fragment() {

	private val viewModel: LoginViewModel by viewModels()
	private var _binding: FragmentLoginBinding? = null
	private val binding get() = _binding!!
	private var isPasswordVisible = false

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View {
		_binding = FragmentLoginBinding.inflate(inflater, container, false)
		return binding.root
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)
		applyPasswordVisibilityState()

		binding.emailEditText.setText(viewModel.uiState.value.email)
		binding.passwordEditText.setText(viewModel.uiState.value.password)

		binding.emailEditText.doAfterTextChanged {
			viewModel.onEmailChanged(it?.toString().orEmpty())
		}
		binding.passwordEditText.doAfterTextChanged {
			viewModel.onPasswordChanged(it?.toString().orEmpty())
		}

		binding.loginButton.setOnClickListener {
			viewModel.login()
		}

		binding.passwordVisibilityToggle.setOnClickListener {
			isPasswordVisible = !isPasswordVisible
			applyPasswordVisibilityState()
		}

		viewLifecycleOwner.lifecycleScope.launch {
			viewModel.uiState.collectLatest { state ->
				binding.emailEditText.isEnabled = !state.isLoading
				binding.passwordEditText.isEnabled = !state.isLoading
				binding.loginButton.isEnabled = !state.isLoading
				binding.loadingProgressBar.visibility = if (state.isLoading) View.VISIBLE else View.GONE
				binding.errorTextView.text = state.errorMessage.orEmpty()
				binding.errorTextView.visibility = if (state.errorMessage.isNullOrBlank()) View.GONE else View.VISIBLE
			}
		}
	}

	private fun applyPasswordVisibilityState() {
		val selectionStart = binding.passwordEditText.selectionStart
		val selectionEnd = binding.passwordEditText.selectionEnd
		binding.passwordEditText.transformationMethod = if (isPasswordVisible) {
			HideReturnsTransformationMethod.getInstance()
		} else {
			PasswordTransformationMethod.getInstance()
		}
		binding.passwordVisibilityToggle.text = getString(if (isPasswordVisible) R.string.hide else R.string.show)
		binding.passwordEditText.setSelection(selectionStart.coerceAtLeast(0), selectionEnd.coerceAtLeast(0))
	}

	override fun onDestroyView() {
		_binding = null
		super.onDestroyView()
	}
}

