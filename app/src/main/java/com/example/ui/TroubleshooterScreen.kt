package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.example.data.WifiDiagnosticResult
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TroubleshooterScreen(
    viewModel: SurveyViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDiagnosing by viewModel.isDiagnosing.collectAsStateWithLifecycle()
    val activeRun by viewModel.currentDiagnosticRun.collectAsStateWithLifecycle()
    val reportHistory by viewModel.diagnosticResults.collectAsStateWithLifecycle()
    val wifiList by viewModel.scannedWifiList.collectAsStateWithLifecycle()
    val speedState by viewModel.speedTestState.collectAsStateWithLifecycle()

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
    }

    var selectedTab by remember { mutableStateOf(0) }
    var expandedResultId by remember { mutableStateOf<Int?>(null) }
    
    // Live Signal Strength History for Line Chart
    val signalHistory = remember { mutableStateListOf<Float>() }

    LaunchedEffect(activeRun) {
        activeRun?.let { run ->
            if (run.isWifiConnected) {
                if (signalHistory.size >= 12) {
                    signalHistory.removeAt(0)
                }
                signalHistory.add(run.signalStrength.toFloat())
            }
        }
    }

    // Force application of deep dark palette wrapper to achieve premium Dark Theme Dashboard
    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color(0xFF090D16) // Ultra-deep premium tech space dark
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // Neon Primary Sub-Tabs Navigation Row
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF0E1324),
                contentColor = Color(0xFF38BDF8),
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = Color(0xFF38BDF8),
                        height = 3.dp
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Health Score", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }},
                    selectedContentColor = Color(0xFF38BDF8),
                    unselectedContentColor = Color(0x66F8FAFC)
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CellTower, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Channel Optimizer", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }},
                    selectedContentColor = Color(0xFF38BDF8),
                    unselectedContentColor = Color(0x66F8FAFC)
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Speed Test", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }},
                    selectedContentColor = Color(0xFF38BDF8),
                    unselectedContentColor = Color(0x66F8FAFC)
                )
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(350))
                },
                modifier = Modifier.weight(1f),
                label = "AnalyzeTabTransition"
            ) { targetTab ->
                when (targetTab) {
                    0 -> HealthTabContent(
                        viewModel = viewModel,
                        activeRun = activeRun,
                        reportHistory = reportHistory,
                        isDiagnosing = isDiagnosing,
                        permissionsGranted = permissionsGranted,
                        onGrantPermission = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        signalHistory = signalHistory,
                        expandedResultId = expandedResultId,
                        onExpandResultId = { id -> expandedResultId = id }
                    )
                    1 -> ChannelTabContent(
                        wifiList = wifiList,
                        viewModel = viewModel
                    )
                    2 -> SpeedTabContent(
                        speedState = speedState,
                        onStartTest = { viewModel.runSpeedTest() },
                        onResetTest = { viewModel.resetSpeedTest() }
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// CORE COMPONENTS & CUSTOM DRAWINGS
// -------------------------------------------------------------

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color(0x1AFFF172A),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = Color(0x40111827) // Dark gray with fine high transparency
        ),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Brush.radialGradient(
            colors = listOf(Color(0x33F8FAFC), Color(0x05F8FAFC))
        )),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

@Composable
fun ScanRadarAnimation(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "RadarSweep")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Angle"
    )

    val pulseScale1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Pulse1"
    )

    val pulseScale2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = 1100, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Pulse2"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = minOf(size.width, size.height) / 2f

        // Grid concentric indicators
        drawCircle(
            color = Color(0x1F38BDF8),
            radius = maxRadius,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = Color(0x1238BDF8),
            radius = maxRadius * 0.66f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = Color(0x0E38BDF8),
            radius = maxRadius * 0.33f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Radar line axes
        drawLine(
            color = Color(0x1538BDF8),
            start = Offset(center.x - maxRadius, center.y),
            end = Offset(center.x + maxRadius, center.y),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color(0x1538BDF8),
            start = Offset(center.x, center.y - maxRadius),
            end = Offset(center.x, center.y + maxRadius),
            strokeWidth = 1.dp.toPx()
        )

        // Pulsing echo rings
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = (1f - pulseScale1) * 0.12f),
            radius = maxRadius * pulseScale1,
            center = center,
            style = Stroke(width = 3.dp.toPx())
        )
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = (1f - pulseScale2) * 0.12f),
            radius = maxRadius * pulseScale2,
            center = center,
            style = Stroke(width = 3.dp.toPx())
        )

        // Sweep cone arc shadow
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.75f to Color.Transparent,
                1.0f to Color(0xFF38BDF8).copy(alpha = 0.35f),
                center = center
            ),
            startAngle = angle - 60f,
            sweepAngle = 60f,
            useCenter = true,
            topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
            size = Size(maxRadius * 2f, maxRadius * 2f)
        )

        // High gloss edge beam
        val frontAngleRad = (angle * PI / 180f).toFloat()
        val endX = center.x + maxRadius * cos(frontAngleRad)
        val endY = center.y + maxRadius * sin(frontAngleRad)
        drawLine(
            color = Color(0xFF38BDF8).copy(alpha = 0.7f),
            start = center,
            end = Offset(endX, endY),
            strokeWidth = 2.dp.toPx()
        )

        // Sonar blip vectors representing real wifi signals
        val blips = listOf(
            Offset(0.35f, 0.28f),
            Offset(0.72f, 0.42f),
            Offset(0.22f, 0.75f),
            Offset(0.81f, 0.68f)
        )
        blips.forEach { blip ->
            val bx = center.x + maxRadius * (blip.x - 0.5f) * 1.5f
            val by = center.y + maxRadius * (blip.y - 0.5f) * 1.5f
            
            drawCircle(
                color = Color(0xFF4ADE80).copy(alpha = 0.8f),
                radius = 4.dp.toPx(),
                center = Offset(bx, by)
            )
            drawCircle(
                color = Color(0xFF4ADE80).copy(alpha = 0.25f),
                radius = 8.dp.toPx(),
                center = Offset(bx, by),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
fun NetworkHealthGauge(
    score: Int,
    modifier: Modifier = Modifier
) {
    val animatedScore by animateFloatAsState(
        targetValue = score.toFloat(),
        animationSpec = tween(1500, easing = FastOutSlowInEasing),
        label = "HealthScoreProgress"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) / 2f * 0.85f

            // Clean background groove
            drawCircle(
                color = Color(0x1F38BDF8),
                radius = radius,
                center = center,
                style = Stroke(width = 12.dp.toPx())
            )

            // Dynamic color gradient sweeping indicator
            val sweepAngle = animatedScore * 3.6f
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to Color(0xFFF43F5E),   // Rose red
                    0.5f to Color(0xFFFBBF24),   // Amber gold
                    1.0f to Color(0xFF4ADE80),   // Emerald green
                    center = center
                ),
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            )

            // Inner glowing radial gradient
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        when {
                            score >= 80 -> Color(0x2E4ADE80)
                            score >= 50 -> Color(0x2EFBBF24)
                            else -> Color(0x2EF43F5E)
                        },
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 0.9f
                ),
                radius = radius * 0.9f,
                center = center
            )
        }

        // Counting number display panel
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = animatedScore.toInt().toString(),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.SansSerif
                ),
                color = when {
                    score >= 80 -> Color(0xFF4ADE80)
                    score >= 50 -> Color(0xFFFBBF24)
                    else -> Color(0xFFF43F5E)
                }
            )
            Text(
                text = "INDEX RATING",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0x99F8FAFC),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    score >= 80 -> "OPTIMAL LINK"
                    score >= 50 -> "FAIR SPEED"
                    score > 0 -> "DEGRADED NETWORK"
                    else -> "OFFLINE STATE"
                },
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    score >= 80 -> Color(0xFF46F38E)
                    score >= 50 -> Color(0xFFFFCC3F)
                    else -> Color(0xFFFF4D72)
                },
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun SpeedometerDial(
    speed: Float,
    maxSpeed: Float,
    phaseText: String,
    modifier: Modifier = Modifier
) {
    val animatedSpeed by animateFloatAsState(
        targetValue = speed,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "NeedleSweep"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) / 2f * 0.88f
        val startAngle = 135f
        val sweepAngle = 270f

        // Gray background track
        drawArc(
            color = Color(0x1F38BDF8),
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
        )

        // Multi-color speed indicator arc
        val currentSweep = (animatedSpeed / maxSpeed).coerceIn(0f, 1f) * sweepAngle
        if (currentSweep > 0.1f) {
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF38BDF8), Color(0xFF4ADE80), Color(0xFFFBBF24)),
                    start = Offset(center.x - radius, center.y + radius),
                    end = Offset(center.x + radius, center.y + radius)
                ),
                startAngle = startAngle,
                sweepAngle = currentSweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Mechanical tick overlays
        val ticks = 11
        for (i in 0 until ticks) {
            val tickAngle = startAngle + (i.toFloat() / (ticks - 1)) * sweepAngle
            val angleRad = (tickAngle * PI / 180f).toFloat()
            val innerR = radius - 8.dp.toPx()
            val outerR = radius + 1.dp.toPx()
            
            val startX = center.x + innerR * cos(angleRad)
            val startY = center.y + innerR * sin(angleRad)
            val endX = center.x + outerR * cos(angleRad)
            val endY = center.y + outerR * sin(angleRad)

            drawLine(
                color = if (tickAngle <= startAngle + currentSweep) Color(0xFF38BDF8).copy(alpha = 0.8f) else Color(0x22F8FAFC),
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = 2.dp.toPx()
            )
        }

        // High gloss needle
        val needleAngle = startAngle + (animatedSpeed / maxSpeed).coerceIn(0f, 1f) * sweepAngle
        val needleRad = (needleAngle * PI / 180f).toFloat()
        val needleLen = radius * 0.75f
        val needleWidth = 3.dp.toPx()
        
        val needleEndX = center.x + needleLen * cos(needleRad)
        val needleEndY = center.y + needleLen * sin(needleRad)

        // Needle Shadow
        drawLine(
            color = Color.Black.copy(alpha = 0.35f),
            start = center,
            end = Offset(needleEndX + 2.dp.toPx(), needleEndY + 2.dp.toPx()),
            strokeWidth = needleWidth,
            cap = StrokeCap.Round
        )

        // Core Pin
        drawLine(
            color = Color(0xFFF43F5E), // Crimson rose
            start = center,
            end = Offset(needleEndX, needleEndY),
            strokeWidth = needleWidth,
            cap = StrokeCap.Round
        )

        // Hub Cap
        drawCircle(
            color = Color(0xFF1E293B),
            radius = 12.dp.toPx(),
            center = center
        )
        drawCircle(
            color = Color(0xFFF43F5E),
            radius = 6.dp.toPx(),
            center = center
        )
    }
}

