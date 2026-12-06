package com.tharun.mymusic.feature.settings

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tharun.mymusic.core.theme.AccentPrimary
import com.tharun.mymusic.data.remote.youtube.YouTubeAccountAuthHelper

private const val YOUTUBE_MUSIC_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private const val WEBVIEW_CHROME_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeAccountLoginDialog(
    onDismiss: () -> Unit,
    onAccountCaptured: (cookie: String, visitorData: String) -> Unit
) {
    var isPageLoading by remember { mutableStateOf(true) }
    var showManualCookieMode by remember { mutableStateOf(false) }
    var manualCookieInput by remember { mutableStateOf("") }
    var hasCaptured by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun captureFromCookieManager(view: WebView?) {
        if (hasCaptured) return
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val ytMusicCookies = cookieManager.getCookie("https://music.youtube.com").orEmpty()
        val ytCookies = cookieManager.getCookie("https://www.youtube.com").orEmpty()
        val combinedCookie = ytMusicCookies.ifBlank { ytCookies }

        if (YouTubeAccountAuthHelper.hasValidSessionCookie(combinedCookie)) {
            hasCaptured = true
            if (view != null) {
                view.evaluateJavascript("(function(){try{return window.ytcfg && window.ytcfg.get('VISITOR_DATA') || '';}catch(e){return '';}})()") { result ->
                    val visitor = result?.trim()?.trim('"')?.takeUnless { it == "null" } ?: ""
                    onAccountCaptured(combinedCookie, visitor)
                }
            } else {
                onAccountCaptured(combinedCookie, "")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Link YouTube Account",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Sign in to sync your YouTube Music taste & history",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (showManualCookieMode) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Paste YouTube Music Cookie",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Open music.youtube.com in your browser while signed in, copy the Cookie request header (must include SAPISID), and paste it below.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        OutlinedTextField(
                            value = manualCookieInput,
                            onValueChange = { manualCookieInput = it },
                            label = { Text("Cookie Header") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onAccountCaptured(manualCookieInput.trim(), "")
                            },
                            enabled = manualCookieInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Link with Cookie")
                        }
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { context ->
                                WebView(context).apply {
                                    webViewRef = this
                                    val cookieManager = CookieManager.getInstance()
                                    cookieManager.setAcceptCookie(true)
                                    cookieManager.setAcceptThirdPartyCookies(this, true)

                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.userAgentString = WEBVIEW_CHROME_USER_AGENT
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean = false

                                        override fun onPageStarted(
                                            view: WebView?,
                                            url: String?,
                                            favicon: android.graphics.Bitmap?
                                        ) {
                                            isPageLoading = true
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            isPageLoading = false
                                            if (url != null && url.contains("music.youtube.com")) {
                                                captureFromCookieManager(view)
                                            }
                                        }
                                    }

                                    loadUrl(YOUTUBE_MUSIC_LOGIN_URL)
                                }
                            }
                        )

                        if (isPageLoading) {
                            CircularProgressIndicator(
                                color = AccentPrimary,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(36.dp)
                            )
                        }
                    }
                }

                // Bottom actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showManualCookieMode = !showManualCookieMode }) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showManualCookieMode) "Use Web Sign-In" else "Paste Cookie")
                    }

                    if (!showManualCookieMode) {
                        OutlinedButton(
                            onClick = {
                                val cookieManager = CookieManager.getInstance()
                                cookieManager.flush()
                                val cookie = cookieManager.getCookie("https://music.youtube.com").orEmpty()
                                    .ifBlank { cookieManager.getCookie("https://www.youtube.com").orEmpty() }
                                onAccountCaptured(cookie, "")
                            }
                        ) {
                            Text("I'm Signed In")
                        }
                    }
                }
            }
        }
    }
}
