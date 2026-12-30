package com.example.diagnostics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import com.example.domain.model.NetworkSnapshot
import com.example.domain.model.TransportType
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

/**
 * Reads live network state strictly from official Android APIs (API 24–37+).
 */
class NetworkInfoProvider(private val context: Context) {

    fun captureSnapshot(
        publicIpConsentGranted: Boolean = false,
        knownPublicIp: String? = null,
    ): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val isConnected = caps != null
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isVpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val isMetered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

        val transportType = when {
            caps == null -> TransportType.NONE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> TransportType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> TransportType.ETHERNET
            else -> TransportType.OTHER
        }

        val dnsServers = linkProps?.dnsServers?.mapNotNull { it.hostAddress }?.distinct() ?: emptyList()

        val linkAddresses = linkProps?.linkAddresses?.mapNotNull { it.address } ?: emptyList()
        var localIpv4 = linkAddresses.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress
        var localIpv6 = linkAddresses.firstOrNull { it is Inet6Address && !it.isLoopbackAddress && !it.isLinkLocalAddress }?.hostAddress
            ?: linkAddresses.firstOrNull { it is Inet6Address && !it.isLoopbackAddress }?.hostAddress

        if (localIpv4 == null || localIpv6 == null) {
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces != null && interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr.isLoopbackAddress) continue
                        if (localIpv4 == null && addr is Inet4Address) localIpv4 = addr.hostAddress
                        if (localIpv6 == null && addr is Inet6Address && !addr.isLinkLocalAddress) {
                            localIpv6 = addr.hostAddress
                        }
                    }
                }
            }
        }

        val ifaceName = linkProps?.interfaceName
        val linkMtu: Int? = readInterfaceMtu(linkProps, ifaceName)

        val privateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.isPrivateDnsActive == true
        } else {
            false
        }
        val privateDnsServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.privateDnsServerName
        } else {
            null
        }

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val carrierName = runCatching {
            tm?.networkOperatorName?.takeIf { it.isNotBlank() }
                ?: tm?.simOperatorName?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val mccMnc = runCatching {
            tm?.networkOperator?.takeIf { it.length >= 5 }
                ?: tm?.simOperator?.takeIf { it.length >= 5 }
        }.getOrNull()

        return NetworkSnapshot(
            timestampMs = System.currentTimeMillis(),
            isConnected = isConnected,
            hasInternetCapability = hasInternet,
            isValidated = isValidated,
            transportType = transportType,
            localIpv4 = localIpv4,
            localIpv6 = localIpv6,
            publicIp = if (publicIpConsentGranted) knownPublicIp else null,
            publicIpConsentGranted = publicIpConsentGranted,
            activeDnsServers = dnsServers,
            isVpnActive = isVpnActive,
            isMetered = isMetered,
            carrierName = carrierName,
            simOperatorMccMnc = mccMnc,
            interfaceName = ifaceName,
            linkMtu = linkMtu,
            downstreamBandwidthKbps = caps?.linkDownstreamBandwidthKbps?.takeIf { it > 0 },
            upstreamBandwidthKbps = caps?.linkUpstreamBandwidthKbps?.takeIf { it > 0 },
            privateDnsActive = privateDnsActive,
            privateDnsServer = privateDnsServer,
            isDemo = false,
        )
    }

    private fun readInterfaceMtu(linkProps: android.net.LinkProperties?, ifaceName: String?): Int? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fromLink = linkProps?.mtu ?: 0
            if (fromLink > 0) return fromLink
        }
        if (!ifaceName.isNullOrBlank()) {
            val fromIface = runCatching {
                NetworkInterface.getByName(ifaceName)?.mtu
            }.getOrNull()
            if (fromIface != null && fromIface > 0) return fromIface
        }
        return null
    }
}
