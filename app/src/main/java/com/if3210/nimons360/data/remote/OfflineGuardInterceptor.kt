package com.if3210.nimons360.data.remote

import com.if3210.nimons360.model.NetworkStatus
import com.if3210.nimons360.sensor.NetworkSensor
import com.if3210.nimons360.ui.common.OfflinePopupEventBus
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.Response

@Singleton
class OfflineGuardInterceptor @Inject constructor(
    private val networkSensor: NetworkSensor,
    private val offlinePopupEventBus: OfflinePopupEventBus,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val networkStatus = networkSensor.networkStatus.value
        if (networkStatus is NetworkStatus.Disconnected) {
            offlinePopupEventBus.requestShow()
            throw IOException(OFFLINE_ERROR_MESSAGE)
        }

        return chain.proceed(chain.request())
    }

    companion object {
        const val OFFLINE_ERROR_MESSAGE =
            "No internet connection. Please reconnect and try again."
    }
}

