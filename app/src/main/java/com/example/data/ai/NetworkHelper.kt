package com.example.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

data class NetworkStatus(
    val isConnected: Boolean,
    val isValidated: Boolean = true,
    val isVpnActive: Boolean = false,
    val transportLabelAr: String = ""
)

object NetworkHelper {

    fun checkStatus(context: Context): NetworkStatus {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkStatus(isConnected = true)
        val activeNetwork = cm.activeNetwork
            ?: return NetworkStatus(isConnected = false, isValidated = false, transportLabelAr = "غير متصل")
        val caps = cm.getNetworkCapabilities(activeNetwork)
            ?: return NetworkStatus(isConnected = false, isValidated = false, transportLabelAr = "غير متصل")

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val transport = when {
            isVpn -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "بيانات الهاتف"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "إيثرنت"
            else -> "شبكة أخرى"
        }

        return NetworkStatus(
            isConnected = hasInternet,
            isValidated = isValidated,
            isVpnActive = isVpn,
            transportLabelAr = transport
        )
    }
}
