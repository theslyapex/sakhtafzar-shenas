package ir.alishams.hardwareshenas.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ir.alishams.hardwareshenas.ui.theme.*

private const val SUPPORT_URL = "https://alishams.ir/contact-center.html"

@Composable
fun SupportCenterScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf("مرکز پشتیبانی") }
    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) {
        webView?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                removeAllViews()
                destroy()
            }
            webView = null
        }
    }

    Column(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0B1725), Midnight, Color(0xFF080D16)))
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(14.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = .22f))
            ) {
                Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ArrowForward, null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("بازگشت", color = CyanAccent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("مرکز پشتیبانی", color = TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text("ALISHAMS DIGITAL STUDIO", color = CyanAccent, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = { hasError = false; webView?.reload() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "بارگذاری مجدد", tint = CyanAccent)
            }
            IconButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL))) }
            }) {
                Icon(Icons.Rounded.OpenInBrowser, contentDescription = "باز کردن در مرورگر", tint = TextSecondary)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 10.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF102536)),
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = .16f))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(CyanAccent.copy(alpha = .13f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.SupportAgent, null, tint = CyanAccent)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(pageTitle, color = TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Text("اتصال امن به alishams.ir", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = Color(0xFF153D39), shape = CircleShape) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(CyanAccent))
                        Text("HTTPS", color = CyanAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                progress = { pageProgress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = CyanAccent,
                trackColor = Color.Transparent
            )
        }

        Box(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        webView = this
                        setBackgroundColor(android.graphics.Color.rgb(10, 17, 29))
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                pageProgress = newProgress
                                isLoading = newProgress < 100
                            }

                            override fun onReceivedTitle(view: WebView, title: String?) {
                                if (!title.isNullOrBlank()) pageTitle = title
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                hasError = false
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                isLoading = false
                                pageProgress = 100
                                canGoBack = view.canGoBack()
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: android.webkit.WebResourceError
                            ) {
                                if (request.isForMainFrame) {
                                    hasError = true
                                    isLoading = false
                                }
                            }

                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val uri = request.url
                                return if (uri.scheme == "https" || uri.scheme == "http") {
                                    false
                                } else {
                                    runCatching { viewContext.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    true
                                }
                            }
                        }
                        loadUrl(SUPPORT_URL)
                    }
                },
                update = { view ->
                    webView = view
                    canGoBack = view.canGoBack()
                }
            )

            if (hasError) {
                Card(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(18.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = .18f))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Icon(Icons.Rounded.CloudOff, null, tint = CyanAccent, modifier = Modifier.size(38.dp))
                        Text("صفحه پشتیبانی بارگذاری نشد", color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("اتصال اینترنت یا دسترسی به وب‌سایت را بررسی کن و دوباره تلاش کن.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { hasError = false; webView?.reload() }, colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Midnight)) {
                            Icon(Icons.Rounded.Refresh, null)
                            Spacer(Modifier.width(7.dp))
                            Text("تلاش دوباره")
                        }
                    }
                }
            }
        }
    }
}
