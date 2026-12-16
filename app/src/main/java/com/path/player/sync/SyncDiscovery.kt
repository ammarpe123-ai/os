package com.path.player.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import java.io.Closeable

/**
 * Local-network discovery for the sync host using Android NSD (mDNS/DNS-SD).
 *
 * Only the service name and port are advertised on the LAN; no pairing secret or content is ever
 * broadcast. Resolution yields the host address/port that [LocalSyncClient] connects to, after which
 * the encrypted handshake takes over.
 */
class SyncDiscovery(
    context: Context,
    private val serviceResolved: (NsdServiceInfo) -> Unit,
    private val discoveryError: (String) -> Unit = {}
) : Closeable {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun register(port: Int, deviceName: String) {
        unregister()
        val info = NsdServiceInfo().apply {
            serviceName = deviceName.take(40)
            serviceType = SERVICE_TYPE
            this.port = port
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                discoveryError("ثبت سرویس همگام‌سازی در شبکه ناموفق بود ($errorCode).")
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    fun discover() {
        stopDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType == SERVICE_TYPE) {
                    runCatching {
                        nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                                discoveryError("شناسایی میزبان همگام‌سازی ناموفق بود ($errorCode).")
                            }
                            override fun onServiceResolved(info: NsdServiceInfo) = serviceResolved(info)
                        })
                    }
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryError("جست‌وجوی شبکهٔ محلی ناموفق بود ($errorCode).")
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discoveryListener = listener
        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun unregister() {
        registrationListener?.let { runCatching { nsdManager.unregisterService(it) } }
        registrationListener = null
    }

    private fun stopDiscovery() {
        discoveryListener?.let { runCatching { nsdManager.stopServiceDiscovery(it) } }
        discoveryListener = null
    }

    override fun close() {
        stopDiscovery()
        unregister()
    }

    companion object {
        const val SERVICE_TYPE = "_osplayer._tcp."
    }
}
