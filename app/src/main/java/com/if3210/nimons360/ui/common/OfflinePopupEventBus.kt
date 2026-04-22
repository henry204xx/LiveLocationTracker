package com.if3210.nimons360.ui.common

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

@Singleton
class OfflinePopupEventBus @Inject constructor() {

    private val _showRequests = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val showRequests: SharedFlow<Unit> = _showRequests.asSharedFlow()

    fun requestShow() {
        _showRequests.tryEmit(Unit)
    }
}

