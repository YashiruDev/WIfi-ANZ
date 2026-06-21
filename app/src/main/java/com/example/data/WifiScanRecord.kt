package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "wifi_scan_records",
    foreignKeys = [
        ForeignKey(
            entity = SurveyProject::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class WifiScanRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val ssid: String,
    val bssid: String,
    val signalStrength: Int, // in dBm
    val frequency: Int,      // in MHz
    val channel: Int,
    val securityType: String,
    val latitude: Double?,
    val longitude: Double?,
    val timestamp: Long = System.currentTimeMillis()
)
