package com.if3210.nimons360

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.if3210.nimons360.sensor.NetworkSensor
import com.if3210.nimons360.ui.auth.AuthFlowViewModel
import com.if3210.nimons360.ui.auth.AuthLoadingFragment
import com.if3210.nimons360.ui.auth.LoginFragment
import com.if3210.nimons360.ui.common.OfflinePopupEventBus
import com.if3210.nimons360.ui.common.OfflinePopupController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AuthActivity : FragmentActivity() {

    private val authFlowViewModel: AuthFlowViewModel by viewModels()
    @Inject
    lateinit var networkSensor: NetworkSensor
    @Inject
    lateinit var offlinePopupEventBus: OfflinePopupEventBus

    private lateinit var offlinePopupController: OfflinePopupController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_auth)
        offlinePopupController = OfflinePopupController(findViewById(R.id.offlinePopup))

        if (savedInstanceState == null) {
            renderFragment(AuthLoadingFragment())
        }

        lifecycleScope.launch {
            authFlowViewModel.uiState.collectLatest { state ->
                when {
                    state.isCheckingAuth -> renderFragment(AuthLoadingFragment())
                    state.isAuthenticated -> openMainAndFinish()
                    else -> renderFragment(LoginFragment())
                }
            }
        }

        observeNetworkStatus()
        observeOfflinePopupRequests()
    }

    private fun observeNetworkStatus() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                networkSensor.networkStatus.collectLatest { status ->
                    offlinePopupController.onNetworkStatusChanged(status)
                }
            }
        }
    }

    private fun observeOfflinePopupRequests() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                offlinePopupEventBus.showRequests.collectLatest {
                    offlinePopupController.onServerDataRequired()
                }
            }
        }
    }

    private fun renderFragment(fragment: Fragment) {
        val current = supportFragmentManager.findFragmentById(R.id.fragment_container)
        if (current?.javaClass == fragment.javaClass) return

        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragment_container, fragment)
        }
    }

    private fun openMainAndFinish() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            },
        )
        finish()
    }
}

