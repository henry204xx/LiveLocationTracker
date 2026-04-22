package com.if3210.nimons360.sensor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.if3210.nimons360.di.IoDispatcher
import com.if3210.nimons360.model.InternetStatus
import com.if3210.nimons360.model.NetworkStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber

@Singleton
class NetworkSensor @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) {

    private val connectivityManager: ConnectivityManager =
        context.getSystemService(ConnectivityManager::class.java)

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Timber.tag(TAG).e(throwable, "NetworkSensor scope failure")
    }
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher + coroutineExceptionHandler)

    val networkStatus: StateFlow<NetworkStatus> = callbackFlow {
        val validatedNetworks = linkedMapOf<Network, InternetStatus>()

        fun sendCurrentStatus() {
            if (validatedNetworks.isEmpty()) {
                trySend(NetworkStatus.Disconnected)
                return
            }

            val preferredType = when {
                validatedNetworks.values.any { it == InternetStatus.WIFI } -> InternetStatus.WIFI
                else -> InternetStatus.MOBILE
            }
            trySend(NetworkStatus.Connected(type = preferredType))
        }

        fun updateNetwork(network: Network, capabilities: NetworkCapabilities?) {
            val status = capabilities?.let { mapNetworkCapabilities(it) }
            if (status is NetworkStatus.Connected) {
                validatedNetworks[network] = status.type
            } else {
                validatedNetworks.remove(network)
            }
            sendCurrentStatus()
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                updateNetwork(network, capabilities)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                updateNetwork(network, networkCapabilities)
            }

            override fun onLost(network: Network) {
                validatedNetworks.remove(network)
                sendCurrentStatus()
            }

            override fun onUnavailable() {
                validatedNetworks.clear()
                trySend(NetworkStatus.Disconnected)
            }
        }

        val registerResult = runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
        }
        if (registerResult.isFailure) {
            close(registerResult.exceptionOrNull())
        } else {
            val activeNetwork = connectivityManager.activeNetwork
            val activeCapabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
            if (activeNetwork != null) {
                updateNetwork(activeNetwork, activeCapabilities)
            } else {
                trySend(NetworkStatus.Disconnected)
            }
        }

        awaitClose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }
        .distinctUntilChanged()
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = resolveCurrentStatus(),
        )

    private fun resolveCurrentStatus(): NetworkStatus {
        val activeNetwork = connectivityManager.activeNetwork ?: return NetworkStatus.Disconnected
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return NetworkStatus.Disconnected
        return mapNetworkCapabilities(capabilities)
    }

    private fun mapNetworkCapabilities(capabilities: NetworkCapabilities): NetworkStatus {
        val hasInternetCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidatedInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (!hasInternetCapability || !isValidatedInternet) {
            return NetworkStatus.Disconnected
        }

        val type = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> InternetStatus.WIFI

            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> InternetStatus.MOBILE
            else -> InternetStatus.MOBILE
        }

        return NetworkStatus.Connected(type = type)
    }

    companion object {
        private const val TAG = "NetworkSensor"
    }
}
