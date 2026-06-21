package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

data class ProjectWithCount(
    @Embedded val project: SurveyProject,
    val scanCount: Int
)

@Dao
interface SurveyDao {
    // Projects CRUD
    @Query("SELECT p.*, COUNT(r.id) as scanCount FROM survey_projects p LEFT JOIN wifi_scan_records r ON p.id = r.projectId GROUP BY p.id ORDER BY p.createdAt DESC")
    fun getProjectsWithScanCount(): Flow<List<ProjectWithCount>>

    @Query("SELECT * FROM survey_projects WHERE id = :projectId")
    fun getProjectById(projectId: Int): Flow<SurveyProject?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: SurveyProject): Long

    @Update
    suspend fun updateProject(project: SurveyProject)

    @Delete
    suspend fun deleteProject(project: SurveyProject)

    // WiFi Scan Records CRUD
    @Query("SELECT * FROM wifi_scan_records WHERE projectId = :projectId ORDER BY timestamp DESC")
    fun getScanRecordsForProject(projectId: Int): Flow<List<WifiScanRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanRecord(record: WifiScanRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanRecords(records: List<WifiScanRecord>)

    @Query("DELETE FROM wifi_scan_records WHERE id = :scanRecordId")
    suspend fun deleteScanRecordById(scanRecordId: Int)

    @Query("DELETE FROM wifi_scan_records WHERE projectId = :projectId")
    suspend fun deleteScanRecordsForProject(projectId: Int)

    // WiFi Diagnostic Results
    @Query("SELECT * FROM wifi_diagnostic_results ORDER BY timestamp DESC")
    fun getAllDiagnosticResults(): Flow<List<WifiDiagnosticResult>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosticResult(result: WifiDiagnosticResult): Long

    @Query("DELETE FROM wifi_diagnostic_results WHERE id = :resultId")
    suspend fun deleteDiagnosticResultById(resultId: Int)

    @Query("DELETE FROM wifi_diagnostic_results")
    suspend fun clearAllDiagnosticResults()
}
