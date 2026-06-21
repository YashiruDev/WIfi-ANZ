package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ProjectWithCount
import com.example.data.SurveyProject
import com.example.data.WifiScanRecord
import com.example.scanner.NearbyWifi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import android.os.Bundle
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.BitmapDescriptorFactory

// Screen representations for State-Based backstack
sealed class Screen {
    object Dashboard : Screen()
    object Scanner : Screen()
    data class ProjectDetail(val projectId: Int) : Screen()
    object Troubleshooter : Screen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyApp(viewModel: SurveyViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Safe backstack management
    val backstack = remember { mutableStateListOf<Screen>(Screen.Dashboard) }
    val currentScreen = backstack.lastOrNull() ?: Screen.Dashboard

    // Permission tracking state
    var permissionsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fine = results[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarse = results[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        permissionsGranted = fine || coarse
        if (permissionsGranted) {
            scope.launch {
                snackbarHostState.showSnackbar("Permissions granted. WiFi scanning enabled.")
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Location permissions are required to scan WiFi and tag surveys.")
            }
        }
    }

    // Helper functions for navigation
    fun navigateTo(screen: Screen) {
        backstack.add(screen)
    }

    fun navigateBack() {
        if (backstack.size > 1) {
            backstack.removeAt(backstack.lastIndex)
        }
    }

    // Handle Android system back presses
    BackHandler(enabled = backstack.size > 1) {
        navigateBack()
    }

    // Capture ViewModel event messages
    LaunchedEffect(key1 = true) {
        viewModel.uiEventMessage.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (currentScreen) {
                            is Screen.Dashboard -> "WiFi Survey Projects"
                            is Screen.Scanner -> "Real-time Router Scanner"
                            is Screen.ProjectDetail -> "Survey Details"
                            is Screen.Troubleshooter -> "Network Diagnostics"
                        },
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif
                    )
                },
                navigationIcon = {
                    if (backstack.size > 1) {
                        IconButton(
                            onClick = { navigateBack() },
                            modifier = Modifier.testTag("back_button")
                        ) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = "WiFi icon",
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (currentScreen) {
                is Screen.Dashboard -> {
                    DashboardScreen(
                        viewModel = viewModel,
                        onProjectClick = { projectId ->
                            viewModel.selectProject(projectId)
                            navigateTo(Screen.ProjectDetail(projectId))
                        },
                        onNavigateToScanner = {
                            if (!permissionsGranted) {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                            navigateTo(Screen.Scanner)
                        },
                        onNavigateToTroubleshooter = {
                            navigateTo(Screen.Troubleshooter)
                        }
                    )
                }
                is Screen.Scanner -> {
                    ScannerScreen(
                        viewModel = viewModel,
                        permissionsGranted = permissionsGranted,
                        onRequestPermissions = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        onSaveComplete = {
                            navigateBack()
                        }
                    )
                }
                is Screen.ProjectDetail -> {
                    ProjectDetailScreen(
                        viewModel = viewModel,
                        projectId = (currentScreen as Screen.ProjectDetail).projectId,
                        onScanShortcut = {
                            if (!permissionsGranted) {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                            navigateTo(Screen.Scanner)
                        }
                    )
                }
                is Screen.Troubleshooter -> {
                    TroubleshooterScreen(
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(
    viewModel: SurveyViewModel,
    onProjectClick: (Int) -> Unit,
    onNavigateToScanner: () -> Unit,
    onNavigateToTroubleshooter: () -> Unit
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (projects.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Survey Projects",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Create a project to store WiFi scan survey data tagged with real GPS location coordinates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_first_project_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Project")
                    }
                    Button(
                        onClick = onNavigateToTroubleshooter,
                        modifier = Modifier.testTag("open_troubleshooter_empty_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Diagnostics")
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header instruction bar
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tap a project to view its survey mapping list, or scan real wireless access points.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // WiFi Troubleshooting & Diagnostics Launcher Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable { onNavigateToTroubleshooter() }
                        .testTag("launch_troubleshooting_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NetworkCheck,
                                contentDescription = "Troubleshooting tool",
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WiFi Troubleshooting Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Run real-time ping tests, check signal quality, trace latency spikes, and detect packet loss problems.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Projects (${projects.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = onNavigateToScanner,
                        modifier = Modifier.testTag("scanner_shortcut_button")
                    ) {
                        Icon(Icons.Filled.WifiFind, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open Scanner")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(projects, key = { it.project.id }) { projectWithCount ->
                        ProjectItemRow(
                            projectWithCount = projectWithCount,
                            onClick = { onProjectClick(projectWithCount.project.id) },
                            onDelete = { viewModel.deleteProject(projectWithCount.project) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }

            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("create_project_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Project")
            }
        }
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc ->
                viewModel.createProject(name, desc)
                showCreateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectItemRow(
    projectWithCount: ProjectWithCount,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_item_card_${projectWithCount.project.id}")
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showDeleteConfirm = true }
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = projectWithCount.project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (projectWithCount.project.description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = projectWithCount.project.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Created: " + DateUtils.getRelativeTimeSpanString(
                            projectWithCount.project.createdAt,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Count badge
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${projectWithCount.scanCount} scans",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("delete_project_button_${projectWithCount.project.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete project",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Project?") },
            text = { Text("This will permanently delete the project '${projectWithCount.project.name}' and all of its ${projectWithCount.scanCount} saved WiFi scan records. This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        showDeleteConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_delete_project")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, desc: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "New WiFi Survey Project",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g. Science Lab, Office Floor 2") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    placeholder = { Text("e.g. Surveying standard coverage and gaps") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_desc_input"),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, desc) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("dialog_submit_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ScannerScreen(
    viewModel: SurveyViewModel,
    permissionsGranted: Boolean,
    onRequestPermissions: () -> Unit,
    onSaveComplete: () -> Unit
) {
    val wifiList by viewModel.scannedWifiList.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val selectedBssids by viewModel.selectedBssids.collectAsStateWithLifecycle()

    var showProjectSelector by remember { mutableStateOf(false) }

    // Start a WiFi scan automatically when entering scanner screen
    LaunchedEffect(key1 = permissionsGranted) {
        if (permissionsGranted) {
            viewModel.triggerWifiScan()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!permissionsGranted) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOff,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Location Access Required",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Android systems require GPS Location access in order to retrieve nearby WiFi scan results. No location data is sent to external servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onRequestPermissions,
                    modifier = Modifier.testTag("grant_permissions_button")
                ) {
                    Text("Grant Permissions")
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header details
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Networks Discovered: ${wifiList.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (selectedBssids.isNotEmpty()) {
                                Text(
                                    text = "Selected: ${selectedBssids.size} routers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Text(
                                    text = "Select access points to save & tag coordinates",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }

                        // Scanning animation spinner/button
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Scanning...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                IconButton(
                                    onClick = { viewModel.triggerWifiScan() },
                                    modifier = Modifier.testTag("scan_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Trigger Scan",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Batch actions
                if (wifiList.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { viewModel.selectAllWifi() }) {
                                Text("Select All")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = { viewModel.clearWifiSelection() },
                                enabled = selectedBssids.isNotEmpty()
                            ) {
                                Text("Clear Selection")
                            }
                        }

                        if (selectedBssids.isNotEmpty()) {
                            Button(
                                onClick = { showProjectSelector = true },
                                modifier = Modifier.testTag("save_selected_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save (${selectedBssids.size})")
                            }
                        }
                    }
                }

                if (wifiList.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WifiTetheringError,
                            contentDescription = null,
                            modifier = Modifier.size(60.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No Wi-Fi APs Detected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (viewModel.isWifiEnabled()) {
                                "Try placing the device closer to router hubs, or double check system location toggles are enabled."
                            } else {
                                "Hardware Wi-Fi adapter is currently disabled. Please turn on Wi-Fi from your device status bar."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { viewModel.triggerWifiScan() }) {
                            Text("Scan Again")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(wifiList, key = { it.bssid }) { wifi ->
                            WifiScanRow(
                                wifi = wifi,
                                onToggle = { viewModel.toggleWifiSelection(wifi.bssid) }
                            )
                        }
                    }
                }
            }
        }

        // Saving blocking loading screen
        if (isSaving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Awaiting GPS coordinates...",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Mapping signals accurately",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showProjectSelector) {
        ProjectSelectDialog(
            projects = projects,
            onDismiss = { showProjectSelector = false },
            onConfirm = { projectId ->
                showProjectSelector = false
                viewModel.saveSelectedScans(projectId) {
                    onSaveComplete()
                }
            }
        )
    }
}

@Composable
fun WifiScanRow(
    wifi: NearbyWifi,
    onToggle: () -> Unit
) {
    // Determine dBm color scheme for signals status
    val signalColor = when {
        wifi.signalStrength >= -50 -> Color(0xFF4CAF50) // Green (Excellent)
        wifi.signalStrength in -67..-51 -> Color(0xFF8BC34A) // Lime (Good)
        wifi.signalStrength in -75..-68 -> Color(0xFFFFA000) // Amber (Fair)
        else -> Color(0xFFF44336) // Red (Weak)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wifi_row_${wifi.bssid}")
            .clickable { onToggle() },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (wifi.isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = wifi.isSelected,
                onCheckedChange = { onToggle() },
                modifier = Modifier.size(48.dp) // Accessibility targets
            )

            Spacer(modifier = Modifier.width(4.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = wifi.ssid,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "BSSID: ${wifi.bssid}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${wifi.frequency} MHz (Ch ${wifi.channel})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = wifi.securityType,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Signal bar representation
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${wifi.signalStrength} dBm",
                    fontWeight = FontWeight.ExtraBold,
                    color = signalColor,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.height(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Draw 4 custom signal levels bars
                    val level = WifiManager.calculateSignalLevel(wifi.signalStrength, 5)
                    for (i in 1..4) {
                        val active = i <= level
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height((3 * i).dp)
                                .background(if (active) signalColor else Color.LightGray.copy(alpha = 0.5f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectSelectDialog(
    projects: List<ProjectWithCount>,
    onDismiss: () -> Unit,
    onConfirm: (projectId: Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Survey Project") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Which project would you like to save these selected WiFi scan records into?",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                if (projects.isEmpty()) {
                    Text(
                        text = "You must create a project first before saving scans.",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(projects) { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onConfirm(item.project.id) },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = item.project.name, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${item.scanCount} scans stored",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    viewModel: SurveyViewModel,
    projectId: Int,
    onScanShortcut: () -> Unit
) {
    val project by viewModel.currentProject.collectAsStateWithLifecycle()
    val scans by viewModel.currentProjectScans.collectAsStateWithLifecycle()

    var showEditDialog by remember { mutableStateOf(false) }

    // Search and Filter States
    var searchQuery by remember { mutableStateOf("") }
    var signalFilter by remember { mutableStateOf(0) } // 0: All, 1: Strong (>-50 dBm), 2: Medium (-50 to -70 dBm), 3: Weak (<-70 dBm)
    var dateFilter by remember { mutableStateOf(0) }   // 0: All, 1: Last 10 minutes, 2: Last hour, 3: Today
    var viewModeTab by remember { mutableStateOf(0) }  // 0: List View, 1: Heatmap Map

    LaunchedEffect(key1 = projectId) {
        viewModel.selectProject(projectId)
    }

    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Apply filters using derivedState to optimize performance
    val filteredScans by remember(scans, searchQuery, signalFilter, dateFilter) {
        derivedStateOf {
            scans.filter { scan ->
                // 1. Search filter matches SSID or BSSID (MAC)
                val matchesSearch = scan.ssid.contains(searchQuery, ignoreCase = true) ||
                        scan.bssid.contains(searchQuery, ignoreCase = true)

                // 2. Signal Strength category filter
                val matchesSignal = when (signalFilter) {
                    1 -> scan.signalStrength >= -50
                    2 -> scan.signalStrength in -70..-51
                    3 -> scan.signalStrength < -70
                    else -> true
                }

                // 3. Date window filter
                val now = System.currentTimeMillis()
                val matchesDate = when (dateFilter) {
                    1 -> (now - scan.timestamp) <= 10 * 60 * 1000 // 10 minutes
                    2 -> (now - scan.timestamp) <= 60 * 60 * 1000 // 1 hour
                    3 -> DateUtils.isToday(scan.timestamp)
                    else -> true
                }

                matchesSearch && matchesSignal && matchesDate
            }
        }
    }

    val gpsScansCount = remember(filteredScans) {
        filteredScans.count { it.latitude != null && it.longitude != null }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Project header info
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project!!.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (project!!.description.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = project!!.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("edit_project_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit project name/description")
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Stored Data: ${scans.size} entries",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Button(
                        onClick = onScanShortcut,
                        modifier = Modifier.testTag("add_scans_to_project"),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
                    ) {
                        Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Scans")
                    }
                }
            }
        }

        if (scans.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.SignalCellularNull,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Scans Logged",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No real device networks have been recorded for this survey yet.\nUse the scanner to save GPS-tagged routers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onScanShortcut) {
                    Text("Survey Nearby WiFi")
                }
            }
        } else {
            // Interactive Search & Filtering panels
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Search field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search SSID or MAC address...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // Filter horizontal chips row
                val scrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Label
                    Text("Signal:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    
                    FilterChip(
                        selected = signalFilter == 0,
                        onClick = { signalFilter = 0 },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = signalFilter == 1,
                        onClick = { signalFilter = 1 },
                        label = { Text("Strong (>-50)") }
                    )
                    FilterChip(
                        selected = signalFilter == 2,
                        onClick = { signalFilter = 2 },
                        label = { Text("Medium (-51..-70)") }
                    )
                    FilterChip(
                        selected = signalFilter == 3,
                        onClick = { signalFilter = 3 },
                        label = { Text("Weak (<-70)") }
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Time:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)

                    FilterChip(
                        selected = dateFilter == 0,
                        onClick = { dateFilter = 0 },
                        label = { Text("Anytime") }
                    )
                    FilterChip(
                        selected = dateFilter == 1,
                        onClick = { dateFilter = 1 },
                        label = { Text("Last 10m") }
                    )
                    FilterChip(
                        selected = dateFilter == 2,
                        onClick = { dateFilter = 2 },
                        label = { Text("Last hour") }
                    )
                    FilterChip(
                        selected = dateFilter == 3,
                        onClick = { dateFilter = 3 },
                        label = { Text("Today") }
                    )
                }

                // Tab Select Bar Switching Mode (List view vs Heatmap visualization)
                TabRow(
                    selectedTabIndex = viewModeTab,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = viewModeTab == 0,
                        onClick = { viewModeTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.List, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("List View (${filteredScans.size})")
                            }
                        }
                    )
                    Tab(
                        selected = viewModeTab == 1,
                        onClick = { viewModeTab = 1 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Satellite, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Satellite Map (${gpsScansCount})")
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Main View viewport
            if (viewModeTab == 0) {
                // List View Content
                if (filteredScans.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Filter Matches",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No stored scans match these signal, date, or query filters. Clear searches or adjust filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredScans, key = { it.id }) { record ->
                            SavedScanRow(
                                record = record,
                                onDelete = { viewModel.deleteScanRecord(record.id) }
                            )
                        }
                    }
                }
            } else {
                // Satellite Map Viewport
                GoogleSatelliteMapsView(
                    scans = filteredScans,
                    onDeleteRecord = { viewModel.deleteScanRecord(it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showEditDialog) {
        var nameEdit by remember { mutableStateOf(project!!.name) }
        var descEdit by remember { mutableStateOf(project!!.description) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Project Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameEdit,
                        onValueChange = { nameEdit = it },
                        label = { Text("Project Name") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_name_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = descEdit,
                        onValueChange = { descEdit = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_desc_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProject(projectId, nameEdit, descEdit)
                        showEditDialog = false
                    },
                    enabled = nameEdit.isNotBlank(),
                    modifier = Modifier.testTag("dialog_submit_edit")
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

fun createWifiIconBitmap(context: Context, signalStrength: Int): android.graphics.Bitmap {
    val px = (44 * context.resources.displayMetrics.density).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    
    val bgPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.argb(200, 15, 23, 42) // Slate dark theme overlay background
        style = android.graphics.Paint.Style.FILL
        isAntiAlias = true
    }
    canvas.drawCircle(px / 2f, px / 2f, px * 0.45f, bgPaint)
    
    val borderPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = (2 * context.resources.displayMetrics.density)
        isAntiAlias = true
    }
    canvas.drawCircle(px / 2f, px / 2f, px * 0.45f, borderPaint)

    val symbolColor = when {
        signalStrength >= -50 -> android.graphics.Color.rgb(76, 175, 80) // Green #4CAF50
        signalStrength in -70..-51 -> android.graphics.Color.rgb(255, 193, 7) // Yellow #FFC107
        else -> android.graphics.Color.rgb(244, 67, 54) // Red #F44336
    }

    val symbolPaint = android.graphics.Paint().apply {
        color = symbolColor
        isAntiAlias = true
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = (2.5f * context.resources.displayMetrics.density)
        strokeCap = android.graphics.Paint.Cap.ROUND
    }

    val cx = px / 2f
    val cy = px * 0.72f 

    symbolPaint.style = android.graphics.Paint.Style.FILL
    canvas.drawCircle(cx, cy, (2.8f * context.resources.displayMetrics.density), symbolPaint)

    symbolPaint.style = android.graphics.Paint.Style.STROKE
    val r1 = px * 0.18f
    val rect1 = android.graphics.RectF(cx - r1, cy - r1, cx + r1, cy + r1)
    canvas.drawArc(rect1, 220f, 100f, false, symbolPaint)

    val r2 = px * 0.35f
    val rect2 = android.graphics.RectF(cx - r2, cy - r2, cx + r2, cy + r2)
    canvas.drawArc(rect2, 220f, 100f, false, symbolPaint)

    val r3 = px * 0.52f
    val rect3 = android.graphics.RectF(cx - r3, cy - r3, cx + r3, cy + r3)
    canvas.drawArc(rect3, 220f, 100f, false, symbolPaint)

    return bitmap
}

@Composable
fun GoogleSatelliteMapsView(
    scans: List<WifiScanRecord>,
    onDeleteRecord: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gpsScans = remember(scans) { scans.filter { it.latitude != null && it.longitude != null } }

    if (gpsScans.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.PinDrop,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No GPS Mapped Data",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "None of the matching scan records have valid GPS coordinates. Ensure system GPS is toggled on when capturing WiFi survey data in the Scanner screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        return
    }

    var isSatelliteMode by remember { mutableStateOf(true) }
    var selectedRecord by remember { mutableStateOf<WifiScanRecord?>(null) }

    val mapView = remember { MapView(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(Bundle())
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0F172A))) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { mv ->
                mv.getMapAsync { googleMap ->
                    googleMap.clear()
                    
                    googleMap.mapType = if (isSatelliteMode) {
                        GoogleMap.MAP_TYPE_SATELLITE
                    } else {
                        GoogleMap.MAP_TYPE_NORMAL
                    }

                    googleMap.uiSettings.isZoomControlsEnabled = true
                    googleMap.uiSettings.isCompassEnabled = true
                    googleMap.uiSettings.isMapToolbarEnabled = false

                    gpsScans.forEach { scan ->
                        val latLng = LatLng(scan.latitude!!, scan.longitude!!)

                        val colorHex = when {
                            scan.signalStrength >= -50 -> 0xFF4CAF50.toInt()
                            scan.signalStrength in -70..-51 -> 0xFFFFC107.toInt()
                            else -> 0xFFF44336.toInt()
                        }

                        val circleRadius = when {
                            scan.signalStrength >= -50 -> 10.0
                            scan.signalStrength in -70..-51 -> 25.0
                            else -> 50.0
                        }

                        val circleFillColor = (colorHex and 0x00FFFFFF) or (0x44 shl 24)
                        val circleStrokeColor = (colorHex and 0x00FFFFFF) or (0x99 shl 24)

                        val circleOptions = CircleOptions()
                            .center(latLng)
                            .radius(circleRadius)
                            .fillColor(circleFillColor)
                            .strokeColor(circleStrokeColor)
                            .strokeWidth(3f)
                        
                        googleMap.addCircle(circleOptions)

                        val markerIcon = createWifiIconBitmap(context, scan.signalStrength)
                        val markerOptions = MarkerOptions()
                            .position(latLng)
                            .icon(BitmapDescriptorFactory.fromBitmap(markerIcon))
                            .anchor(0.5f, 0.5f)
                        
                        val marker = googleMap.addMarker(markerOptions)
                        marker?.tag = scan
                    }

                    if (gpsScans.isNotEmpty()) {
                        val boundsBuilder = LatLngBounds.Builder()
                        gpsScans.forEach {
                            boundsBuilder.include(LatLng(it.latitude!!, it.longitude!!))
                        }
                        try {
                            val bounds = boundsBuilder.build()
                            googleMap.setOnMapLoadedCallback {
                                try {
                                    googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 120))
                                } catch (e: Exception) {
                                    val fallback = gpsScans.last()
                                    googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                                        LatLng(fallback.latitude!!, fallback.longitude!!), 17f
                                    ))
                                }
                            }
                        } catch (e: Exception) {
                            val fallback = gpsScans.last()
                            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                                LatLng(fallback.latitude!!, fallback.longitude!!), 17f
                            ))
                        }
                    }

                    googleMap.setOnMarkerClickListener { m ->
                        (m.tag as? WifiScanRecord)?.let {
                            selectedRecord = it
                        }
                        true
                    }
                }
            }
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.70f))
                .padding(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GIS SATELLITE SURVEYOR",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Mode: " + if (isSatelliteMode) "Google Satellite Mode" else "Vector Terrain Mode",
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Mapped Access Points: ${gpsScans.size} APs",
                    fontSize = 9.sp,
                    color = Color.LightGray,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.70f))
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Satellite",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSatelliteMode) MaterialTheme.colorScheme.primary else Color.LightGray
            )
            Switch(
                checked = isSatelliteMode,
                onCheckedChange = { isSatelliteMode = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                    checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                    uncheckedThumbColor = Color.Gray,
                    uncheckedTrackColor = Color.DarkGray
                )
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = if (selectedRecord != null) 200.dp else 12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.70f))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SIGNAL LEVEL LEGEND", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF4CAF50)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Strong (>-50 dBm) / Small area", color = Color.LightGray, fontSize = 9.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFFC107)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Medium (-51..-70 dBm) / Medium area", color = Color.LightGray, fontSize = 9.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF44336)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Weak (<-70 dBm) / Large area", color = Color.LightGray, fontSize = 9.sp)
                }
            }
        }

        AnimatedVisibility(
            visible = selectedRecord != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            selectedRecord?.let { record ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = record.ssid,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "GPS Coordinate: %.6f, %.6f".format(record.latitude, record.longitude),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            IconButton(onClick = { selectedRecord = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close description panel", modifier = Modifier.size(18.dp))
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                        val signalColor = when {
                            record.signalStrength >= -50 -> Color(0xFF4CAF50)
                            record.signalStrength in -70..-51 -> Color(0xFFFFC107)
                            else -> Color(0xFFF44336)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CellTower, contentDescription = null, tint = signalColor, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BSSID: ${record.bssid}",
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "Channel ${record.channel} (Freq: ${record.frequency}Mhz)  -  ${record.securityType}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "Captured: " + DateUtils.getRelativeTimeSpanString(record.timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${record.signalStrength} dBm",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = signalColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                IconButton(
                                    onClick = {
                                        onDeleteRecord(record.id)
                                        selectedRecord = null
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete this survey entry",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class ScanCluster(
    val centerLat: Double,
    val centerLon: Double,
    val records: MutableList<WifiScanRecord>
)

@Composable
fun ScientificHeatmapCanvas(
    scans: List<WifiScanRecord>,
    onDeleteRecord: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val gpsScans = remember(scans) { scans.filter { it.latitude != null && it.longitude != null } }

    if (gpsScans.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.PinDrop,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No GPS Mapped Data",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "None of the matching scan records have valid GPS coordinates. Ensure system GPS is toggled on when capturing WiFi survey data in the Scanner screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        return
    }

    val minLat = remember(gpsScans) { gpsScans.minOf { it.latitude!! } }
    val maxLat = remember(gpsScans) { gpsScans.maxOf { it.latitude!! } }
    val minLon = remember(gpsScans) { gpsScans.minOf { it.longitude!! } }
    val maxLon = remember(gpsScans) { gpsScans.maxOf { it.longitude!! } }

    val latDiff = maxLat - minLat
    val lonDiff = maxLon - minLon
    val latDelta = if (latDiff == 0.0) 0.00015 else latDiff
    val lonDelta = if (lonDiff == 0.0) 0.00015 else lonDiff

    var zoom by remember { mutableStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var activeSelectedRecord by remember { mutableStateOf<WifiScanRecord?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A)) // Underpinned Slate Dark GIS style Background
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val density = LocalDensity.current

        // Group into physical clusters for nodes close in coordinate spaces (roughly 0.00015 lat/lon gap)
        val clusters = remember(gpsScans) {
            val list = mutableListOf<ScanCluster>()
            for (scan in gpsScans) {
                var added = false
                for (cluster in list) {
                    val dLat = Math.abs(scan.latitude!! - cluster.centerLat)
                    val dLon = Math.abs(scan.longitude!! - cluster.centerLon)
                    if (dLat < 0.00015 && dLon < 0.00015) {
                        cluster.records.add(scan)
                        added = true
                        break
                    }
                }
                if (!added) {
                    list.add(ScanCluster(
                        centerLat = scan.latitude!!,
                        centerLon = scan.longitude!!,
                        records = mutableListOf(scan)
                    ))
                }
            }
            list
        }

        // Project latitude, longitude coordinates to Canvas coordinates space
        fun getOffset(lat: Double, lon: Double): Offset {
            val padding = 80f // Border security safety margin
            val xRatio = (lon - minLon) / lonDelta
            val yRatio = 1.0 - (lat - minLat) / latDelta // Graphics has inverted representation

            val canvasWidth = widthPx - 2 * padding
            val canvasHeight = heightPx - 2 * padding

            val rawX = padding + xRatio.toFloat() * canvasWidth
            val rawY = padding + yRatio.toFloat() * canvasHeight

            // Apply Focal transform scaling relative to screen center point
            return Offset(
                x = (rawX - widthPx / 2f) * zoom + widthPx / 2f + panOffset.x,
                y = (rawY - heightPx / 2f) * zoom + heightPx / 2f + panOffset.y
            )
        }

        // Heatmap graphic drawing core
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(gpsScans, zoom, panOffset) {
                    detectTapGestures { tapLoc ->
                        var nearest: WifiScanRecord? = null
                        var nearestClickDist = with(density) { 32.dp.toPx() } // tap target radius

                        for (cluster in clusters) {
                            val center = getOffset(cluster.centerLat, cluster.centerLon)
                            val dist = (tapLoc - center).getDistance()
                            if (dist < nearestClickDist) {
                                nearestClickDist = dist
                                nearest = cluster.records.first()
                            }
                        }
                        activeSelectedRecord = nearest
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomAmount, _ ->
                        zoom = (zoom * zoomAmount).coerceIn(0.6f, 6.0f)
                        panOffset += pan
                    }
                }
        ) {
            // Draw coordinate grid system dynamically
            val gridColor = Color(0xFF1E293B)
            val spacing = 80.dp.toPx() * zoom
            val startX = panOffset.x % spacing
            val startY = panOffset.y % spacing

            var curX = startX
            while (curX < size.width) {
                drawLine(
                    color = gridColor,
                    start = Offset(curX, 0f),
                    end = Offset(curX, size.height),
                    strokeWidth = 1f
                )
                curX += spacing
            }

            var curY = startY
            while (curY < size.height) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, curY),
                    end = Offset(size.width, curY),
                    strokeWidth = 1f
                )
                curY += spacing
            }

            // Draw FIRST LAYER (Overlap Heatmap blending signal density gradient brushes)
            clusters.forEach { cluster ->
                val centerOffset = getOffset(cluster.centerLat, cluster.centerLon)
                val maxStrength = cluster.records.maxOf { it.signalStrength }

                val signalColor = when {
                    maxStrength >= -50 -> Color(0xFF4CAF50) // Green (Strong)
                    maxStrength in -70..-51 -> Color(0xFFFFC107) // Yellow (Medium)
                    else -> Color(0xFFF44336) // Red (Weak)
                }

                val heatRadius = when {
                    maxStrength >= -50 -> 110.dp.toPx() * zoom
                    maxStrength in -70..-51 -> 80.dp.toPx() * zoom
                    else -> 55.dp.toPx() * zoom
                }

                // Smooth color fading brush that composites continuously with other points
                val radialBrush = Brush.radialGradient(
                    colors = listOf(
                        signalColor.copy(alpha = 0.40f),
                        signalColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = centerOffset,
                    radius = heatRadius
                )

                drawCircle(
                    brush = radialBrush,
                    radius = heatRadius,
                    center = centerOffset
                )
            }

            // Draw SECOND LAYER (Core clusters, pulsing halos, and status points)
            clusters.forEach { cluster ->
                val centerOffset = getOffset(cluster.centerLat, cluster.centerLon)
                val maxStrength = cluster.records.maxOf { it.signalStrength }

                val signalColor = when {
                    maxStrength >= -50 -> Color(0xFF4CAF50)
                    maxStrength in -70..-51 -> Color(0xFFFFC107)
                    else -> Color(0xFFF44336)
                }

                val isSelectedNode = cluster.records.any { it.id == activeSelectedRecord?.id }

                // Outer selection outline overlay
                if (isSelectedNode) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f),
                        radius = 24.dp.toPx() * zoom,
                        center = centerOffset,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // Core outline
                drawCircle(
                    color = Color.White,
                    radius = 12.dp.toPx() * zoom,
                    center = centerOffset
                )

                // Colored signal status central point
                drawCircle(
                    color = signalColor,
                    radius = 9.dp.toPx() * zoom,
                    center = centerOffset
                )

                // Secondary halo band
                drawCircle(
                    color = signalColor.copy(alpha = 0.5f),
                    radius = 16.dp.toPx() * zoom,
                    center = centerOffset,
                    style = Stroke(width = 1.dp.toPx() * zoom)
                )
            }
        }

        // Overlay Title Box: HUD information
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GIS SIGNAL RADAR MAP",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Bounds: N ${"%.5f".format(maxLat)}  W ${"%.5f".format(minLon)}",
                    fontSize = 9.sp,
                    color = Color.LightGray,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Density Nodes: ${clusters.size} grouped grids",
                    fontSize = 9.sp,
                    color = Color.LightGray,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Interactive: Drag to pan, Pinch to zoom",
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Overlay Color Code Box: Heat Map Legend details
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF4CAF50)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Strong (>-50 dBm)", color = Color.White, fontSize = 9.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFFC107)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Medium (-51..-70 dBm)", color = Color.White, fontSize = 9.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF44336)))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Weak (<-70 dBm)", color = Color.White, fontSize = 9.sp)
                }
            }
        }

        // Overlay Command Actions Box: Zoom Recenter Floating Button
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledIconButton(
                onClick = {
                    zoom = 1f
                    panOffset = Offset.Zero
                },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Filled.FilterCenterFocus, contentDescription = "Recenter Map", tint = Color.White)
            }
        }

        // Overlay Information Slider Box: Cluster Details Floating Card
        AnimatedVisibility(
            visible = activeSelectedRecord != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            activeSelectedRecord?.let { record ->
                // Identify all access points matching this geographical bubble
                val matchedCluster = clusters.firstOrNull { c ->
                    Math.abs(record.latitude!! - c.centerLat) < 0.00015 &&
                    Math.abs(record.longitude!! - c.centerLon) < 0.00015
                }
                val clusterScans = matchedCluster?.records ?: listOf(record)

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (clusterScans.size > 1) "Access Point Group (${clusterScans.size})" else record.ssid,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Cluster GPS: %.6f, %.6f".format(record.latitude, record.longitude),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            IconButton(onClick = { activeSelectedRecord = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close detailed panel", modifier = Modifier.size(20.dp))
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))

                        // Render compact scrollable detail rows for every single router node found inside this bubble
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(clusterScans) { ap ->
                                val apColor = when {
                                    ap.signalStrength >= -50 -> Color(0xFF4CAF50)
                                    ap.signalStrength in -70..-51 -> Color(0xFFFFC107)
                                    else -> Color(0xFFF44336)
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.CellTower, contentDescription = null, tint = apColor, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ap.ssid,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "BSSID: ${ap.bssid}",
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                        Text(
                                            text = "Ch ${ap.channel} (Freq: ${ap.frequency}MHz)  -  ${ap.securityType}",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${ap.signalStrength} dBm",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = apColor
                                        )
                                        IconButton(
                                            onClick = {
                                                onDeleteRecord(ap.id)
                                                if (clusterScans.size <= 1) {
                                                    activeSelectedRecord = null
                                                } else {
                                                    activeSelectedRecord = clusterScans.firstOrNull { it.id != ap.id }
                                                }
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Delete this AP and scan",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SavedScanRow(
    record: WifiScanRecord,
    onDelete: () -> Unit
) {
    val signalColor = when {
        record.signalStrength >= -50 -> Color(0xFF4CAF50)
        record.signalStrength in -67..-51 -> Color(0xFF8BC34A)
        record.signalStrength in -75..-68 -> Color(0xFFFFA000)
        else -> Color(0xFFF44336)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_scan_${record.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CellTower,
                    contentDescription = null,
                    tint = signalColor,
                    modifier = Modifier.size(24.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.ssid,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Mac: ${record.bssid}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${record.signalStrength} dBm",
                    fontWeight = FontWeight.Black,
                    color = signalColor,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Info items (Freq, Channel, Security)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${record.frequency} MHz (Ch ${record.channel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = record.securityType,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Location coordinates bottom section
            Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (record.latitude != null && record.longitude != null) {
                        Icon(
                            imageVector = Icons.Filled.PinDrop,
                            contentDescription = "GPS coordinates available",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "GPS: %.6f, %.6f".format(record.latitude, record.longitude),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PinDrop,
                            contentDescription = "GPS coordinates unavailable",
                            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "GPS: (No Signal Fix)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DateUtils.getRelativeTimeSpanString(
                            record.timestamp,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS
                        ).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_saved_record_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Remove entry",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
