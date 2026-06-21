package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wifi_diagnostic_results")
data class WifiDiagnosticResult(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val isWifiConnected: Boolean,
    val ssid: String,
    val bssid: String,
    val signalStrength: Int,          // in dBm, e.g., -65
    val signalQuality: String,         // "Strong", "Medium", "Weak", "Unknown"
    val gatewayIp: String,
    val pingGatewayMs: Long,           // ms, -1 if unreachable
    val pingGoogleMs: Long,            // ms, -1 if unreachable
    val packetLossPercentage: Int,     // 0 to 100
    val status: String,                // "Healthy", "Weak Signal", "Offline", "High Latency"
    val suggestions: String            // Instructions for resolving issues
)