@Composable
fun SignalHistoryLineChart(
    history: List<Float>,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty()) {
        Box(
            modifier = modifier.background(Color(0x1F111827), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Execute diagnostic test to trace signal profile...",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0x66F8FAFC),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val padding = 16.dp.toPx()
        
        val contentWidth = width - padding * 2
        val contentHeight = height - padding * 2

        val minVal = -90f
        val maxVal = -30f
        val valueRange = maxVal - minVal

        val points = history.mapIndexed { idx, value ->
            val x = padding + (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * contentWidth
            val scaledVal = (value - minVal) / valueRange
            val y = padding + contentHeight - (scaledVal.coerceIn(0f, 1f) * contentHeight)
            Offset(x, y)
        }

        // Grid divisions
        val gridLinesCount = 3
        for (i in 0..gridLinesCount) {
            val y = padding + (i.toFloat() / gridLinesCount) * contentHeight
            drawLine(
                color = Color(0x0AFFF8FAFC),
                start = Offset(padding, y),
                end = Offset(width - padding, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val strokePath = androidx.compose.ui.graphics.Path().apply {
            points.forEachIndexed { i, pt ->
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
        }

        // Draw active glowing trend
        drawPath(
            path = strokePath,
            color = Color(0xFF38BDF8),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        val fillPath = androidx.compose.ui.graphics.Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points.first().x, padding + contentHeight)
                points.forEach { pt -> lineTo(pt.x, pt.y) }
                lineTo(points.last().x, padding + contentHeight)
                close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.25f), Color.Transparent),
                startY = points.minOfOrNull { pt -> pt.y } ?: padding,
                endY = padding + contentHeight
            )
        )

        // Point Markers
        points.forEach { pt ->
            drawCircle(
                color = Color(0xFF090D16),
                radius = 5.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = Color(0xFF38BDF8),
                radius = 3.dp.toPx(),
                center = pt
            )
        }
    }
}

// -------------------------------------------------------------
// TAB CONTENT: HEALTH CENTER (TAB 0)
// -------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HealthTabContent(
    viewModel: SurveyViewModel,
    activeRun: WifiDiagnosticResult?,
    reportHistory: List<WifiDiagnosticResult>,
    isDiagnosing: Boolean,
    permissionsGranted: Boolean,
    onGrantPermission: () -> Unit,
    signalHistory: List<Float>,
    expandedResultId: Int?,
    onExpandResultId: (Int?) -> Unit
) {
    // Generate raw health index score based on actual telemetry
    val computedScore = remember(activeRun) {
        if (activeRun == null || !activeRun.isWifiConnected) {
            0
        } else {
            val dbm = activeRun.signalStrength
            val ping = activeRun.pingGoogleMs
            val loss = activeRun.packetLossPercentage
            
            val rssiScore = ((dbm + 95) * 100 / 65).coerceIn(0, 100)
            val pingScore = when {
                ping <= -1L || ping > 500 -> 10
                ping <= 25 -> 100
                ping <= 75 -> 85
                ping <= 150 -> 65
                else -> 35
            }
            val lossScore = (100 - loss * 2).coerceIn(0, 100)
            // Estimated download offset weight
            val speedWeightScore = if (dbm >= -50) 95 else if (dbm >= -70) 80 else 55
            
            (rssiScore * 0.35f + pingScore * 0.25f + lossScore * 0.20f + speedWeightScore * 0.20f).toInt()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!permissionsGranted) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0x66EF4444)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Location Permission Missing", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "To access physical hardware interfaces and trace local Wi-Fi, location features are required by Android secure runtime systems.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xCCFFFFFF)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onGrantPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF7F1D1D)),
                            modifier = Modifier.fillMaxWidth().testTag("grant_location_troubleshooter")
                        ) {
                            Text("Grant Location Permissions", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // SCORE GAUGE DISPLAY
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isDiagnosing) {
                        Box(
                            modifier = Modifier.size(170.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ScanRadarAnimation(modifier = Modifier.fillMaxSize())
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "DEPLOYING LATENCY PROBES...",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Probing local network router, measuring physical interface loss, and calculating average packet latency...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0x99F8FAFC),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        NetworkHealthGauge(
                            score = computedScore,
                            modifier = Modifier.size(180.dp)
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Button(
                            onClick = { viewModel.runTroubleshootingDiagnostic() },
                            modifier = Modifier.fillMaxWidth().testTag("run_diagnostics_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.WifiProtectedSetup, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF090D16))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Run Network Diagnosis", fontWeight = FontWeight.Bold, color = Color(0xFF090D16))
                        }

                        if (activeRun != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            TextButton(
                                onClick = { viewModel.clearDiagnosticState() },
                                modifier = Modifier.testTag("clear_current_diagnostics_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0x80F8FAFC))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset Health Diagnostics", fontSize = 11.sp, color = Color(0x90F8FAFC))
                            }
                        }
                    }
                }
            }
        }

        // TELEMETRY LIVE SNAPSHOTS
        if (activeRun != null && !isDiagnosing) {
            item {
                Text(
                    text = "HARDWARE TELEMETRY PROFILE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0x66F8FAFC),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Interface Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (activeRun.isWifiConnected) Color(0x1F4ADE80) else Color(0x1FF43F5E))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (activeRun.isWifiConnected) "WIFI_LINKED" else "DISCONNECTED",
                                        color = if (activeRun.isWifiConnected) Color(0xFF4ADE80) else Color(0xFFF43F5E),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            DiagnosticTelemetryRow(label = "Network SSID", value = activeRun.ssid, icon = Icons.Filled.Wifi)
                            Spacer(modifier = Modifier.height(10.dp))
                            DiagnosticTelemetryRow(label = "Router BSSID", value = activeRun.bssid, icon = Icons.Filled.Adjust)
                            Spacer(modifier = Modifier.height(10.dp))
                            DiagnosticTelemetryRow(
                                label = "RSSI Strength", 
                                value = "${activeRun.signalStrength} dBm (${activeRun.signalQuality})", 
                                icon = Icons.Filled.Sensors,
                                valueColor = if (activeRun.signalStrength >= -60) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                            )
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Gateway & Latency Trace", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                            Spacer(modifier = Modifier.height(12.dp))
                            DiagnosticTelemetryRow(
                                label = "Internal Gateway AP (${activeRun.gatewayIp})", 
                                value = if (activeRun.pingGatewayMs != -1L) "${activeRun.pingGatewayMs} ms" else "Host Unreachable", 
                                icon = Icons.Filled.Router,
                                valueColor = if (activeRun.pingGatewayMs in 1..80) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            DiagnosticTelemetryRow(
                                label = "Outside WAN Web Ping (google.com)", 
                                value = if (activeRun.pingGoogleMs != -1L) "${activeRun.pingGoogleMs} ms" else "DNS Resolution Timed Out", 
                                icon = Icons.Filled.Language,
                                valueColor = if (activeRun.pingGoogleMs in 1..100) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            DiagnosticTelemetryRow(
                                label = "Packet Loss Ratio", 
                                value = "${activeRun.packetLossPercentage}% Loss Checked", 
                                icon = Icons.Filled.QueryStats,
                                valueColor = if (activeRun.packetLossPercentage == 0) Color(0xFF4ADE80) else Color(0xFFF43F5E)
                            )
                        }
                    }

                    // SIGNAL STRENGTH TREND CHART OVER TIME
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Live Signal Strength Trend (dBm)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                            Spacer(modifier = Modifier.height(12.dp))
                            SignalHistoryLineChart(
                                history = signalHistory,
                                modifier = Modifier.fillMaxWidth().height(140.dp)
                            )
                        }
                    }

                    // ADVENT DIAGNOSTIC RESOLUTION CHECKS
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0x3338BDF8)),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Professional Advisory Advice", fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8), fontSize = 14.sp)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = activeRun.suggestions,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xE6F8FAFC),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }

        // ROOM DIAGNOSTIC LOGS REPORT SECTION (HISTORICAL RESULTS)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HISTORICAL METRIC LOGS (${reportHistory.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0x66F8FAFC)
                )
                if (reportHistory.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.clearAllDiagnosticLogs() },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF43F5E)),
                        modifier = Modifier.testTag("clear_all_history_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear All Logs", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (reportHistory.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(40.dp), tint = Color(0x40F8FAFC))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No Diagnostic Reports Exist", style = MaterialTheme.typography.bodySmall, color = Color(0x66F8FAFC))
                    }
                }
            }
        } else {
            items(reportHistory, key = { it.id }) { report ->
                val isExpanded = expandedResultId == report.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onExpandResultId(if (isExpanded) null else report.id) }
                        .testTag("diagnostic_history_card_${report.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isExpanded) Color(0xFF1E2640).copy(alpha = 0.25f) else Color(0xFF111827).copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, if (isExpanded) Color(0x4038BDF8) else Color(0x0EFFF8FAFC))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activeColor = when (report.status) {
                                "Healthy Connection" -> Color(0xFF4ADE80)
                                "Weak Wireless Signal" -> Color(0xFFFBBF24)
                                "High Network Latency" -> Color(0xFFFBBF24)
                                "Packet Loss Warning" -> Color(0xFFFFB224)
                                "No Internet Connection" -> Color(0xFFF43F5E)
                                else -> Color(0xFFF43F5E)
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(activeColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (report.status == "Healthy Connection") Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = activeColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = report.status,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = activeColor
                                )
                                Text(
                                    text = "${report.ssid} • " + DateUtils.getRelativeTimeSpanString(report.timestamp, System.currentTimeMillis(), DateUtils.SECOND_IN_MILLIS),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0x99F8FAFC)
                                )
                            }
                            
                            IconButton(
                                onClick = { viewModel.deleteDiagnosticResult(report.id) },
                                modifier = Modifier.size(28.dp).testTag("delete_history_item_${report.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFF43F5E).copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                Divider(modifier = Modifier.padding(bottom = 8.dp), color = Color(0x0EFFF8FAFC))
                                Text(
                                    text = "METRICS PROFILE AT DIAGNOSIS",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("RSSI", fontSize = 10.sp, color = Color(0x66F8FAFC))
                                        Text("${report.signalStrength} dBm", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Column {
                                        Text("GW Rountrip", fontSize = 10.sp, color = Color(0x66F8FAFC))
                                        Text(if (report.pingGatewayMs != -1L) "${report.pingGatewayMs} ms" else "Timeout", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Column {
                                        Text("WAN Ping", fontSize = 10.sp, color = Color(0x66F8FAFC))
                                        Text(if (report.pingGoogleMs != -1L) "${report.pingGoogleMs} ms" else "Timeout", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    Column {
                                        Text("Packet Loss", fontSize = 10.sp, color = Color(0x66F8FAFC))
                                        Text("${report.packetLossPercentage}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0x3338BDF8), RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Text("SUGGESTED ACTIONS:", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color(0xFF38BDF8))
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(text = report.suggestions, fontSize = 11.sp, color = Color(0xE6F8FAFC), lineHeight = 15.sp)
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
fun DiagnosticTelemetryRow(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(label, fontSize = 9.sp, color = Color(0x66F8FAFC))
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = valueColor)
        }
    }
}

// -------------------------------------------------------------
// TAB CONTENT: WIFI CHANNEL ANALYZER (TAB 1)
// -------------------------------------------------------------

@Composable
fun ChannelTabContent(
    wifiList: List<com.example.scanner.NearbyWifi>,
    viewModel: SurveyViewModel
) {
    var channelBand by remember { mutableStateOf("2.4 GHz") }
    
    val filteredWifi = remember(wifiList, channelBand) {
        if (channelBand == "2.4 GHz") {
            wifiList.filter { it.frequency in 2412..2484 }
        } else {
            wifiList.filter { it.frequency in 5160..5850 }
        }
    }

    val baseChannels = remember(channelBand) {
        if (channelBand == "2.4 GHz") {
            (1..13).toList()
        } else {
            listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)
        }
    }

    val channelApsMap = remember(filteredWifi) {
        filteredWifi.groupBy { it.channel }
    }

    // Congestion calculation algorithm
    val channelCongestionMap = remember(channelApsMap, baseChannels) {
        baseChannels.associateWith { channel ->
            val aps = channelApsMap[channel] ?: emptyList()
            val totalWeight = aps.sumOf { (it.signalStrength + 100).coerceAtLeast(0) }
            val normalizationWeight = 160f // Max weight limit equivalent
            (totalWeight.toFloat() / normalizationWeight * 100f).coerceIn(0f, 100f)
        }
    }

    // Find cleanest channel
    val recChannel = remember(channelCongestionMap, channelBand) {
        if (channelBand == "2.4 GHz") {
            listOf(1, 6, 11).minByOrNull { channelCongestionMap[it] ?: 0f } ?: 1
        } else {
            val targets = listOf(36, 40, 44, 48, 149, 153, 157, 161)
            targets.minByOrNull { channelCongestionMap[it] ?: 0f } ?: 36
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Band selection slider row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1324), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("2.4 GHz", "5 GHz").forEach { band ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (channelBand == band) Color(0xFF38BDF8) else Color.Transparent)
                            .clickable { channelBand = band }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = band,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (channelBand == band) Color(0xFF090D16) else Color(0x66F8FAFC)
                        )
                    }
                }
            }
        }

        // SPECTRUM BAR GRAPH
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Signal Spectrum Congestion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        IconButton(
                            onClick = { viewModel.triggerWifiScan() },
                            modifier = Modifier.size(24.dp).testTag("channel_scan_trigger")
                        ) {
                            Icon(Icons.Filled.Autorenew, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // High fidelity spectrum rendering with vertical columns
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        baseChannels.forEach { channel ->
                            val score = channelCongestionMap[channel] ?: 0f
                            val animatedHeight by animateFloatAsState(
                                targetValue = score / 100f,
                                animationSpec = tween(1200, easing = EaseOutBounce),
                                label = "BarGrow"
                            )
                            val barColor = when {
                                score >= 75 -> Color(0xFFF43F5E) // Red
                                score >= 40 -> Color(0xFFFBBF24) // Gold
                                score > 0 -> Color(0xFF4ADE80) // Green
                                else -> Color(0x1138BDF8) // Idle
                            }
                            
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(horizontal = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .fillMaxHeight(animatedHeight.coerceAtLeast(0.04f))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(barColor, barColor.copy(alpha = 0.3f))
                                            )
                                        )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = channel.toString(),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0x99F8FAFC)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LegendItem(label = "Idle", color = Color(0x3338BDF8))
                        LegendItem(label = "Low", color = Color(0xFF4ADE80))
                        LegendItem(label = "Moderate", color = Color(0xFFFBBF24))
                        LegendItem(label = "Severe", color = Color(0xFFF43F5E))
                    }
                }
            }
        }

        // RECOMMENDATION PANEL
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x334ADE80)),
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.2f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Channel Optimisation Advisor",
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF4ADE80),
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Analyzing nearby networks reveals Channel $recChannel is currently the cleanest available channel on the $channelBand spectrum. Switch your router's wireless interface to Channel $recChannel to boost connection throughput.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xCCF8FAFC),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // CONGESTION DENSITY CARDS LIST BY CHANNEL
        item {
            Text(
                text = "DISCOVERED AP CHANNELS PROFILE",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0x66F8FAFC),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        items(filteredWifi) { nearby ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = nearby.ssid, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                        Text(
                            text = "${nearby.frequency} MHz • ${nearby.securityType} Security",
                            fontSize = 10.sp,
                            color = Color(0x80F8FAFC)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E1324))
                            .padding(vertical = 4.dp, horizontal = 10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("CH", fontSize = 8.sp, color = Color(0x80F8FAFC), fontWeight = FontWeight.Bold)
                            Text(text = nearby.channel.toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, fontSize = 9.sp, color = Color(0x66F8FAFC), fontWeight = FontWeight.Bold)
    }
}

