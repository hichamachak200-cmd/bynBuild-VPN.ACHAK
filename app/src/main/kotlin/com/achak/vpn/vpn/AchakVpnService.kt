package com.achak.vpn.vpn

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import com.achak.vpn.R

class AchakVpnService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private val engine: TunnelEngine = NoEngine

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                stopSelf()
            }
            else -> startTunnel()
        }
        return START_NOT_STICKY
    }

    private fun startTunnel() {
        if (tun != null) return
        VpnState.set(VpnStatus.Connecting)

        if (!engine.isAvailable) {
            // No engine means no traffic forwarding. Do not establish a TUN
            // interface, because that would black-hole all device traffic.
            VpnState.set(VpnStatus.Error(REASON_ENGINE_MISSING))
            stopSelf()
            return
        }

        try {
            val pfd = Builder()
                .setSession(getString(R.string.app_name))
                .setMtu(MTU)
                .addAddress(TUN_ADDRESS, 32)
                .addRoute("0.0.0.0", 0)
                .addDnsServer(TUN_DNS)
                .establish()
                ?: throw IllegalStateException("establish_failed")

            val result = engine.start(pfd)
            if (result.isFailure) {
                pfd.close()
                throw result.exceptionOrNull() ?: IllegalStateException("engine_failed")
            }

            tun = pfd
            VpnState.set(VpnStatus.Connected)
        } catch (e: Exception) {
            stopTunnel()
            VpnState.set(VpnStatus.Error(e.message ?: REASON_ENGINE_FAILED))
            stopSelf()
        }
    }

    private fun stopTunnel() {
        engine.stop()
        tun?.close()
        tun = null
        VpnState.set(VpnStatus.Disconnected)
    }

    override fun onRevoke() {
        stopTunnel()
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.achak.vpn.action.START"
        const val ACTION_STOP = "com.achak.vpn.action.STOP"
        const val REASON_ENGINE_MISSING = "engine_missing"
        const val REASON_ENGINE_FAILED = "engine_failed"
        private const val MTU = 1500
        private const val TUN_ADDRESS = "10.8.0.2"
        private const val TUN_DNS = "10.8.0.1"
    }
}
