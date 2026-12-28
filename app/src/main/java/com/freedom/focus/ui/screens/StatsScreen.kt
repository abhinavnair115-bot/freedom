package com.freedom.focus.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freedom.focus.FreedomApp
import com.freedom.focus.data.BackupManager
import com.freedom.focus.service.UsageStatsHelper
import com.freedom.focus.ui.components.FreedomCard
import com.freedom.focus.ui.components.SectionHeader
import com.freedom.focus.ui.theme.FreedomColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen() {
    val context = LocalContext.current
    val app = FreedomApp.instance
    val db = app.db
    val prefs = app.prefs

    var refreshKey by remember { mutableIntStateOf(0) }
    val todayMins = remember(refreshKey) { db.getTodayMinutes() }
    val totalMins = remember(refreshKey) { db.getTotalMinutes() }
    val streakDays = remember(refreshKey) { db.getCurrentStreakDays() }
    val last7Days = remember(refreshKey) { db.getLast7Days() }
    val subjects = remember(refreshKey) { db.getSubjectBreakdown() }
    val appUsage = remember(refreshKey) { UsageStatsHelper.getTopAppsToday(context, 8) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val payload = BackupManager.exportJson(db, prefs)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            }
            backupStatus = "Backup saved locally."
            Toast.makeText(context, "Freedom backup exported!", Toast.LENGTH_SHORT).show()
        }.onFailure {
            backupStatus = "Export failed: ${it.localizedMessage}"
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val json = context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                require(bytes.size <= 5 * 1024 * 1024) { "Backup file too large (max 5 MB)" }
                String(bytes, Charsets.UTF_8)
            } ?: error("Could not read file")
            val (sCount, cCount) = BackupManager.importJson(json, db, prefs)
            refreshKey++
            backupStatus = "Restored $sCount sessions & $cCount channels."
            Toast.makeText(context, backupStatus, Toast.LENGTH_SHORT).show()
        }.onFailure {
            backupStatus = "Import failed: ${it.localizedMessage}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Insights & Backup",
            subtitle = "All study history stays on your device — export anytime."
        )

        // KPI row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiBox("Today", formatHoursMinutes(todayMins), Modifier.weight(1f))
            KpiBox("Total", formatHoursMinutes(totalMins), Modifier.weight(1f))
            KpiBox("Streak", "${streakDays}d", Modifier.weight(1f))
        }

        // 7-day Canvas bar chart
        FreedomCard {
            Text("Last 7 Days", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            val maxMin = (last7Days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(30)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val barCount = last7Days.size.coerceAtLeast(1)
                val slotW = size.width / barCount
                val barW = slotW * 0.54f
                last7Days.forEachIndexed { i, day ->
                    val frac = day.minutes.toFloat() / maxMin.toFloat()
                    val h = (size.height - 16f) * frac.coerceIn(0.04f, 1f)
                    val x = i * slotW + (slotW - barW) / 2f
                    val y = size.height - h
                    drawRoundRect(
                        color = if (day.minutes > 0) FreedomColors.Accent else FreedomColors.Border,
                        topLeft = Offset(x, y),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                last7Days.forEach { d ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d.dayLabel, style = MaterialTheme.typography.labelMedium, color = FreedomColors.Muted)
                        Text("${d.minutes}m", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Subject breakdown
        FreedomCard {
            Text("By Subject", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (subjects.isEmpty()) {
                Text(
                    "Finish a focus session to see subject breakdown here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val total = subjects.sumOf { it.second }.coerceAtLeast(1)
                subjects.take(6).forEach { (tag, mins) ->
                    val pct = mins.toFloat() / total.toFloat()
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(tag, style = MaterialTheme.typography.bodyMedium)
                            Text(formatHoursMinutes(mins), style = MaterialTheme.typography.labelMedium, color = FreedomColors.Accent)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = FreedomColors.Accent,
                            trackColor = FreedomColors.Border
                        )
                    }
                }
            }
        }

        // Device Screen Time (requires Usage Access)
        FreedomCard {
            Text("Today's Screen Time", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            if (appUsage.isEmpty()) {
                Text(
                    "Enable Usage Access in Settings to view app screen-time stats (stays 100% local).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                appUsage.forEach { st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(st.label, style = MaterialTheme.typography.bodyMedium)
                        Text("${st.foregroundMinutes}m", style = MaterialTheme.typography.labelMedium, color = FreedomColors.Secondary)
                    }
                }
            }
        }

        // Backup & Restore (so progress is never lost on reinstall!)
        FreedomCard {
            Text("Local Backup & Restore", style = MaterialTheme.typography.titleMedium)
            Text(
                "Never lose study history when switching phones or reinstalling.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("freedom-backup-$stamp.json")
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FreedomColors.Accent)
                ) {
                    Icon(Icons.Rounded.Download, null, tint = FreedomColors.AccentText)
                    Spacer(Modifier.width(6.dp))
                    Text("Export", color = FreedomColors.AccentText, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Upload, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
            backupStatus?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = FreedomColors.Success)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun KpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    FreedomCard(modifier = modifier) {
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = FreedomColors.Accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatHoursMinutes(mins: Int): String =
    if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"