// -------------------------------------------------------------
// TAB CONTENT: INTERNET SPEED TEST (TAB 2)
// -------------------------------------------------------------

@Composable
fun SpeedTabContent(
    speedState: com.example.scanner.SpeedTestState,
    onStartTest: () -> Unit,
    onResetTest: () -> Unit
) {
    val activeSpeed = remember(speedState) {
        when (speedState.phase) {
            com.example.scanner.SpeedTestPhase.DOWNLOAD -> speedState.downloadMbps
            com.example.scanner.SpeedTestPhase.UPLOAD -> speedState.uploadMbps
            else -> 0f
        }
    }

    val maxLimit = 150f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // SPEEDOMETER DIAL WIDGET
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (speedState.phase) {
                            com.example.scanner.SpeedTestPhase.IDLE -> "SPEED TEST PANEL"
                            com.example.scanner.SpeedTestPhase.PING -> "MEASURING WAN LATENCY..."
                            com.example.scanner.SpeedTestPhase.DOWNLOAD -> "TESTING DOWNLOAD LINK..."
                            com.example.scanner.SpeedTestPhase.UPLOAD -> "TESTING UPLOAD LINK..."
                            com.example.scanner.SpeedTestPhase.COMPLETED -> "DOCK SPECTRAL REPORT"
                            else -> "SPEED TEST FAILED"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF38BDF8),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    Box(
                        modifier = Modifier.size(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SpeedometerDial(
                            speed = activeSpeed,
                            maxSpeed = maxLimit,
                            phaseText = speedState.phase.name,
                            modifier = Modifier.fillMaxSize()
                        )
                        
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(modifier = Modifier.height(30.dp))
                            val animatedValue by animateFloatAsState(
                                targetValue = activeSpeed,
                                animationSpec = tween(500),
                                label = "NumSpeed"
                            )
                            Text(
                                text = String.format("%.1f", animatedValue),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = "Mbps",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0x66F8FAFC)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Progress linear status bar
                    if (speedState.phase != com.example.scanner.SpeedTestPhase.IDLE && speedState.phase != com.example.scanner.SpeedTestPhase.COMPLETED && speedState.phase != com.example.scanner.SpeedTestPhase.FAILED) {
                        LinearProgressIndicator(
                            progress = { speedState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = Color(0xFF38BDF8),
                            trackColor = Color(0x1F38BDF8)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (speedState.phase == com.example.scanner.SpeedTestPhase.IDLE || speedState.phase == com.example.scanner.SpeedTestPhase.COMPLETED || speedState.phase == com.example.scanner.SpeedTestPhase.FAILED) {
                            Button(
                                onClick = onStartTest,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                                modifier = Modifier.weight(1f).testTag("trigger_speed_test_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = Color(0xFF090D16))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Network Test", fontWeight = FontWeight.Bold, color = Color(0xFF090D16))
                            }
                        } else {
                            Button(
                                onClick = {},
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0x22F8FAFC)),
                                enabled = false,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF38BDF8))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Running Tests...", color = Color(0x66F8FAFC))
                            }
                        }

                        if (speedState.phase != com.example.scanner.SpeedTestPhase.IDLE) {
                            OutlinedButton(
                                onClick = onResetTest,
                                border = BorderStroke(1.dp, Color(0xFFF43F5E)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Reset", color = Color(0xFFF43F5E), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // METRICS SUMMARY CARDS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpeedGridCard(
                    label = "PING",
                    value = if (speedState.pingMs > 0) "${speedState.pingMs} ms" else "—",
                    icon = Icons.Filled.Language,
                    modifier = Modifier.weight(1f),
                    color = Color(0xFF38BDF8)
                )
                SpeedGridCard(
                    label = "DOWNLOAD",
                    value = if (speedState.downloadMbps > 0) String.format("%.1f Mbps", speedState.downloadMbps) else "—",
                    icon = Icons.Filled.ArrowDownward,
                    modifier = Modifier.weight(1f),
                    color = Color(0xFF4ADE80)
                )
                SpeedGridCard(
                    label = "UPLOAD",
                    value = if (speedState.uploadMbps > 0) String.format("%.1f Mbps", speedState.uploadMbps) else "—",
                    icon = Icons.Filled.ArrowUpward,
                    modifier = Modifier.weight(1f),
                    color = Color(0xFFFBBF24)
                )
            }
        }

        if (speedState.errorMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x33F43F5E)),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "Testing Failure", color = Color(0xFFF43F5E), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(text = speedState.errorMessage, color = Color(0xCCF8FAFC), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedGridCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    color: Color
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = label, fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color(0x66F8FAFC))
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
