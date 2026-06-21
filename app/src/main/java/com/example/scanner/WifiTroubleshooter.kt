package com.example.scanner

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import com.example.data.WifiDiagnosticResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

data class WifiConnectionInfo(
    val isConnected: Boolean,
    val ssid: String,
    val bssid: String,
    val rssi: Int
)

data class PingResult(
    val latencyMs: Long,
    val lossPercentage: Int
)

class WifiTroubleshooter(private val context: Context) {

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    /**
     * Determines current active Wifi network stats.
     */
    fun getWifiConnectionInfo(): WifiConnectionInfo {
        try {
            val activeNetwork = connectivityManager.activeNetwork
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ?: false

            if (!isWifi) {
                return WifiConnectionInfo(
                    isConnected = false,
                    ssid = "Disconnected",
                    bssid = "N/A",
                    rssi = -127
                )
            }

            @Suppress("DEPRECATION")
            val wifiInfo = wifiManager.connectionInfo
            val rawSsid = wifiInfo?.ssid ?: ""
            val bssid = wifiInfo?.bssid ?: "N/A"
            val rssi = wifiInfo?.rssi ?: -127

            val cleanSsid = if (rawSsid.startsWith("\"") && rawSsid.endsWith("\"")) {
                rawSsid.substring(1, rawSsid.length - 1)
            } else {
                rawSsid
            }

            val finalSsid = if (cleanSsid == "<unknown ssid>" || cleanSsid.isBlank()) {
                "Connected WiFi (Location/GPS disabled or Hidden Ssid)"
            } else {
                cleanSsid
            }

            return WifiConnectionInfo(
                isConnected = true,
                ssid = finalSsid,
                bssid = if (bssid.isBlank()) "Unknown BSSID" else bssid,
                rssi = rssi
            )

        } catch (e: Exception) {
            Log.e("WifiTroubleshooter", "Error checking wifi connection info: ${e.message}")
            return WifiConnectionInfo(
                isConnected = false,
                ssid = "Error checking link state",
                bssid = "N/A",
                rssi = -127
            )
        }
    }

    /**
     * Extracts DHCP IP gateway of current router.
     */
    fun getGatewayIpAddress(): String {
        return try {
            val dhcpInfo = wifiManager.dhcpInfo
            val gatewayIpInt = dhcpInfo?.gateway ?: 0
            if (gatewayIpInt != 0) {
                String.format(
                    Locale.US,
                    "%d.%d.%d.%d",
                    gatewayIpInt and 0xff,
                    (gatewayIpInt shr 8) and 0xff,
                    (gatewayIpInt shr 16) and 0xff,
                    (gatewayIpInt shr 24) and 0xff
                )
            } else {
                "192.168.1.1"
            }
        } catch (e: Exception) {
            "192.168.1.1"
        }
    }

    /**
     * Executes real latency scan (tries native ping first, falls back to Socket probe if ping is security blocked).
     */
    suspend fun pingHost(host: String): PingResult = withContext(Dispatchers.IO) {
        val pingCount = 3
        var successCount = 0
        val latencyList = mutableListOf<Long>()

        for (i in 1..pingCount) {
            var sampleLatency = -1L
            val testStartTime = System.currentTimeMillis()

            // Try native ping execute
            try {
                // -c 1 = 1 packet, -W 2 = 2s timeout
                val process = Runtime.getRuntime().exec("ping -c 1 -W 2 $host")
                val exitCode = process.waitFor()
                if (exitCode == 0) {
                    sampleLatency = System.currentTimeMillis() - testStartTime
                }
            } catch (e: Exception) {
                // Proceed to socket fallback
            }

            if (sampleLatency == -1L) {
                // TCP Socket Handshake Probe Fallback
                try {
                    val socket = Socket()
                    val port = if (host == "google.com") 443 else 53 // 443 for web, 53 (DNS) for router
                    val socketStartTime = System.currentTimeMillis()
                    socket.connect(InetSocketAddress(host, port), 1500)
                    socket.close()
                    sampleLatency = System.currentTimeMillis() - socketStartTime
                } catch (e: java.net.ConnectException) {
                    // TCP Connect Refusal indicates host is active and responded (valid RTT measuring link speed!).
                    sampleLatency = System.currentTimeMillis() - testStartTime
                } catch (e: Exception) {
                    sampleLatency = -1L
                }
            }

            if (sampleLatency != -1L) {
                successCount++
                latencyList.add(sampleLatency)
            }

            delay(100) // 100ms pause between probes
        }

        val finalAvg = if (latencyList.isNotEmpty()) latencyList.average().toLong() else -1L
        val lossPct = ((pingCount - successCount) * 100) / pingCount

        PingResult(
            latencyMs = finalAvg,
            lossPercentage = lossPct
        )
    }

