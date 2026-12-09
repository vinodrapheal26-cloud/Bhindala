package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Tracks real-time internet reachability and active local Wi-Fi / Hotspot IPv4 addresses.
 * Uses only normal install-time permissions (ACCESS_NETWORK_STATE / ACCESS_WIFI_STATE).
 */
class NetworkMonitor(context: Context) {

    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _localIpAddress = MutableStateFlow(findBestLocalIpv4())
    val localIpAddress: StateFlow<String> = _localIpAddress.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshState()
        }

        override fun onLost(network: Network) {
            refreshState()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshState()
        }
    }

    fun start() {
        refreshState()
        if (!registered) {
            runCatching {
                cm?.registerDefaultNetworkCallback(callback)
                registered = true
            }
        }
    }

    fun stop() {
        if (registered) {
            runCatching { cm?.unregisterNetworkCallback(callback) }
            registered = false
        }
    }

    fun refreshState() {
        _isOnline.value = checkCurrentlyOnline()
        _localIpAddress.value = findBestLocalIpv4()
    }

    fun checkCurrentlyOnline(): Boolean {
        return runCatching {
            val active = cm?.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    companion object {
        fun isOnlineNow(context: Context): Boolean {
            return runCatching {
                val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return@runCatching false
                val active = cm.activeNetwork ?: return@runCatching false
                val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }.getOrDefault(true)
        }

        /**
         * Returns the device's active local Wi-Fi or Hotspot IPv4 address (e.g., 192.168.43.1 or 192.168.1.12).
         * Works even with zero internet (local router or Android Mobile Hotspot).
         */
        fun findBestLocalIpv4(): String {
            return runCatching {
                val candidates = mutableListOf<Pair<Int, String>>()
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return ""
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val name = iface.name.orEmpty().lowercase()
                    val priority = when {
                        name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan") -> 1
                        name.startsWith("eth") || name.startsWith("rndis") -> 2
                        else -> 3
                    }
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            val ip = addr.hostAddress.orEmpty()
                            if (ip.isNotBlank() && !ip.startsWith("127.")) {
                                candidates.add(priority to ip)
                            }
                        }
                    }
                }
                candidates.minByOrNull { it.first }?.second.orEmpty()
            }.getOrDefault("")
        }

        /**
         * Collects all active IPv4 broadcast addresses across Wi-Fi / Hotspot interfaces.
         */
        fun findBroadcastAddresses(): List<InetAddress> {
            val result = linkedSetOf<InetAddress>()
            runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    for (ifaceAddr in iface.interfaceAddresses) {
                        val bcast = ifaceAddr.broadcast
                        if (bcast is Inet4Address) {
                            result.add(bcast)
                        }
                    }
                }
            }
            runCatching {
                result.add(InetAddress.getByName("255.255.255.255"))
            }
            return result.toList()
        }
    }
}
