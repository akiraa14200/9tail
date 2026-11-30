package com.nikhil.yt.orb

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

private data class DirectorySite(val name: String, val url: String, val category: String)

private val directorySites = listOf(
    DirectorySite("Anikoto", "https://anikototv.to/home", "Anime"),
    DirectorySite("Animixstream", "https://animixstream.com/", "Anime"),
    DirectorySite("Anime Hindi", "https://hindi-anime.com/", "Anime"),
    DirectorySite("Aniwave", "https://aniwaves.ru/", "Anime"),
    DirectorySite("MKissa (Anime)", "https://mkissa.to/anime?tr=sub", "Anime"),
    DirectorySite("Flixani", "https://flixani.studio/", "Anime"),
    DirectorySite("Re-anime", "https://reanime.to/home", "Anime"),
    DirectorySite("Mangafire", "https://mangafire.to/", "Manga"),
    DirectorySite("MKissa (Manga)", "https://mkissa.to/manga", "Manga"),
    DirectorySite("Comix", "https://comix.to/", "Manga"),
    DirectorySite("Asura Scans", "https://asurascans.com/comics", "Manga"),
    DirectorySite("MangaDot", "https://mangadot.net/", "Manga"),
    DirectorySite("MangaBall", "https://mangaball.com/", "Manga"),
)

/** Lightweight Chromium WebView browser with a small built-in ad/tracker host filter. */
@Composable
fun BrowserCatalogScreen(modifier: Modifier = Modifier) {
    var selectedCategory by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var activeUrl by remember { mutableStateOf<String?>(null) }
    var address by remember { mutableStateOf("") }
    var pageTitle by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    fun openInput(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        val target = if (value.contains("://")) value else if (value.contains('.') && !value.contains(' ')) {
            "https://$value"
        } else {
            "https://www.google.com/search?q=${Uri.encode(value)}"
        }
        activeUrl = target
        address = target
    }

    LaunchedEffect(activeUrl, webView) {
        val target = activeUrl
        val view = webView
        if (target != null && view != null && view.url != target) {
            loading = true
            view.loadUrl(target)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let {
                it.stopLoading()
                it.webChromeClient = null
                it.webViewClient = WebViewClient()
                it.destroy()
            }
            webView = null
        }
    }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("9 Tails", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (activeUrl == null) "ANIME & MANGA DIRECTORY" else "BUILT-IN BROWSER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.2.sp
                )
            }
            Text("◉", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
        }

        if (activeUrl != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                BrowserAction("‹", canGoBack) { webView?.goBack() }
                BrowserAction("›", canGoForward) { webView?.goForward() }
                BrowserAction("⌂", true) { webView?.stopLoading(); webView?.destroy(); webView = null; activeUrl = null; pageTitle = ""; address = "" }
                BasicTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { openInput(address) }),
                    decorationBox = { inner ->
                        Box {
                            if (address.isEmpty()) Text("Search or enter address", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            inner()
                        }
                    }
                )
                BrowserAction("↻", true) { webView?.reload() }
            }
            if (loading) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0, 100) / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (pageTitle.isNotBlank()) {
                Text(pageTitle, Modifier.padding(horizontal = 18.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { ctx ->
                    createNineTailsWebView(
                        ctx,
                        onPageStart = { url ->
                            address = url
                            loading = true
                            canGoBack = webView?.canGoBack() == true
                            canGoForward = webView?.canGoForward() == true
                        },
                        onPageFinish = { url, title ->
                            address = url
                            pageTitle = title
                            loading = false
                            canGoBack = webView?.canGoBack() == true
                            canGoForward = webView?.canGoForward() == true
                        },
                        onProgress = { progress = it }
                    ).also { webView = it }
                },
                update = { if (webView !== it) webView = it }
            )
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                Text("Explore your world.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Your favourite anime and manga destinations, together.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⌕", fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { openInput(query) }),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) Text("Search the web or catalogue", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                inner()
                            }
                        }
                    )
                    Text("GO", Modifier.clickable { openInput(query) }, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    listOf("All", "Anime", "Manga").forEach { category ->
                        val chosen = selectedCategory == category
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { selectedCategory = category }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(category, color = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (selectedCategory == "All" || selectedCategory == "Anime") {
                    CategoryHeading("Anime", "07 SITES")
                    directorySites.filter { it.category == "Anime" && it.name.contains(query, true) }
                        .forEach { SiteCard(it) { activeUrl = it.url; address = it.url } }
                }
                if (selectedCategory == "All" || selectedCategory == "Manga") {
                    CategoryHeading("Manga", "06 SITES")
                    directorySites.filter { it.category == "Manga" && it.name.contains(query, true) }
                        .forEach { SiteCard(it) { activeUrl = it.url; address = it.url } }
                }
                Spacer(Modifier.height(28.dp))
                Text("Web search opens in the built-in browser.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 18.dp))
            }
        }
    }
}

@Composable
private fun CategoryHeading(title: String, count: String) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(count, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SiteCard(site: DirectorySite, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(if (site.category == "Anime") "▶" else "漫", color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            Column(Modifier.weight(1f).padding(start = 13.dp)) {
                Text(site.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(site.url.removePrefix("https://").removeSuffix("/"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text("↗", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
        }
    }
}

@Composable
private fun BrowserAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
    }
}

private fun createNineTailsWebView(
    context: Context,
    onPageStart: (String) -> Unit,
    onPageFinish: (String, String) -> Unit,
    onProgress: (Int) -> Unit,
): WebView = WebView(context).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.loadsImagesAutomatically = true
    settings.javaScriptCanOpenWindowsAutomatically = false
    settings.setSupportMultipleWindows(false)
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    settings.allowFileAccess = false
    settings.allowContentAccess = true
    settings.setSupportZoom(true)
    settings.builtInZoomControls = true
    settings.displayZoomControls = false
    settings.safeBrowsingEnabled = true
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) { onProgress(newProgress) }
    }
    webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
            val host = request?.url?.host?.lowercase() ?: return null
            if (!request.isForMainFrame && NineTailsAdFilter.isBlocked(host)) {
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }
            return null
        }
        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (url != null) onPageStart(url)
        }
        override fun onPageFinished(view: WebView?, url: String?) {
            if (url != null) onPageFinish(url, view?.title.orEmpty())
        }
    }
}

private object NineTailsAdFilter {
    private val blockedHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "adnxs.com", "adsrvr.org", "adform.net",
        "adroll.com", "outbrain.com", "taboola.com", "criteo.com",
        "scorecardresearch.com", "quantserve.com", "zedo.com", "popads.net",
        "popcash.net", "propellerads.com", "exoclick.com", "trafficjunky.net",
        "juicyads.com", "onclicka.com", "hilltopads.net", "adsterra.com",
        "googletagmanager.com", "hotjar.com", "mixpanel.com", "segment.io",
        "branch.io", "appsflyer.com", "adjust.com"
    )
    fun isBlocked(host: String): Boolean = blockedHosts.any { host == it || host.endsWith(".$it") }
}
