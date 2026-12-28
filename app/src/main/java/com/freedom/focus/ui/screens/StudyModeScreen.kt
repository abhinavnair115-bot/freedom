package com.freedom.focus.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.freedom.focus.FreedomApp
import com.freedom.focus.data.FreedomDatabase
import com.freedom.focus.ui.components.FreedomCard
import com.freedom.focus.ui.components.SectionHeader
import com.freedom.focus.ui.theme.FreedomColors

/**
 * Lecture-grade YouTube Study Mode (fixing top complaints from replica/fixes.md):
 * - Free (never paywalled)
 * - Dedicated -10s / Play-Pause / +10s buttons for long coaching lectures
 * - Playback speed selector (0.75x, 1x, 1.25x, 1.5x, 2x)
 * - Strips Shorts shelves, reels tabs, and distracting home feed recommendations
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudyModeScreen() {
    val db = FreedomApp.instance.db
    var channels by remember { mutableStateOf(db.getChannels()) }
    var activeUrl by remember { mutableStateOf<String?>(null) }
    var searchInput by remember { mutableStateOf("") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var isPlaying by remember { mutableStateOf(true) }
    var showAddChannel by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    var newSubject by remember { mutableStateOf("") }

    fun injectCleanCssAndJs(wv: WebView?) {
        val js = """
            (function() {
                if (window.location.pathname.indexOf('/shorts') === 0) {
                    window.location.replace('https://m.youtube.com/results?search_query=lecture');
                    return;
                }
                var style = document.getElementById('freedom-study-css');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'freedom-study-css';
                    style.innerHTML = `
                        ytm-pivot-bar-item-renderer:nth-child(2),
                        ytm-reel-shelf-renderer,
                        ytm-rich-section-renderer,
                        ytm-shorts-lockup-view-model,
                        ytm-item-section-renderer[section-identifier="related-items"],
                        .reel-shelf-items,
                        a[href^="/shorts"] { display: none !important; }
                        video { object-fit: contain !important; width: 100% !important; }
                    `;
                    document.head.appendChild(style);
                }
            })();
        """.trimIndent()
        wv?.evaluateJavascript(js, null)
    }

    fun videoCommand(jsBody: String) {
        webViewRef?.evaluateJavascript(
            "(function(){ var v=document.querySelector('video'); if(v){ $jsBody } })();",
            null
        )
    }

    if (activeUrl == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "YouTube Study Mode",
                subtitle = "Free lecture player with -10s/+10s skip, speed & zero Shorts."
            )
            OutlinedTextField(
                value = searchInput,
                onValueChange = { searchInput = it },
                placeholder = { Text("Search lecture or paste YouTube URL...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(onClick = {
                        if (searchInput.isNotBlank()) {
                            activeUrl = FreedomDatabase.normalizeYoutubeUrl(searchInput)
                        }
                    }) {
                        Icon(Icons.Rounded.Search, "Open lecture", tint = FreedomColors.Accent)
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Whitelisted Channels", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddChannel = true }) {
                    Icon(Icons.Rounded.Add, null)
                    Text("Add Channel")
                }
            }
            channels.forEach { ch ->
                FreedomCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                ch.subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = FreedomColors.Accent
                            )
                        }
                        TextButton(onClick = { activeUrl = ch.url }) {
                            Text("Open", color = FreedomColors.Accent, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = {
                            db.deleteChannel(ch.id)
                            channels = db.getChannels()
                        }) {
                            Icon(Icons.Rounded.Close, "Remove", tint = FreedomColors.Muted)
                        }
                    }
                }
            }
        }
    } else {
        BackHandler(enabled = true) {
            if (webViewRef?.canGoBack() == true) webViewRef?.goBack()
            else activeUrl = null
        }
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact lecture top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (webViewRef?.canGoBack() == true) webViewRef?.goBack()
                    else activeUrl = null
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                }
                Text(
                    "Study Mode · Shorts Blocked",
                    style = MaterialTheme.typography.titleMedium,
                    color = FreedomColors.Accent,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { activeUrl = null }) {
                    Text("Channels")
                }
            }

            // Full-bleed responsive WebView (works cleanly on phones & tablets)
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme = uri.scheme?.lowercase() ?: return true
                                if (scheme != "https") return true
                                val host = uri.host?.lowercase()?.removePrefix("www.") ?: return true
                                if (host !in FreedomDatabase.ALLOWED_YOUTUBE_HOSTS) return true
                                if (uri.path?.startsWith("/shorts") == true) return true
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                injectCleanCssAndJs(view)
                            }

                            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                injectCleanCssAndJs(view)
                            }
                        }
                        webViewRef = this
                        loadUrl(activeUrl!!)
                    }
                },
                update = { wv ->
                    if (wv.url == null) wv.loadUrl(activeUrl!!)
                }
            )

            // Dedicated lecture control bar (-10s, Play/Pause, +10s, Speed)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { videoCommand("v.currentTime = Math.max(0, v.currentTime - 10);") }) {
                            Icon(Icons.Rounded.Replay10, "Rewind 10s", tint = FreedomColors.Text)
                        }
                        IconButton(onClick = {
                            if (isPlaying) {
                                videoCommand("v.pause();")
                            } else {
                                videoCommand("v.play();")
                            }
                            isPlaying = !isPlaying
                        }) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                "Play or Pause",
                                tint = FreedomColors.Accent
                            )
                        }
                        IconButton(onClick = { videoCommand("v.currentTime = v.currentTime + 10;") }) {
                            Icon(Icons.Rounded.Forward10, "Forward 10s", tint = FreedomColors.Text)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, null, tint = FreedomColors.Muted)
                            Spacer(Modifier.width(4.dp))
                            Text("${playbackSpeed}x", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                            FilterChip(
                                selected = playbackSpeed == spd,
                                onClick = {
                                    playbackSpeed = spd
                                    videoCommand("v.playbackRate = $spd;")
                                },
                                label = { Text("${spd}x") }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddChannel) {
        AlertDialog(
            onDismissRequest = { showAddChannel = false },
            title = { Text("Add Whitelisted Channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Channel Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("Handle (@channel) or URL") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newSubject,
                        onValueChange = { newSubject = it },
                        label = { Text("Subject") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank() && newUrl.isNotBlank()) {
                        db.addChannel(newName, newUrl, newSubject)
                        channels = db.getChannels()
                        newName = ""; newUrl = ""; newSubject = ""
                    }
                    showAddChannel = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddChannel = false }) { Text("Cancel") } }
        )
    }
}