    /**
     * Conducts entire diagnosis workflow and generates diagnostic metrics record.
     */
    suspend fun runDiagnosticScan(): WifiDiagnosticResult {
        val connection = getWifiConnectionInfo()
        val gateway = getGatewayIpAddress()

        if (!connection.isConnected) {
            return WifiDiagnosticResult(
                isWifiConnected = false,
                ssid = "None",
                bssid = "N/A",
                signalStrength = -127,
                signalQuality = "Disconnected",
                gatewayIp = "N/A",
                pingGatewayMs = -1,
                pingGoogleMs = -1,
                packetLossPercentage = 100,
                status = "Offline State",
                suggestions = "• Ensure your Wi-Fi transceiver is turned ON in system quick settings.\n" +
                        "• Connect to your preferred local wireless network in standard settings.\n" +
                        "• Verify you are within functional distance of your wireless access point."
            )
        }

        val rssi = connection.rssi
        val quality = when {
            rssi >= -50 -> "Strong"
            rssi in -70..-51 -> "Medium"
            else -> "Weak"
        }

        // Conduct ping tests
        val pingGateway = pingHost(gateway)
        val pingGoogle = pingHost("google.com")

        // Problem Detection Engine Logic
        val status: String
        val suggestions = mutableListOf<String>()

        val isOffline = pingGoogle.latencyMs == -1L && pingGateway.latencyMs == -1L
        val hasInternetLoss = pingGoogle.latencyMs == -1L && pingGateway.latencyMs != -1L

        if (isOffline) {
            status = "Offline State"
            suggestions.add("• Router is active but internet link is fully offline. Restart router or check your WAN fiber/coax link.")
            suggestions.add("• Contact your Internet Service Provider (ISP) to verify service outage status.")
        } else if (hasInternetLoss) {
            status = "No Internet Connection"
            suggestions.add("• Connected to Local-only Wi-Fi. No WAN gateway access detected.")
            suggestions.add("• Please log into captive portals/splash pages if required.")
            suggestions.add("• Confirm physical router DSL/WAN wire link is functional.")
        } else if (rssi < -70) {
            status = "Weak Wireless Signal"
            suggestions.add("• Signal strength is dangerously low ($rssi dBm). Reduce physical obstructions.")
            suggestions.add("• Relocate closer to access point router or utilize 2.4 GHz spectrum band which penetrates walls better than 5 GHz.")
            suggestions.add("• Deploy WiFi extenders or mesh access node nodes in signal shadow areas.")
        } else if (pingGoogle.latencyMs > 200 || pingGateway.latencyMs > 200) {
            status = "High Network Latency"
            suggestions.add("• Intermittent latency spikes detected (${pingGoogle.latencyMs}ms). Stop active network-hogging processes (torrents, video streams, cloud sync).")
            suggestions.add("• Scan and switch to non-overlapping regional WiFi channels (e.g. 1, 6 or 11 on 2.4GHz) to minimize co-channel environment noise.")
            suggestions.add("• Update your router's wireless firmware to solve queue management bufferbloat.")
        } else if (pingGoogle.lossPercentage > 0 || pingGateway.lossPercentage > 0) {
            status = "Packet Loss Warning"
            suggestions.add("• Detected active packet loss (${pingGoogle.lossPercentage}%). Check for heavy microwave, baby monitor, or Bluetooth interference.")
            suggestions.add("• Clean network interfaces or toggle airplane mode to refresh internal device DHCP lease configuration state.")
        } else {
            status = "Healthy Connection"
            suggestions.add("• Wireless interface state is fully optimized.")
            suggestions.add("• Strong signal, excellent ping times, and zero packet loss detected.")
        }

        return WifiDiagnosticResult(
            isWifiConnected = true,
            ssid = connection.ssid,
            bssid = connection.bssid,
            signalStrength = rssi,
            signalQuality = quality,
            gatewayIp = gateway,
            pingGatewayMs = pingGateway.latencyMs,
            pingGoogleMs = pingGoogle.latencyMs,
            packetLossPercentage = maxOf(pingGateway.lossPercentage, pingGoogle.lossPercentage),
            status = status,
            suggestions = suggestions.joinToString("\n")
        )
    }
}
