package com.mediarr.app.core.model

enum class ServiceStatus {
    UNKNOWN,
    CHECKING,
    ONLINE,
    AUTH_ERROR,
    UNREACHABLE,
    UNCONFIGURED,
}

data class ServiceHealth(
    val service: ServiceType,
    val status: ServiceStatus = ServiceStatus.UNKNOWN,
    val latencyMs: Long? = null,
    val version: String? = null,
    val detail: String? = null,
    val checkedAtMs: Long = 0L,
)

data class TailscaleStatus(
    val isVpnActive: Boolean = false,
    val isTailscaleIpDetected: Boolean = false,
    val tailscaleIp: String? = null,
    val isTailscaleAppInstalled: Boolean = false,
) {
    val label: String
        get() = when {
            isTailscaleIpDetected && tailscaleIp != null -> "Tailscale Connected ($tailscaleIp)"
            isVpnActive -> "VPN Tunnel Active"
            else -> "Tailscale VPN Not Detected"
        }
}
