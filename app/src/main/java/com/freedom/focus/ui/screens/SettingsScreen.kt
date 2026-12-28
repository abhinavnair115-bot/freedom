package com.freedom.focus.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.freedom.focus.BuildConfig
import com.freedom.focus.FreedomApp
import com.freedom.focus.service.UsageStatsHelper
import com.freedom.focus.ui.components.FreedomCard
import com.freedom.focus.ui.components.SectionHeader
import com.freedom.focus.ui.components.StatusPill
import com.freedom.focus.ui.theme.FreedomColors

@Composable
fun SettingsScreen(
    onReplayLaunch: () -> Unit
) {
    val context = LocalContext.current
    val app = FreedomApp.instance
    val prefs = app.prefs
    val darkTheme by prefs.darkThemeFlow.collectAsState()

    var a11y by remember { mutableStateOf(false) }
    var usage by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(false) }
    var showLaunchAnim by remember { mutableStateOf(prefs.showLaunchAnimation) }
    var confirmReset by remember { mutableStateOf(false) }

    fun refreshPerms() {
        a11y = UsageStatsHelper.isAccessibilityEnabled(context)
        usage = UsageStatsHelper.hasUsageAccess(context)
        overlay = UsageStatsHelper.hasOverlayPermission(context)
    }

    LaunchedEffect(Unit) { refreshPerms() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "Settings & Privacy",
            subtitle = "Transparent permissions. Zero ads. Zero telemetry. MIT Licensed."
        )

        // Privacy pledge
        FreedomCard(containerColor = FreedomColors.Success.copy(alpha = 0.08f)) {
            StatusPill(
                label = "Privacy & Banking Guarantee",
                icon = Icons.Rounded.Lock,
                color = FreedomColors.Success
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "• 0 ad SDKs, 0 analytics, 0 billing, 0 accounts required.\n" +
                    "• Accessibility data is processed 100% locally and never leaves your phone.\n" +
                    "• Automatically yields on Paytm, GPay, PhonePe, BHIM & banking apps.\n" +
                    "• Never locks out device Settings or Emergency dialer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Permissions
        FreedomCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Optional Permissions", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { refreshPerms() }) { Text("Refresh") }
            }
            PermissionRow(
                title = "Accessibility (Focus Guard)",
                desc = "Needed to block chosen apps, Reels/Shorts, and optional websites.",
                granted = a11y
            ) {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            PermissionRow(
                title = "Usage Access",
                desc = "Shows today's app screen time & enforces daily limits.",
                granted = usage
            ) {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            PermissionRow(
                title = "Display Over Other Apps",
                desc = "Helps show the calm focus shield reliably on Android 12+.",
                granted = overlay
            ) {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        }

        // Appearance & Launch Animation
        FreedomCard {
            Text("Experience", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dark Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("High-contrast night palette (WCAG AAA)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = darkTheme,
                    onCheckedChange = { prefs.setDarkTheme(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = FreedomColors.Accent)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Interactive Launch Animation", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Always skippable in 1 tap", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = showLaunchAnim,
                    onCheckedChange = {
                        showLaunchAnim = it
                        prefs.showLaunchAnimation = it
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = FreedomColors.Accent)
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onReplayLaunch,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, null)
                Text("Preview Launch Animation")
            }
        }

        // Open source & About
        FreedomCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, null, tint = FreedomColors.Accent)
                Text(
                    "  Freedom v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Free & open-source under the MIT License. Built clean-room with zero payment tiers, zero ads, and full student privacy.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/abhinavnair115-bot/freedom"))
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                Text("  View Source Code on GitHub")
            }
        }

        // Reset local data
        OutlinedButton(
            onClick = { confirmReset = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = FreedomColors.Danger)
        ) {
            Icon(Icons.Rounded.DeleteForever, null)
            Text("  Reset All Local Data")
        }
        Spacer(Modifier.height(14.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all local data?") },
            text = { Text("This clears all saved study sessions, schedules, and blocked app choices. Export a backup in Stats first if you want to keep your history.") },
            confirmButton = {
                TextButton(onClick = {
                    app.db.clearAllData()
                    prefs.clearAllPreferences()
                    confirmReset = false
                }) { Text("Reset", color = FreedomColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    desc: String,
    granted: Boolean,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) FreedomColors.Success else FreedomColors.Secondary
            )
            Column(modifier = Modifier.padding(start = 10.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(desc, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = onOpen) {
            Text(if (granted) "Manage" else "Allow", color = FreedomColors.Accent)
        }
    }
}
