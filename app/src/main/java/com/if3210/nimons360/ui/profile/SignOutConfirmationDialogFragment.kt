package com.if3210.nimons360.ui.profile

import android.app.Dialog
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.if3210.nimons360.R
import androidx.core.graphics.drawable.toDrawable

class SignOutConfirmationDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val inflater = requireActivity().layoutInflater
        val rootView = inflater.inflate(R.layout.sign_out_modal, null)

        rootView.findViewById<View>(R.id.cancelButton).setOnClickListener {
            dismiss()
        }

        rootView.findViewById<View>(R.id.confirmSignOutButton).setOnClickListener {
            parentFragmentManager.setFragmentResult(
                REQUEST_KEY,
                bundleOf(BUNDLE_KEY_CONFIRMED to true),
            )
            dismiss()
        }

        return AlertDialog.Builder(requireContext())
            .setView(rootView)
            .create()
            .apply {
                window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            }
    }

    companion object {
        const val REQUEST_KEY = "sign_out_confirmation_request"
        const val BUNDLE_KEY_CONFIRMED = "bundle_confirmed"
    }
}


