package com.if3210.nimons360.ui.common

/**
 * Implement in screens that should reload fresh data after connectivity is restored.
 */
interface ReconnectAware {
    fun onReconnected()
}

