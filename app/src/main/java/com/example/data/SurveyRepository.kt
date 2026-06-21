package com.example.data

import kotlinx.coroutines.flow.Flow

class SurveyRepository(private val surveyDao: SurveyDao) {
    val projectsWithScanCount: Flow<List<ProjectWithCount>> = surveyDao.getProjectsWithScanCount()

    fun getProjectById(projectId: Int): Flow<SurveyProject?> {
        return surveyDao.getProjectById(projectId)
    }

    suspend fun insertProject(project: SurveyProject): Long {
        return surveyDao.insertProject(project)
    }

    suspend fun updateProject(project: SurveyProject) {
        surveyDao.updateProject(project)
    }

    suspend fun deleteProject(project: SurveyProject) {
        surveyDao.deleteProject(project)
    }

    fun getScanRecordsForProject(projectId: Int): Flow<List<WifiScanRecord>> {
        return surveyDao.getScanRecordsForProject(projectId)
    }

    suspend fun insertScanRecord(record: WifiScanRecord): Long {
        return surveyDao.insertScanRecord(record)
    }

    suspend fun insertScanRecords(records: List<WifiScanRecord>) {
        surveyDao.insertScanRecords(records)
    }

    suspend fun deleteScanRecordById(scanRecordId: Int) {
        surveyDao.deleteScanRecordById(scanRecordId)
    }

    suspend fun deleteScanRecordsForProject(projectId: Int) {
        surveyDao.deleteScanRecordsForProject(projectId)
    }

    val allDiagnosticResults: Flow<List<WifiDiagnosticResult>> = surveyDao.getAllDiagnosticResults()

    suspend fun insertDiagnosticResult(result: WifiDiagnosticResult): Long {
        return surveyDao.insertDiagnosticResult(result)
    }

    suspend fun deleteDiagnosticResultById(resultId: Int) {
        surveyDao.deleteDiagnosticResultById(resultId)
    }

    suspend fun clearAllDiagnosticResults() {
        surveyDao.clearAllDiagnosticResults()
    }
}
