package com.if3210.nimons360.ui.createfamily

import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import androidx.core.graphics.drawable.toDrawable
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.if3210.nimons360.databinding.DialogCreateFamilyDiscardBinding
import com.if3210.nimons360.util.enablePressFeedback

class CreateFamilyDiscardDialogFragment : DialogFragment() {

    private var hasReportedAction: Boolean = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogCreateFamilyDiscardBinding.inflate(requireActivity().layoutInflater)

        binding.createFamilyDiscardKeepEditingButton.enablePressFeedback(pressedScale = 0.97f, pressedAlpha = 0.92f)
        binding.createFamilyDiscardConfirmButton.enablePressFeedback(pressedScale = 0.97f, pressedAlpha = 0.92f)

        binding.createFamilyDiscardKeepEditingButton.setOnClickListener {
            reportAction(ACTION_KEEP_EDITING)
            dismiss()
        }
        binding.createFamilyDiscardConfirmButton.setOnClickListener {
            reportAction(ACTION_DISCARD)
            dismiss()
        }

        return AlertDialog.Builder(requireContext())
            .setView(binding.root)
            .create()
            .apply {
                window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            }
    }

    override fun onDismiss(dialog: android.content.DialogInterface) {
        if (!hasReportedAction) {
            reportAction(ACTION_DISMISS)
        }
        super.onDismiss(dialog)
    }

    private fun reportAction(action: String) {
        if (hasReportedAction) {
            return
        }
        hasReportedAction = true
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(RESULT_ACTION to action),
        )
    }

    companion object {
        const val TAG = "CreateFamilyDiscardDialog"
        const val REQUEST_KEY = "create_family_discard_request"
        const val RESULT_ACTION = "create_family_discard_result_action"
        const val ACTION_KEEP_EDITING = "keep_editing"
        const val ACTION_DISCARD = "discard"
        const val ACTION_DISMISS = "dismiss"
    }
}
