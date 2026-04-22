package com.if3210.nimons360.ui.common

import android.view.View
import androidx.core.view.isVisible
import com.if3210.nimons360.model.NetworkStatus

class OfflinePopupController(
    private val popupView: View,
) {
    private var isOffline = false
    private var isDismissedByUser = false

    init {
        popupView.isVisible = false
        popupView.setOnClickListener {
            if (isOffline) {
                isDismissedByUser = true
                popupView.isVisible = false
            }
        }
    }

    fun onNetworkStatusChanged(status: NetworkStatus) {
        when (status) {
            is NetworkStatus.Disconnected -> {
                isOffline = true
                if (!isDismissedByUser) {
                    showPopup()
                }
            }

            is NetworkStatus.Connected -> {
                isOffline = false
                isDismissedByUser = false
                popupView.isVisible = false
            }
        }
    }

    fun onServerDataRequired() {
        if (isOffline) {
            showPopup()
        }
    }

    private fun showPopup() {
        if (!popupView.isVisible) {
            popupView.isVisible = true
        }
    }
}

