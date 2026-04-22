package com.if3210.nimons360.data.remote

import com.if3210.nimons360.data.local.SecureTokenStore
import com.if3210.nimons360.di.IoDispatcher
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import timber.log.Timber

@Singleton
class AuthTokenCache @Inject constructor(
    private val secureTokenStore: SecureTokenStore,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    @Volatile
    private var cachedToken: String? = null
    @Volatile
    private var isCachePrimed = false
    private val cachePrimeLock = Any()

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Timber.tag(TAG).e(throwable, "AuthTokenCache scope failure")
    }
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher + coroutineExceptionHandler)

    init {
        scope.launch {
            secureTokenStore.tokenFlow().collect { token ->
                cachedToken = token
                isCachePrimed = true
            }
        }

        scope.launch {
            secureTokenStore.tokenCorruptionEvents.collect {
                cachedToken = null
                isCachePrimed = true
                AuthSessionEvents.notifySessionExpired()
            }
        }
    }

    fun getToken(): String? {
        val inMemoryToken = cachedToken
        if (inMemoryToken != null || isCachePrimed) {
            return inMemoryToken
        }

        synchronized(cachePrimeLock) {
            val refreshedInMemoryToken = cachedToken
            if (refreshedInMemoryToken != null || isCachePrimed) {
                return refreshedInMemoryToken
            }

            return loadTokenFromStoreBlocking()
        }
    }

    fun clearTokenAsync() {
        cachedToken = null
        isCachePrimed = true
        scope.launch {
            secureTokenStore.clearToken()
        }
    }

    private fun loadTokenFromStoreBlocking(): String? {
        return runCatching {
            runBlocking(ioDispatcher) {
                secureTokenStore.getToken()
            }
        }.onSuccess { token ->
            cachedToken = token
            isCachePrimed = true
        }.onFailure { throwable ->
            Timber.tag(TAG).e(throwable, "Failed to prime token cache from secure store")
        }.getOrNull()
    }

    companion object {
        private const val TAG = "AuthTokenCache"
    }
}
