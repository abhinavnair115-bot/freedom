package com.freedom.focus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.freedom.focus.FreedomApp
import com.freedom.focus.data.AppInfoEntry
import com.freedom.focus.data.FocusSchedule
import com.freedom.focus.service.UsageStatsHelper
import com.freedom.focus.ui.components.FreedomCard
import com.freedom.focus.ui.components.SectionHeader
import com.freedom.focus.ui.components.StatusPill
import com.freedom.focus.ui.theme.FreedomColors

@Composable
fun BlockerScreen() {
    val context = LocalContext.current
    val app = FreedomApp.instance
    val prefs = app.prefs
    val db = app.db

    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppInfoEntry>>(emptyList()) }
    var blockYtShorts by remember { mutableStateOf(prefs.blockYtShorts) }
    var blockIgReels by remember { mutableStateOf(prefs.blockIgReels) }
    var blockFbReels by remember { mutableStateOf(prefs.blockFbReels) }
    var blockSnap by remember { mutableStateOf(prefs.blockSnapSpotlight) }
    var blockWebsites by remember { mutableStateOf(prefs.blockWebsites) }
    var bankingSafe by remember { mutableStateOf(prefs.bankingSafeMode) }
    var domains by remember { mutableStateOf(prefs.getBlockedDomains().sorted()) }
    var schedules by remember { mutableStateOf(db.getSchedules()) }
    var showAddDomain by remember { mutableStateOf(false) }
    var newDomain by remember { mutableStateOf("") }
    var showAddSchedule by remember { mutableStateOf(false) }
    var schedName by remember { mutableStateOf("Morning Study") }
    var schedStartHour by remember { mutableIntStateOf(6) }
    var schedEndHour by remember { mutableIntStateOf(9) }

    LaunchedEffect(Unit) {
        apps = UsageStatsHelper.getLaunchableApps(context, prefs)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Blocker & Guardrails",
                subtitle = "100% free — block feeds, apps, and sites on your device."
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Apps", "Feeds & Web", "Schedules").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (tab == 0) {
            item {
                FreedomCard(containerColor = FreedomColors.Success.copy(alpha = 0.08f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                label = "UPI & Banking Auto-Yield",
                                icon = Icons.Rounded.Shield,
                                color = FreedomColors.Success
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Paytm, GPay, PhonePe, BHIM & bank apps are automatically excluded so payments never break.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = bankingSafe,
                            onCheckedChange = {
                                bankingSafe = it
                                prefs.bankingSafeMode = it
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = FreedomColors.Success)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text("Search installed apps...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val filtered = apps.filter {
                search.isBlank() || it.label.contains(search, ignoreCase = true)
            }
            items(filtered, key = { it.packageName }) { entry ->
                FreedomCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                entry.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                if (entry.dailyLimitMinutes > 0) "Daily limit: ${entry.dailyLimitMinutes}m"
                                else entry.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Checkbox(
                            checked = entry.isBlocked,
                            onCheckedChange = { checked ->
                                prefs.toggleBlockedApp(entry.packageName)
                                apps = apps.map {
                                    if (it.packageName == entry.packageName) it.copy(isBlocked = checked) else it
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = FreedomColors.Accent)
                        )
                    }
                }
            }
        } else if (tab == 1) {
            item {
                FreedomCard {
                    Text("Short-Form Feed Blocking (Free)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    ToggleRow("YouTube Shorts", "Keep lectures & search, block Shorts feed", blockYtShorts) {
                        blockYtShorts = it; prefs.blockYtShorts = it
                    }
                    ToggleRow("Instagram Reels", "Auto-back out of Reels while keeping DMs", blockIgReels) {
                        blockIgReels = it; prefs.blockIgReels = it
                    }
                    ToggleRow("Facebook Reels", "Blocks Reels viewer", blockFbReels) {
                        blockFbReels = it; prefs.blockFbReels = it
                    }
                    ToggleRow("Snapchat Spotlight", "Blocks Spotlight feed", blockSnap) {
                        blockSnap = it; prefs.blockSnapSpotlight = it
                    }
                }
            }
            item {
                FreedomCard {
                    ToggleRow(
                        "Browser Website Blocking",
                        "Active during focus sessions & schedules (auto-yields on banking apps)",
                        blockWebsites
                    ) {
                        blockWebsites = it; prefs.blockWebsites = it
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Blocked Domains (${domains.size})", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showAddDomain = true }) {
                            Icon(Icons.Rounded.Add, null)
                            Text("Add")
                        }
                    }
                    domains.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d, style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = {
                                val next = domains.filterNot { it == d }.toSet()
                                prefs.setBlockedDomains(next)
                                domains = next.sorted()
                            }) {
                                Icon(Icons.Rounded.Delete, "Remove domain", tint = FreedomColors.Muted)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                FreedomCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recurring Study Schedules", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showAddSchedule = true }) {
                            Icon(Icons.Rounded.Add, null)
                            Text("New")
                        }
                    }
                    Text(
                        "Automatically blocks selected apps during these daily windows.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (schedules.isEmpty()) {
                item {
                    FreedomCard {
                        Text(
                            "No schedules yet. Tap New to auto-block distracting apps every morning or evening.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(schedules, key = { it.id }) { sc ->
                FreedomCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sc.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "%02d:%02d – %02d:%02d · Daily".format(
                                    sc.startMinuteOfDay / 60, sc.startMinuteOfDay % 60,
                                    sc.endMinuteOfDay / 60, sc.endMinuteOfDay % 60
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sc.enabled,
                            onCheckedChange = {
                                db.toggleSchedule(sc.id, it)
                                schedules = db.getSchedules()
                            }
                        )
                        IconButton(onClick = {
                            db.deleteSchedule(sc.id)
                            schedules = db.getSchedules()
                        }) {
                            Icon(Icons.Rounded.Delete, "Delete schedule", tint = FreedomColors.Muted)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddDomain) {
        AlertDialog(
            onDismissRequest = { showAddDomain = false },
            title = { Text("Block a Website") },
            text = {
                OutlinedTextField(
                    value = newDomain,
                    onValueChange = { newDomain = it },
                    placeholder = { Text("e.g. reddit.com") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newDomain.isNotBlank()) {
                        val next = (domains + newDomain.trim().lowercase()).toSet()
                        prefs.setBlockedDomains(next)
                        domains = prefs.getBlockedDomains().sorted()
                        newDomain = ""
                    }
                    showAddDomain = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDomain = false }) { Text("Cancel") } }
        )
    }

    if (showAddSchedule) {
        AlertDialog(
            onDismissRequest = { showAddSchedule = false },
            title = { Text("New Daily Schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = schedName,
                        onValueChange = { schedName = it },
                        label = { Text("Name") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = schedStartHour.toString(),
                            onValueChange = { schedStartHour = it.toIntOrNull()?.coerceIn(0, 23) ?: schedStartHour },
                            label = { Text("Start hr (0–23)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = schedEndHour.toString(),
                            onValueChange = { schedEndHour = it.toIntOrNull()?.coerceIn(0, 23) ?: schedEndHour },
                            label = { Text("End hr (0–23)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    db.addSchedule(
                        FocusSchedule(
                            name = schedName.ifBlank { "Study Window" },
                            startMinuteOfDay = schedStartHour * 60,
                            endMinuteOfDay = schedEndHour * 60,
                            daysMask = 0b1111111,
                            enabled = true
                        )
                    )
                    schedules = db.getSchedules()
                    showAddSchedule = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSchedule = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = FreedomColors.AccentText,
                checkedTrackColor = FreedomColors.Accent
            )
        )
    }
}
