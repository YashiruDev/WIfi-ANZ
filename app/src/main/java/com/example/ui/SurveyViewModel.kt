package com.example.ui

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.location.LocationTracker
import com.example.scanner.NearbyWifi
import com.example.scanner.WifiScanner
import com.example.scanner.WifiTroubleshooter
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class SurveyViewModel(
    private val repository: SurveyRepository,
    private val wifiScanner: WifiScanner,
    private val locationTracker: LocationTracker,
    private val wifiTroubleshooter: WifiTroubleshooter
) : ViewModel() {

    // Projects list with calculated scan counts
    val projects: StateFlow<List<ProjectWithCount>> = repository.projectsWithScanCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Scanning status and results
    val isScanning: StateFlow<Boolean> = wifiScanner.isScanning

    private val _selectedBssids = MutableStateFlow<Set<String>>(emptySet())
    val selectedBssids: StateFlow<Set<String>> = _selectedBssids.asStateFlow()

    // Scanned Wifi mapped with its selection state
    val scannedWifiList: StateFlow<List<NearbyWifi>> = combine(
        wifiScanner.scanResults,
        _selectedBssids
    ) { results, selected ->
        results.map { item ->
            item.copy(isSelected = selected.contains(item.bssid))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Current targeted/active survey project for saving or viewing detail
    private val _currentProjectId = MutableStateFlow<Int?>(null)
    val currentProjectId: StateFlow<Int?> = _currentProjectId.asStateFlow()

    val currentProject: StateFlow<SurveyProject?> = _currentProjectId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.getProjectById(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val currentProjectScans: StateFlow<List<WifiScanRecord>> = _currentProjectId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getScanRecordsForProject(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Wifi troubleshooting and diagnostics states
    val diagnosticResults: StateFlow<List<WifiDiagnosticResult>> = repository.allDiagnosticResults
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isDiagnosing = MutableStateFlow(false)
    val isDiagnosing: StateFlow<Boolean> = _isDiagnosing.asStateFlow()

    private val _currentDiagnosticRun = MutableStateFlow<WifiDiagnosticResult?>(null)
    val currentDiagnosticRun: StateFlow<WifiDiagnosticResult?> = _currentDiagnosticRun.asStateFlow()

    private val speedTestExecutor = com.example.scanner.SpeedTestExecutor()
    val speedTestState: StateFlow<com.example.scanner.SpeedTestState> = speedTestExecutor.state

    fun runSpeedTest() {
        viewModelScope.launch {
            speedTestExecutor.runSpeedTest()
        }
    }

    fun resetSpeedTest() {
        speedTestExecutor.reset()
    }

    fun runTroubleshootingDiagnostic() {
        viewModelScope.launch {
            _isDiagnosing.value = true
            _uiEventMessage.emit("Deploying low-latency ping probes and network analyzers...")
            try {
                val result = wifiTroubleshooter.runDiagnosticScan()
                _currentDiagnosticRun.value = result
                
                // Save report to local Room DB
                repository.insertDiagnosticResult(result)
                _uiEventMessage.emit("Diagnostic Sweep Completed: ${result.status}")
            } catch (e: Exception) {
                Log.e("SurveyViewModel", "Error executing analyzer: ${e.message}")
                _uiEventMessage.emit("Diagnostic runtime error: ${e.localizedMessage}")
            } finally {
                _isDiagnosing.value = false
            }
        }
    }

    fun clearDiagnosticState() {
        _currentDiagnosticRun.value = null
    }

    fun deleteDiagnosticResult(resultId: Int) {
        viewModelScope.launch {
            repository.deleteDiagnosticResultById(resultId)
            _uiEventMessage.emit("Diagnostic report deleted.")
        }
    }

    fun clearAllDiagnosticLogs() {
        viewModelScope.launch {
            repository.clearAllDiagnosticResults()
            _uiEventMessage.emit("All troubleshooting history logs deleted.")
        }
    }

    // Status of GPS tracking and database insertions
    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    // Error and success event flags for UI notifications
    private val _uiEventMessage = MutableSharedFlow<String>()
    val uiEventMessage: SharedFlow<String> = _uiEventMessage.asSharedFlow()

    init {
        Log.d("SurveyViewModel", "Initialized SurveyViewModel")
    }

    // Projects Management
    fun createProject(name: String, description: String) {
        viewModelScope.launch {
            if (name.isBlank()) {
                _uiEventMessage.emit("Project name cannot be empty")
                return@launch
            }
            val project = SurveyProject(name = name.trim(), description = description.trim())
            repository.insertProject(project)
            _uiEventMessage.emit("Project '$name' created successfully")
        }
    }

    fun updateProject(id: Int, name: String, description: String) {
        viewModelScope.launch {
            if (name.isBlank()) {
                _uiEventMessage.emit("Project name cannot be empty")
                return@launch
            }
            val project = SurveyProject(id = id, name = name.trim(), description = description.trim())
            repository.updateProject(project)
            _uiEventMessage.emit("Project updated successfully")
        }
    }

    fun deleteProject(project: SurveyProject) {
        viewModelScope.launch {
            repository.deleteProject(project)
            if (_currentProjectId.value == project.id) {
                _currentProjectId.value = null
            }
            _uiEventMessage.emit("Project '${project.name}' and all saved scans deleted")
        }
    }

    fun selectProject(projectId: Int?) {
        _currentProjectId.value = projectId
    }

    // WiFi Scanner Interaction
    fun toggleWifiSelection(bssid: String) {
        val current = _selectedBssids.value
        _selectedBssids.value = if (current.contains(bssid)) {
            current - bssid
        } else {
            current + bssid
        }
    }

    fun selectAllWifi() {
        val allBssids = wifiScanner.scanResults.value.map { it.bssid }.toSet()
        _selectedBssids.value = allBssids
    }

    fun clearWifiSelection() {
        _selectedBssids.value = emptySet()
    }

    fun isWifiEnabled(): Boolean {
        return wifiScanner.isWifiEnabled()
    }

    fun triggerWifiScan() {
        if (!isWifiEnabled()) {
            viewModelScope.launch {
                _uiEventMessage.emit("Please enable WiFi in system settings")
            }
            return
        }
        val success = wifiScanner.triggerScan()
        if (!success) {
            viewModelScope.launch {
                _uiEventMessage.emit("WiFi Scan started, waiting for hardware updates...")
            }
        }
    }

    // Saving and GPS Tagging
    fun saveSelectedScans(projectId: Int, onComplete: () -> Unit) {
        val selected = scannedWifiList.value.filter { it.isSelected }
        if (selected.isEmpty()) {
            viewModelScope.launch {
                _uiEventMessage.emit("Please select at least one network to save")
            }
            return
        }

        viewModelScope.launch {
            _isSaving.value = true
            _uiEventMessage.emit("Retrieving GPS coordinates...")
            
            // Capture real GPS location at scan time
            val location: Location? = locationTracker.getCurrentLocation()
            
            val lat = location?.latitude
            val lon = location?.longitude

            if (location != null) {
                _uiEventMessage.emit("GPS tagging successful: accuracy ${location.accuracy}m")
            } else {
                _uiEventMessage.emit("Unable to fix GPS. Saving scan without GPS tags...")
            }

            val records = selected.map { nearby ->
                WifiScanRecord(
                    projectId = projectId,
                    ssid = nearby.ssid,
                    bssid = nearby.bssid,
                    signalStrength = nearby.signalStrength,
                    frequency = nearby.frequency,
                    channel = nearby.channel,
                    securityType = nearby.securityType,
                    latitude = lat,
                    longitude = lon
                )
            }

            repository.insertScanRecords(records)
            clearWifiSelection()
            _isSaving.value = false
            _uiEventMessage.emit("Saved ${records.size} WiFi scans permanently")
            onComplete()
        }
    }

    // Detail View Actions
    fun deleteScanRecord(recordId: Int) {
        viewModelScope.launch {
            repository.deleteScanRecordById(recordId)
            _uiEventMessage.emit("Scan record deleted")
        }
    }

    override fun onCleared() {
        super.onCleared()
        wifiScanner.stop()
    }

    // VM Factory matching standard Android structures
    class Factory(
        private val context: Context
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SurveyViewModel::class.java)) {
                val db = AppDatabase.getDatabase(context)
                val repository = SurveyRepository(db.surveyDao())
                val wifiScanner = WifiScanner(context)
                val locationTracker = LocationTracker(context)
                val wifiTroubleshooter = WifiTroubleshooter(context)
                @Suppress("UNCHECKED_CAST")
                return SurveyViewModel(repository, wifiScanner, locationTracker, wifiTroubleshooter) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
