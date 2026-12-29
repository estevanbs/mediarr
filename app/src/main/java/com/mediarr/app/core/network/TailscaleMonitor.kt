package com.mediarr.app.core.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mediarr.app.core.model.TailscaleStatus
import java.net.Inet4Address
import java.net.NetworkInterface

class TailscaleMonitor(private val context: Context) {

    fun checkStatus(): TailscaleStatus {
        val isVpnActive = isVpnTransportActive()
        val tailscaleIp = findTailscaleIpv4()
        val appInstalled = isTailscaleInstalled()
        return TailscaleStatus(
            isVpnActive = isVpnActive || tailscaleIp != null,
            isTailscaleIpDetected = tailscaleIp != null,
            tailscaleIp = tailscaleIp,
            isTailscaleAppInstalled = appInstalled,
        )
    }

    fun buildOpenTailscaleIntent(): Intent? {
        return context.packageManager.getLaunchIntentForPackage(TAILSCALE_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun isVpnTransportActive(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork
            val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                return true
            }
            @Suppress("DEPRECATION")
            cm.allNetworks.any { network ->
                cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Tailscale assigns IPv4 addresses from the RFC 6598 CGNAT range 100.64.0.0/10
     * (100.64.0.0 - 100.127.255.255).
     */
    private fun findTailscaleIpv4(): String? {
        findTailscaleIpv4ViaConnectivityManager()?.let { return it }
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in interfaces.toList()) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.toList()) {
                    val ip = extractTailscaleIpv4(addr)
                    if (ip != null) return ip
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun findTailscaleIpv4ViaConnectivityManager(): String? {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return null
            @Suppress("DEPRECATION")
            val networks = buildList {
                cm.activeNetwork?.let(::add)
                addAll(cm.allNetworks)
            }.distinct()
            for (network in networks) {
                val lp = cm.getLinkProperties(network) ?: continue
                for (linkAddr in lp.linkAddresses) {
                    val ip = extractTailscaleIpv4(linkAddr.address)
                    if (ip != null) return ip
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTailscaleIpv4(addr: java.net.InetAddress?): String? {
        if (addr !is Inet4Address || addr.isLoopbackAddress) return null
        val bytes = addr.address
        val first = bytes[0].toInt() and 0xFF
        val second = bytes[1].toInt() and 0xFF
        return if (first == 100 && second in 64..127) addr.hostAddress else null
    }

    private fun isTailscaleInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(TAILSCALE_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val TAILSCALE_PACKAGE = "com.tailscale.ipn"
    }
}
