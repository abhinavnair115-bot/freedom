package com.freedom.focus.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freedom.focus.FreedomApp
import com.freedom.focus.MainActivity
import com.freedom.focus.data.SessionPhase
import com.freedom.focus.data.TimerMode
import com.freedom.focus.service.FocusForegroundService
import com.freedom.focus.ui.theme.FreedomColors
import com.freedom.focus.ui.theme.FreedomTheme
import kotlinx.coroutines.delay

/**
 * Clean, calm, non-trapping shield screen shown when a blocked app/site is opened.
 */
class BlockOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "Focus session active"
        val blockedPkg = intent.getStringExtra(EXTRA_PACKAGE) ?: ""
        val appLabel = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(blockedPkg, 0)).toString()
        }.getOrDefault(blockedPkg.substringAfterLast('.'))

        setContent {
            val prefs = FreedomApp.instance.prefs
            FreedomTheme(darkTheme = prefs.isDarkTheme()) {
                val session = remember { prefs.loadSession() }
                var remainingMs by remember {
                    mutableLongStateOf(
                        if (session.phase == SessionPhase.FOCUSING && session.mode != TimerMode.STOPWATCH)
                            (session.endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                        else 0L
                    )
                }

                LaunchedEffect(Unit) {
                    while (true) {
                        val s = prefs.loadSession()
                        if (s.phase == SessionPhase.FOCUSING && s.mode != TimerMode.STOPWATCH) {
                            remainingMs = (s.endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                            if (remainingMs <= 0L) finish()
                        }
                        delay(1000L)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = FreedomColors.Accent,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "$appLabel is paused",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (remainingMs > 0L) {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            text = FocusForegroundService.formatMs(remainingMs),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold,
                            color = FreedomColors.Accent
                        )
                        Text(
                            text = "left in your session",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(36.dp))
                    Button(
                        onClick = {
                            startActivity(Intent(this@BlockOverlayActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            })
                            finish()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FreedomColors.Accent)
                    ) {
                        Text("Back to Study", color = FreedomColors.AccentText, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            startActivity(Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                            finish()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Go to Home Screen")
                    }
                    if (session.strictMode) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Strict Mode is on — UPI & banking apps always stay accessible.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_REASON = "extra_reason"
    }
}
