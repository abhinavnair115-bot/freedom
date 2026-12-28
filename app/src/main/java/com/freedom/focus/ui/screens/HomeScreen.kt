package com.freedom.focus.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freedom.focus.FreedomApp
import com.freedom.focus.data.SessionPhase
import com.freedom.focus.data.TimerMode
import com.freedom.focus.service.FocusForegroundService
import com.freedom.focus.service.UsageStatsHelper
import com.freedom.focus.ui.components.FreedomCard
import com.freedom.focus.ui.components.StatusPill
import com.freedom.focus.ui.theme.FreedomColors
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    onOpenStudyMode: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val app = FreedomApp.instance
    val prefs = app.prefs
    val db = app.db

    val session by prefs.sessionFlow.collectAsState()
    val blockedApps by prefs.blockedAppsFlow.collectAsState()

    var selectedMode by remember { mutableStateOf(TimerMode.FOCUS) }
    var focusMinutes by remember { mutableIntStateOf(prefs.defaultFocusMinutes) }
    var breakMinutes by remember { mutableIntStateOf(prefs.defaultBreakMinutes) }
    var pomodoroRounds by remember { mutableIntStateOf(4) }
    var tags by remember { mutableStateOf(prefs.getTags()) }
    var selectedTag by remember { mutableStateOf(tags.firstOrNull() ?: "Deep Study") }
    var strictMode by remember { mutableStateOf(false) }
    var showAddTag by remember { mutableStateOf(false) }
    var newTagText by remember { mutableStateOf("") }
    var todayMinutes by remember { mutableIntStateOf(db.getTodayMinutes()) }
    var streakDays by remember { mutableIntStateOf(db.getCurrentStreakDays()) }
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var a11yEnabled by remember { mutableStateOf(UsageStatsHelper.isAccessibilityEnabled(context)) }

    LaunchedEffect(session.phase) {
        todayMinutes = db.getTodayMinutes()
        streakDays = db.getCurrentStreakDays()
        a11yEnabled = UsageStatsHelper.isAccessibilityEnabled(context)
    }

    LaunchedEffect(session.phase, session.endElapsedMs) {
        while (session.phase == SessionPhase.FOCUSING || session.phase == SessionPhase.BREAK) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(500L)
        }
    }

    val isSessionVisible = session.phase == SessionPhase.FOCUSING ||
        session.phase == SessionPhase.BREAK ||
        session.phase == SessionPhase.PAUSED ||
        session.phase == SessionPhase.COMPLETED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Freedom",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Today: ${todayMinutes}m focused · ${streakDays}d streak",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = if (prefs.bankingSafeMode) "UPI Safe" else "Guard",
                icon = Icons.Rounded.Shield,
                color = if (a11yEnabled) FreedomColors.Success else FreedomColors.Secondary
            )
        }

        if (!a11yEnabled) {
            FreedomCard(containerColor = FreedomColors.Secondary.copy(alpha = 0.10f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = FreedomColors.Secondary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "Focus Guard is off",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                "Timer works now. Enable Guard to block apps & Shorts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text("Enable", color = FreedomColors.Secondary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        AnimatedContent(targetState = isSessionVisible, label = "session_switch") { active ->
            if (active) {
                ActiveSessionCard(
                    phase = session.phase,
                    mode = session.mode,
                    tag = session.tag,
                    strictMode = session.strictMode,
                    round = session.pomodoroRound,
                    totalRounds = session.pomodoroTotalRounds,
                    displayMs = when {
                        session.phase == SessionPhase.COMPLETED -> 0L
                        session.phase == SessionPhase.PAUSED && session.mode == TimerMode.STOPWATCH -> session.pausedElapsedSoFarMs
                        session.phase == SessionPhase.PAUSED -> session.pausedRemainingMs
                        session.mode == TimerMode.STOPWATCH -> (nowElapsed - session.startElapsedMs).coerceAtLeast(0L)
                        else -> (session.endElapsedMs - nowElapsed).coerceAtLeast(0L)
                    },
                    progress = when {
                        session.phase == SessionPhase.COMPLETED -> 1f
                        session.mode == TimerMode.STOPWATCH -> 0.72f
                        session.phase == SessionPhase.BREAK -> {
                            val rem = (session.endElapsedMs - nowElapsed).coerceAtLeast(0L)
                            1f - (rem.toFloat() / session.breakDurationMs.coerceAtLeast(1L))
                        }
                        session.phase == SessionPhase.PAUSED -> {
                            1f - (session.pausedRemainingMs.toFloat() / session.durationMs.coerceAtLeast(1L))
                        }
                        else -> {
                            val rem = (session.endElapsedMs - nowElapsed).coerceAtLeast(0L)
                            1f - (rem.toFloat() / session.durationMs.coerceAtLeast(1L))
                        }
                    },
                    onPause = { FocusForegroundService.sendAction(context, FocusForegroundService.ACTION_PAUSE) },
                    onResume = { FocusForegroundService.sendAction(context, FocusForegroundService.ACTION_RESUME) },
                    onSkipBreak = { FocusForegroundService.sendAction(context, FocusForegroundService.ACTION_SKIP_BREAK) },
                    onStop = { FocusForegroundService.sendAction(context, FocusForegroundService.ACTION_STOP) },
                    onDone = { prefs.resetSession() },
                    onOpenStudyMode = onOpenStudyMode
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Mode selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimerMode.values().forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.label) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FreedomColors.Accent.copy(alpha = 0.2f),
                                    selectedLabelColor = FreedomColors.Accent
                                )
                            )
                        }
                    }

                    // Radial timer setup card
                    FreedomCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (selectedMode == TimerMode.STOPWATCH) "Count Up" else "${focusMinutes}:00",
                                fontSize = 52.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = when (selectedMode) {
                                    TimerMode.FOCUS -> "Monotonic clock-tamper-proof timer"
                                    TimerMode.POMODORO -> "$pomodoroRounds rounds · ${breakMinutes}m breaks"
                                    TimerMode.STOPWATCH -> "Open-ended deep focus tracking"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (selectedMode != TimerMode.STOPWATCH) {
                                Spacer(Modifier.height(14.dp))
                                Slider(
                                    value = focusMinutes.toFloat(),
                                    onValueChange = {
                                        focusMinutes = (it.toInt() / 5) * 5
                                        if (focusMinutes < 5) focusMinutes = 5
                                    },
                                    valueRange = 5f..180f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = FreedomColors.Accent,
                                        activeTrackColor = FreedomColors.Accent
                                    )
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(25, 45, 60, 90, 120).forEach { mins ->
                                        FilterChip(
                                            selected = focusMinutes == mins,
                                            onClick = { focusMinutes = mins },
                                            label = { Text("${mins}m") }
                                        )
                                    }
                                }
                            }

                            if (selectedMode == TimerMode.POMODORO) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Break: ${breakMinutes}m", style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(5, 10, 15).forEach { b ->
                                            FilterChip(
                                                selected = breakMinutes == b,
                                                onClick = { breakMinutes = b },
                                                label = { Text("${b}m") }
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Rounds: $pomodoroRounds", style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(2, 4, 6).forEach { r ->
                                            FilterChip(
                                                selected = pomodoroRounds == r,
                                                onClick = { pomodoroRounds = r },
                                                label = { Text("$r") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Subject tags
                    FreedomCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Subject / Tag", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showAddTag = true }) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tags.forEach { t ->
                                FilterChip(
                                    selected = selectedTag == t,
                                    onClick = { selectedTag = t },
                                    label = { Text(t) }
                                )
                            }
                        }
                    }

                    // Strict Mode toggle
                    FreedomCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = if (strictMode) FreedomColors.Secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Strict Mode", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "Hides Pause until time ends. Free forever — UPI & banking always stay open.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = strictMode,
                                onCheckedChange = { strictMode = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = FreedomColors.AccentText,
                                    checkedTrackColor = FreedomColors.Secondary
                                )
                            )
                        }
                    }

                    // Start CTA
                    Button(
                        onClick = {
                            prefs.defaultFocusMinutes = focusMinutes
                            prefs.defaultBreakMinutes = breakMinutes
                            FocusForegroundService.startSession(
                                context = context,
                                mode = selectedMode,
                                durationMinutes = focusMinutes,
                                breakMinutes = breakMinutes,
                                tag = selectedTag,
                                strictMode = strictMode,
                                pomodoroRounds = pomodoroRounds
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FreedomColors.Accent)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = FreedomColors.AccentText)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Start ${selectedMode.label} (${blockedApps.size} apps guarded)",
                            color = FreedomColors.AccentText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Quick shortcut into lecture YouTube Study Mode
                    OutlinedButton(
                        onClick = onOpenStudyMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.PlayCircle, null, tint = FreedomColors.Accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Open YouTube Study Mode (No Shorts)")
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showAddTag) {
        AlertDialog(
            onDismissRequest = { showAddTag = false },
            title = { Text("New Study Tag") },
            text = {
                OutlinedTextField(
                    value = newTagText,
                    onValueChange = { newTagText = it },
                    placeholder = { Text("e.g. Organic Chemistry") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newTagText.isNotBlank()) {
                        prefs.addTag(newTagText)
                        tags = prefs.getTags()
                        selectedTag = newTagText.trim()
                        newTagText = ""
                    }
                    showAddTag = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTag = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ActiveSessionCard(
    phase: SessionPhase,
    mode: TimerMode,
    tag: String,
    strictMode: Boolean,
    round: Int,
    totalRounds: Int,
    displayMs: Long,
    progress: Float,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkipBreak: () -> Unit,
    onStop: () -> Unit,
    onDone: () -> Unit,
    onOpenStudyMode: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "ring_progress"
    )
    val ringColor = when (phase) {
        SessionPhase.BREAK -> FreedomColors.Secondary
        SessionPhase.COMPLETED -> FreedomColors.Success
        else -> FreedomColors.Accent
    }

    FreedomCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusPill(
                label = when (phase) {
                    SessionPhase.BREAK -> "Break · Round $round/$totalRounds"
                    SessionPhase.PAUSED -> "Paused"
                    SessionPhase.COMPLETED -> "Completed"
                    else -> if (mode == TimerMode.POMODORO) "Round $round/$totalRounds · $tag" else tag
                },
                icon = if (phase == SessionPhase.COMPLETED) Icons.Rounded.CheckCircle else Icons.Rounded.Timer,
                color = ringColor
            )
            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 16.dp.toPx()
                    val diameter = size.minDimension - stroke
                    val tl = Offset(stroke / 2f, stroke / 2f)
                    drawArc(
                        color = FreedomColors.Border,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = tl,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = tl,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (phase == SessionPhase.COMPLETED) "Done!" else FocusForegroundService.formatMs(displayMs),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (strictMode && phase == SessionPhase.FOCUSING) {
                        Text(
                            text = "Strict Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = FreedomColors.Secondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))

            when (phase) {
                SessionPhase.COMPLETED -> {
                    Button(
                        onClick = onDone,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FreedomColors.Success)
                    ) {
                        Text("Back to Hub", color = FreedomColors.AccentText, fontWeight = FontWeight.Bold)
                    }
                }
                SessionPhase.BREAK -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSkipBreak,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FreedomColors.Accent)
                        ) {
                            Icon(Icons.Rounded.SkipNext, null, tint = FreedomColors.AccentText)
                            Spacer(Modifier.width(4.dp))
                            Text("Next Round", color = FreedomColors.AccentText, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onStop, shape = RoundedCornerShape(14.dp)) {
                            Text("End")
                        }
                    }
                }
                SessionPhase.PAUSED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onResume,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FreedomColors.Accent)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = FreedomColors.AccentText)
                            Spacer(Modifier.width(4.dp))
                            Text("Resume", color = FreedomColors.AccentText, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onStop, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Stop, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Finish")
                        }
                    }
                }
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!strictMode) {
                            OutlinedButton(onClick = onPause, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Pause, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Pause")
                            }
                            OutlinedButton(onClick = onStop, shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Rounded.Stop, null)
                                Spacer(Modifier.width(4.dp))
                                Text("End")
                            }
                        } else {
                            StatusPill(
                                label = "Locked until timer hits 00:00",
                                icon = Icons.Rounded.Lock,
                                color = FreedomColors.Secondary
                            )
                        }
                    }
                }
            }

            if (phase == SessionPhase.FOCUSING) {
                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onOpenStudyMode) {
                    Icon(Icons.Rounded.PlayCircle, null, tint = FreedomColors.Accent)
                    Spacer(Modifier.width(6.dp))
                    Text("Watch Lecture in Study Mode", color = FreedomColors.Accent)
                }
            }
        }
    }
}
