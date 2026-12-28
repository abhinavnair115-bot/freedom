package com.freedom.focus

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import com.freedom.focus.ui.screens.BlockerScreen
import com.freedom.focus.ui.screens.HomeScreen
import com.freedom.focus.ui.screens.LaunchScreen
import com.freedom.focus.ui.screens.SettingsScreen
import com.freedom.focus.ui.screens.StatsScreen
import com.freedom.focus.ui.screens.StudyModeScreen
import com.freedom.focus.ui.theme.FreedomTheme

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional permission; timer still works visibly inside app */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val tabs = listOf(
            NavTab("Focus", Icons.Rounded.Timer),
            NavTab("Block", Icons.Rounded.Shield),
            NavTab("Study", Icons.Rounded.PlayCircle),
            NavTab("Stats", Icons.Rounded.BarChart),
            NavTab("Settings", Icons.Rounded.Settings)
        )

        setContent {
            val prefs = FreedomApp.instance.prefs
            val darkTheme by prefs.darkThemeFlow.collectAsState()
            var showLaunch by remember { mutableStateOf(prefs.showLaunchAnimation) }
            var selectedTab by remember { mutableIntStateOf(0) }

            FreedomTheme(darkTheme = darkTheme) {
                AnimatedContent(
                    targetState = showLaunch,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "launch_to_app"
                ) { inLaunch ->
                    if (inLaunch) {
                        LaunchScreen(onFinished = { showLaunch = false })
                    } else {
                        Scaffold(
                            bottomBar = {
                                NavigationBar {
                                    tabs.forEachIndexed { idx, tab ->
                                        NavigationBarItem(
                                            selected = selectedTab == idx,
                                            onClick = { selectedTab = idx },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                when (selectedTab) {
                                    0 -> HomeScreen(
                                        onOpenStudyMode = { selectedTab = 2 },
                                        onOpenSettings = { selectedTab = 4 }
                                    )
                                    1 -> BlockerScreen()
                                    2 -> StudyModeScreen()
                                    3 -> StatsScreen()
                                    4 -> SettingsScreen(onReplayLaunch = { showLaunch = true })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
