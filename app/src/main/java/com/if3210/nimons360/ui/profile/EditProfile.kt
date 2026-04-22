package com.if3210.nimons360.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialog
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.if3210.nimons360.R
import com.if3210.nimons360.databinding.EditProfileBinding
import com.if3210.nimons360.util.normalizeSingleLineInput

class EditProfile : BottomSheetDialogFragment() {

    private var _binding: EditProfileBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?) =
        BottomSheetDialog(requireContext(), theme).apply {
            setOnShowListener {
                findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                    ?.setBackgroundResource(R.drawable.bg_bottom_sheet_rounded)
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = EditProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val currentDisplayName = requireArguments().getString(ARG_CURRENT_DISPLAY_NAME).orEmpty()
        binding.displayNameEditText.setText(currentDisplayName)
        binding.displayNameEditText.setSelection(currentDisplayName.length)

        binding.cancelButton.setOnClickListener { dismiss() }
        binding.saveButton.setOnClickListener {
            val updatedDisplayName = binding.displayNameEditText.text?.toString().orEmpty().normalizeSingleLineInput()
            if (updatedDisplayName.isBlank()) {
                binding.displayNameEditText.error = getString(R.string.display_name_must_not_be_empty)
                return@setOnClickListener
            }

            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(BUNDLE_KEY_DISPLAY_NAME to updatedDisplayName),
            )
            dismiss()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val REQUEST_KEY = "edit_profile_request"
        const val BUNDLE_KEY_DISPLAY_NAME = "bundle_display_name"

        private const val ARG_CURRENT_DISPLAY_NAME = "arg_current_display_name"

        fun newInstance(currentDisplayName: String): EditProfile {
            return EditProfile().apply {
                arguments = bundleOf(ARG_CURRENT_DISPLAY_NAME to currentDisplayName)
            }
        }
    }
}


