package com.example.scanner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WifiScanner(private val context: Context) {

    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val _scanResults = MutableStateFlow<List<NearbyWifi>>(emptyList())
    val scanResults: StateFlow<List<NearbyWifi>> = _scanResults.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var isReceiverRegistered = false

    private val wifiScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val success = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
            Log.d("WifiScanner", "WiFi Scan finished: success=$success")
            updateResults()
            _isScanning.value = false
        }
    }

    fun isWifiEnabled(): Boolean {
        return wifiManager.isWifiEnabled
    }

    fun triggerScan(): Boolean {
        if (!isWifiEnabled()) {
            Log.w("WifiScanner", "WiFi is not enabled")
            return false
        }

        registerReceiver()
        _isScanning.value = true

        // Force an immediate update with existing cache first so user doesn't wait
        updateResults()

        val success = try {
            wifiManager.startScan()
        } catch (e: Exception) {
            Log.e("WifiScanner", "Failed to start scan: ${e.message}")
            false
        }

        if (!success) {
            // Scan failed (possibly due to system rate limiting), update with whatever we have
            Log.w("WifiScanner", "startScan() returned false. Rate limit active or permission issue.")
            updateResults()
            _isScanning.value = false
        }
        return success
    }

    fun stop() {
        unregisterReceiver()
    }

    private fun registerReceiver() {
        if (!isReceiverRegistered) {
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(wifiScanReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(wifiScanReceiver, filter)
            }
            isReceiverRegistered = true
            Log.d("WifiScanner", "Registered WiFi BroadcastReceiver")
        }
    }

    private fun unregisterReceiver() {
        if (isReceiverRegistered) {
            try {
                context.unregisterReceiver(wifiScanReceiver)
            } catch (e: Exception) {
                Log.e("WifiScanner", "Error unregistering scan receiver: ${e.message}")
            }
            isReceiverRegistered = false
            Log.d("WifiScanner", "Unregistered WiFi BroadcastReceiver")
        }
    }

    private fun updateResults() {
        try {
            // Read from hardware wifiManager scan results
            val results: List<ScanResult> = wifiManager.scanResults ?: emptyList()
            val mappedResults = results.map { result ->
                val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    result.wifiSsid?.toString() ?: result.SSID
                } else {
                    result.SSID
                } ?: ""

                // Ensure blank SSID has a standard label so it is clickable and visual
                val cleanSsid = if (ssid.trim().isEmpty()) "[Hidden Network]" else ssid

                NearbyWifi(
                    ssid = cleanSsid,
                    bssid = result.BSSID ?: "",
                    signalStrength = result.level,
                    frequency = result.frequency,
                    channel = getChannelFromFrequency(result.frequency),
                    securityType = getSecurityType(result.capabilities ?: "")
                )
            }.sortedByDescending { it.signalStrength }

            _scanResults.value = mappedResults
            Log.d("WifiScanner", "Successfully fetched scan results: count=${mappedResults.size}")
        } catch (e: SecurityException) {
            Log.e("WifiScanner", "Security exception fetching scan results: no permission")
        } catch (e: Exception) {
            Log.e("WifiScanner", "Error getting scan results: ${e.message}")
        }
    }

    private fun getChannelFromFrequency(frequency: Int): Int {
        return when {
            frequency in 2412..2484 -> (frequency - 2412) / 5 + 1
            frequency in 5160..5885 -> (frequency - 5160) / 5 + 32
            frequency in 5925..7125 -> (frequency - 5925) / 5 + 1
            else -> 0
        }
    }

    private fun getSecurityType(capabilities: String): String {
        return when {
            capabilities.contains("WPA3", ignoreCase = true) || capabilities.contains("SAE", ignoreCase = true) -> "WPA3"
            capabilities.contains("WPA2", ignoreCase = true) -> "WPA2"
            capabilities.contains("WPA", ignoreCase = true) -> "WPA"
            capabilities.contains("WEP", ignoreCase = true) -> "WEP"
            else -> "Open"
        }
    }
}
