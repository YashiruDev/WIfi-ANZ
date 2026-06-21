package com.example.scanner

data class NearbyWifi(
    val ssid: String,
    val bssid: String,
    val signalStrength: Int, // dBm
    val frequency: Int,      // MHz
    val channel: Int,
    val securityType: String,
    val isSelected: Boolean = false
)
