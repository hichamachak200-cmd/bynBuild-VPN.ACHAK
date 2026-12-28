package com.achak.vpn.vpn

import android.os.ParcelFileDescriptor

/**
 * Abstraction over the real tunnel engine (Xray / V2Ray core or another
 * tun-to-proxy engine). The service only reports CONNECTED after start() succeeds.
 */
interface TunnelEngine {
    val isAvailable: Boolean
    fun start(tun: ParcelFileDescriptor): Result<Unit>
    fun stop()
}

/** Used until a real engine is bundled. Never reports success. */
object NoEngine : TunnelEngine {
    override val isAvailable: Boolean = false

    override fun start(tun: ParcelFileDescriptor): Result<Unit> =
        Result.failure(IllegalStateException(AchakVpnService.REASON_ENGINE_MISSING))

    override fun stop() = Unit
}
