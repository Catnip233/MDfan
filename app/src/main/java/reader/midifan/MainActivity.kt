package reader.midifan

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private enum class Section(val label: String, val slug: String, val icon: ImageVector?) {
    News("新闻", "news", Icons.Default.List),
    Hardware("硬件", "hardware", null),
    Software("软件", "software", null),
    Articles("技术", "article", Icons.Default.Build);

    val url get() = "https://m.midifan.com/$slug.php"
}

@Composable
private fun SectionIcon(section: Section) {
    val icon = section.icon
    if (icon != null) Icon(icon, contentDescription = null)
    else Icon(
        painterResource(if (section == Section.Hardware) R.drawable.ic_hardware else R.drawable.ic_software),
        contentDescription = null
    )
}

private data class SavedArticle(val url: String, val title: String, val cover: String? = null)
private data class CachedHeadline(val url: String, val title: String, val summary: String, val cover: String?)

private enum class ReaderTheme(val label: String) {
    System("跟随系统"),
    Light("浅色模式"),
    Dark("深色模式");

    fun isDark(systemDark: Boolean): Boolean = this == Dark || (this == System && systemDark)
}

@Composable
private fun ReaderWordmark(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val wordmark = buildAnnotatedString {
        withStyle(SpanStyle(color = colors.onSurface, fontWeight = FontWeight.ExtraBold)) {
            append("MD")
        }
        withStyle(SpanStyle(color = colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)) {
            append("Fan")
        }
    }
    Text(
        text = wordmark,
        modifier = modifier,
        fontFamily = FontFamily.SansSerif,
        fontSize = 30.sp,
        letterSpacing = (-0.9).sp,
        maxLines = 1
    )
}

private const val ARTICLE_PREVIEW = """
    (() => {
      const image = document.querySelector('.post-content img');
      const slide = document.querySelector('body > .wrap .title-image');
      const match = /url\(\s*['"]?([^'")]+)/i.exec(slide?.getAttribute('style') || '');
      return {
        title: document.querySelector('.main-title h2')?.textContent.trim() || document.title,
        cover: image?.currentSrc || image?.src || (match ? new URL(match[1], location.href).href : '')
      };
    })()
"""

private const val READER_CHROME_SCRIPT = """
    (() => {
      const siteHeader = document.querySelector('header .top-nav, header .sec-nav, header .top-header')?.closest('header');
      if (siteHeader) siteHeader.style.setProperty('display', 'none', 'important');
      if (!document.getElementById('mdfan-reader-style')) {
        const style = document.createElement('style');
        style.id = 'mdfan-reader-style';
        style.textContent = 'section.sponsor, footer .footer-nav, iframe[src*="html.midifan.com/aaa/"] { display: none !important; }';
        if (location.hostname === 'm.midifan.com' || location.hostname === 'www.midifan.com') {
          style.textContent += ' body > header { display: none !important; }';
        }
        (document.head || document.documentElement).appendChild(style);
      }
      return true;
    })()
"""

class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("reader_settings", MODE_PRIVATE) }
    private val readerScript by lazy { assets.open("reader.js").bufferedReader().use { it.readText() } }
    private var themeMode by mutableStateOf(ReaderTheme.System)
    private var savedArticles by mutableStateOf(emptyList<SavedArticle>())
    private var cachedHeadlines by mutableStateOf(emptyList<CachedHeadline>())
    private var hasShownPage by mutableStateOf(false)
    private lateinit var browser: WebView
    private var section by mutableStateOf(Section.News)
    private var canGoBack by mutableStateOf(false)
    private var pageProgress by mutableIntStateOf(0)
    private var pullProgress by mutableFloatStateOf(0f)
    private var pullRefreshing by mutableStateOf(false)
    private var failed by mutableStateOf(false)
    private var currentUrl by mutableStateOf("")
    private var openFailed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storedTheme = preferences.getString("theme_mode", null)
        themeMode = ReaderTheme.entries.firstOrNull { it.name == storedTheme } ?: ReaderTheme.System
        savedArticles = readSavedArticles()
        cachedHeadlines = decodeHeadlines(preferences.getString("cached_home", null))
        section = Section.entries.firstOrNull { it.name == savedInstanceState?.getString("section") }
            ?: Section.News
        browser = WebView(this).apply {
            alpha = 0f
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            installPullToRefresh(this)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    pageProgress = newProgress
                }
            }
            webViewClient = object : WebViewClient() {
                private var pageId = 0L
                private var preparedPageId = -1L
                private val pageTimer = android.os.Handler(android.os.Looper.getMainLooper())

                private fun showPreparedPage(view: WebView, url: String) {
                    val uri = Uri.parse(url)
                    if (uri.scheme != "https" || !isMidifanHost(uri) || view.url != url) return
                    val id = pageId
                    view.evaluateJavascript("true") { result ->
                        if (result != "true" || id != pageId) return@evaluateJavascript
                        view.postVisualStateCallback(id, object : WebView.VisualStateCallback() {
                            override fun onComplete(requestId: Long) {
                                if (requestId == pageId && !failed) {
                                    view.alpha = 1f
                                    hasShownPage = true
                                    pullRefreshing = false
                                }
                            }
                        })
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (!request.isForMainFrame) return false
                    val uri = request.url
                    if (uri.scheme == "mdfan") {
                        val page = Uri.parse(view.url.orEmpty())
                        if (request.hasGesture() &&
                            page.scheme == "https" && page.host == "m.midifan.com" &&
                            Section.entries.any { page.path == "/${it.slug}.php" }) {
                            val url = articleAddress(uri.getQueryParameter("url").orEmpty())
                            val title = uri.getQueryParameter("title")?.trim()?.take(300)
                            if (url != null && uri.host == "share") shareArticle(url)
                            if (url != null && uri.host == "favorite" && !title.isNullOrEmpty()) {
                                val cover = coverAddress(uri.getQueryParameter("cover"))
                                toggleSavedEntry(SavedArticle(url, title, cover))
                            }
                        }
                        return true
                    }
                    if (isMidifanHost(uri)) {
                        if (uri.scheme == "https") return false
                        if (uri.scheme == "http") {
                            view.loadUrl(uri.buildUpon().scheme("https").build().toString())
                        }
                        return true
                    }
                    if (request.hasGesture() && (uri.scheme == "https" || uri.scheme == "http")) openExternal(uri)
                    return true
                }

                override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                    val id = ++pageId
                    view.alpha = 0f
                    failed = false
                    currentUrl = url
                    pageProgress = 0
                    pageTimer.postDelayed({
                        if (!isDestroyed && id == pageId && view.alpha == 0f && !failed) {
                            failed = true
                            pullRefreshing = false
                            view.stopLoading()
                        }
                    }, 15_000)
                }

                override fun onPageCommitVisible(view: WebView, url: String) {
                    if (view.url == url && url.startsWith("https://") && isMidifanHost(Uri.parse(url))) {
                        view.evaluateJavascript(READER_CHROME_SCRIPT, null)
                        prepareWhenDomReady(view, url, pageId)
                    }
                }

                private fun prepareWhenDomReady(view: WebView, url: String, id: Long) {
                    if (isDestroyed || id != pageId || id == preparedPageId || failed) return
                    view.evaluateJavascript("document.readyState !== 'loading'") { ready ->
                        if (isDestroyed || id != pageId || id == preparedPageId || failed) return@evaluateJavascript
                        if (ready == "true") preparePage(view, url)
                        else pageTimer.postDelayed({ prepareWhenDomReady(view, url, id) }, 80)
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                    canGoBack = view.canGoBack()
                    currentUrl = url
                    val page = Uri.parse(url)
                    if (page.host == "m.midifan.com") {
                        Section.entries.firstOrNull {
                            page.path == "/${it.slug}.php" || page.path == "/${it.slug}_body.php"
                        }?.let { section = it }
                    }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    preparePage(view, url)
                }

                private fun preparePage(view: WebView, url: String) {
                    val uri = Uri.parse(url)
                    if (preparedPageId == pageId || failed || view.url != url ||
                        uri.scheme != "https" || !isMidifanHost(uri)) return
                    preparedPageId = pageId
                    view.evaluateJavascript(READER_CHROME_SCRIPT, null)
                    view.evaluateJavascript(
                        """
                        (() => {
                          const selector = 'img[src],img[srcset],source[srcset],[style]';
                          const rewrite = el => {
                            for (const name of ['src', 'srcset', 'style']) {
                              const value = el.getAttribute(name);
                              if (!value) continue;
                              const updated = value.replace(
                                /http:\/\/(?:[a-z0-9-]+\.)*midifan\.com(?=\/)/gi,
                                match => 'https:' + match.slice(5)
                              );
                              if (updated !== value) el.setAttribute(name, updated);
                            }
                          };
                          const scan = node => {
                            if (!(node instanceof Element)) return;
                            if (node.matches(selector)) rewrite(node);
                            node.querySelectorAll(selector).forEach(rewrite);
                          };
                          scan(document.documentElement);
                          if (!window.__mdfanImageObserver) {
                            window.__mdfanImageObserver = new MutationObserver(records => {
                              for (const record of records) {
                                if (record.type === 'attributes') rewrite(record.target);
                                record.addedNodes.forEach(scan);
                              }
                            });
                            window.__mdfanImageObserver.observe(document.documentElement, {
                              subtree: true, childList: true, attributes: true,
                              attributeFilter: ['src', 'srcset', 'style']
                            });
                          }
                        })();
                        """.trimIndent(),
                        null
                    )
                    view.evaluateJavascript(readerScript, null)
                    if (url == Section.News.url) {
                        val id = pageId
                        view.evaluateJavascript("window.mdfanHomeSnapshot?.()") { result ->
                            if (id == pageId) {
                                val headlines = decodeHeadlines(result)
                                if (headlines.isNotEmpty()) {
                                    cachedHeadlines = headlines
                                    preferences.edit().putString("cached_home", result).apply()
                                }
                            }
                        }
                    }
                    syncSavedWithFeed()
                    fillMissingCover(url)
                    val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES
                    applyWebTheme(view, themeMode.isDark(systemDark))
                    showPreparedPage(view, url)
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) {
                        failed = true
                        pullRefreshing = false
                    }
                }

                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                    if (request.isForMainFrame) {
                        failed = true
                        pullRefreshing = false
                    }
                }
            }
            setDownloadListener { url, _, _, _, _ ->
                val uri = Uri.parse(url)
                if (uri.scheme == "https") openExternal(uri)
            }
        }
        val history = savedInstanceState?.getBundle("history")
        if (history == null || browser.restoreState(history) == null) {
            browser.loadUrl(section.url)
        } else {
            canGoBack = browser.canGoBack()
            currentUrl = browser.url.orEmpty()
        }

        setContent {
            var showStartup by remember { mutableStateOf(savedInstanceState == null) }
            val darkMode = themeMode.isDark(isSystemInDarkTheme())
            LaunchedEffect(darkMode) { applyWebTheme(browser, darkMode) }
            SideEffect {
                val insets = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                insets.isAppearanceLightStatusBars = showStartup || !darkMode
                insets.isAppearanceLightNavigationBars = showStartup || !darkMode
            }
            MaterialTheme(colorScheme = if (darkMode) darkColorScheme(primary = Color(0xFFDEB8FF), primaryContainer = Color(0xFF49305F), onPrimaryContainer = Color(0xFFF4E5FF), secondaryContainer = Color(0xFF463452), onSecondaryContainer = Color(0xFFF4E5FF), tertiary = Color(0xFFFFBD72), surface = Color(0xFF1B1423), background = Color(0xFF1B1423), surfaceContainer = Color(0xFF292032))
                else lightColorScheme(primary = Color(0xFF513070), primaryContainer = Color(0xFFF0E3FB), onPrimaryContainer = Color(0xFF33164D), secondaryContainer = Color(0xFFEDDEF7), onSecondaryContainer = Color(0xFF38234A), tertiary = Color(0xFF945005), surface = Color(0xFFFFF8F4), background = Color(0xFFFFF8F4), surfaceContainer = Color(0xFFF7EDF8))) {
                Box(Modifier.fillMaxSize()) {
                    Reader()
                    if (showStartup) StartupAnimation { showStartup = false }
                }
            }
        }
    }

    private fun applyWebTheme(view: WebView, darkMode: Boolean) {
        val theme = if (darkMode) "dark" else "light"
        val config = resources.configuration
        val tabletLandscape = config.smallestScreenWidthDp >= 600 &&
            config.orientation == Configuration.ORIENTATION_LANDSCAPE
        view.setBackgroundColor(android.graphics.Color.parseColor(if (darkMode) "#141218" else "#FFFFFF"))
        view.evaluateJavascript(
            "document.documentElement?.setAttribute('data-mdfan-theme', '$theme');" +
                "document.documentElement?.setAttribute('data-mdfan-tablet-landscape', '$tabletLandscape');",
            null
        )
    }

    private fun installPullToRefresh(view: WebView) {
        val threshold = 72f * resources.displayMetrics.density
        var eligible = false
        var startX = 0f
        var startY = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    eligible = !view.canScrollVertically(-1)
                    startX = event.x
                    startY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val down = event.y - startY
                    val sideways = kotlin.math.abs(event.x - startX)
                    pullProgress = if (eligible && !view.canScrollVertically(-1) && down > sideways * 1.5f) {
                        (down / threshold).coerceIn(0f, 1f)
                    } else 0f
                }
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                    eligible = false
                    pullProgress = 0f
                }
                MotionEvent.ACTION_UP -> {
                    val down = event.y - startY
                    val sideways = kotlin.math.abs(event.x - startX)
                    if (eligible && !pullRefreshing && !view.canScrollVertically(-1) &&
                        down >= threshold && down > sideways * 1.5f) {
                        pullRefreshing = true
                        view.post { view.reload() }
                    }
                    eligible = false
                    pullProgress = 0f
                }
            }
            false
        }
    }

    private fun setReaderTheme(mode: ReaderTheme) {
        themeMode = mode
        preferences.edit().putString("theme_mode", mode.name).apply()
    }

    private fun isMidifanHost(uri: Uri): Boolean {
        val host = uri.host?.lowercase() ?: return false
        return host == "midifan.com" || host.endsWith(".midifan.com")
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            openFailed = true
        }
    }

    private fun shareArticle(url: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        startActivity(Intent.createChooser(send, "分享文章"))
    }

    private fun choose(item: Section) {
        section = item
        if (browser.url != item.url || failed) browser.loadUrl(item.url)
    }

    private fun searchSite(item: Section, term: String) {
        val keyword = java.net.URLEncoder.encode(term.trim(), "GBK")
        section = item
        browser.loadUrl("${item.url}?key=$keyword")
    }

    private var lastSectionTap: Section? = null
    private var lastSectionTapAt = 0L

    private fun onSectionTap(item: Section) {
        val now = android.os.SystemClock.uptimeMillis()
        val doubleTap = section == item && lastSectionTap == item &&
            now - lastSectionTapAt <= android.view.ViewConfiguration.getDoubleTapTimeout()
        lastSectionTap = if (doubleTap) null else item
        lastSectionTapAt = now
        if (doubleTap && browser.url == item.url && !failed) {
            browser.evaluateJavascript("window.scrollTo({top:0,left:0,behavior:'smooth'})", null)
        } else {
            choose(item)
        }
    }

    private fun articleAddress(url: String): String? {
        val uri = Uri.parse(url)
        if (uri.scheme != "https" || uri.host != "m.midifan.com") return null
        val path = uri.path ?: return null
        if (Section.entries.none { path == "/${it.slug}_body.php" }) return null
        val id = uri.getQueryParameter("id")?.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return "https://m.midifan.com$path?id=$id"
    }

    private fun readSavedArticles(): List<SavedArticle> {
        val array = runCatching { JSONArray(preferences.getString("saved_articles", "[]")) }
            .getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val url = articleAddress(item.optString("url")) ?: return@mapNotNull null
            val title = item.optString("title").trim().ifEmpty { return@mapNotNull null }
            SavedArticle(url, title, coverAddress(item.optString("cover")))
        }.distinctBy { it.url }
    }

    private fun decodeHeadlines(json: String?): List<CachedHeadline> {
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until minOf(array.length(), 8)).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val url = articleAddress(item.optString("url")) ?: return@mapNotNull null
            val title = item.optString("title").trim().take(300)
            if (title.isEmpty()) return@mapNotNull null
            CachedHeadline(url, title, item.optString("summary").take(500), coverAddress(item.optString("cover")))
        }.distinctBy { it.url }
    }

    @Composable
    private fun CachedHome(onOpen: (String) -> Unit) {
        Surface(Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        if (failed) "正在显示上次内容 · 点右上角重试" else "正在显示上次内容 · 更新中",
                        Modifier.padding(horizontal = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                items(cachedHeadlines, key = { it.url }) { item ->
                    Card(onClick = { onOpen(item.url) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            SavedCover(item.cover)
                            Column(Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                if (item.summary.isNotEmpty()) {
                                    Text(item.summary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateSavedArticles(articles: List<SavedArticle>) {
        savedArticles = articles
        val array = JSONArray()
        articles.forEach { array.put(JSONObject().put("url", it.url).put("title", it.title).put("cover", it.cover)) }
        preferences.edit().putString("saved_articles", array.toString()).apply()
        syncSavedWithFeed()
    }

    private fun syncSavedWithFeed() {
        val urls = JSONArray(savedArticles.map { it.url })
        browser.evaluateJavascript("window.mdfanSetFavorites?.($urls)", null)
    }

    private fun coverAddress(raw: String?): String? {
        if (raw.isNullOrBlank() || raw.length > 2048) return null
        val uri = Uri.parse(raw)
        if (uri.scheme !in listOf("http", "https") || !isMidifanHost(uri) ||
            uri.userInfo != null || uri.port != -1) return null
        return uri.buildUpon().scheme("https").fragment(null).build().toString()
    }

    private fun fillMissingCover(page: String) {
        val url = articleAddress(page) ?: return
        if (savedArticles.none { it.url == url && it.cover == null }) return
        browser.evaluateJavascript(ARTICLE_PREVIEW) { result ->
            if (articleAddress(browser.url.orEmpty()) != url) return@evaluateJavascript
            val preview = runCatching { JSONObject(result) }.getOrNull() ?: return@evaluateJavascript
            val cover = coverAddress(preview.optString("cover")) ?: return@evaluateJavascript
            updateSavedArticles(savedArticles.map { if (it.url == url && it.cover == null) it.copy(cover = cover) else it })
        }
    }

    private fun toggleSavedEntry(article: SavedArticle) {
        if (savedArticles.any { it.url == article.url }) removeSavedArticle(article.url)
        else updateSavedArticles(listOf(article) + savedArticles)
    }

    private fun removeSavedArticle(url: String) {
        updateSavedArticles(savedArticles.filterNot { it.url == url })
    }

    private fun toggleSavedArticle(url: String) {
        if (savedArticles.any { it.url == url }) {
            removeSavedArticle(url)
            return
        }
        browser.evaluateJavascript(ARTICLE_PREVIEW) { result ->
            if (articleAddress(browser.url.orEmpty()) != url || savedArticles.any { it.url == url }) return@evaluateJavascript
            val preview = runCatching { JSONObject(result) }.getOrNull()
            val title = preview?.optString("title")?.trim()?.take(300)?.takeIf { it.isNotEmpty() } ?: "Midifan 文章"
            updateSavedArticles(listOf(SavedArticle(url, title, coverAddress(preview?.optString("cover")))) + savedArticles)
        }
    }

    @Composable
    private fun SavedArticlesScreen(onOpen: (SavedArticle) -> Unit) {
        Surface(Modifier.fillMaxSize()) {
            if (savedArticles.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("还没有收藏。打开一篇文章，点右上角的爱心收藏。")
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(savedArticles, key = { it.url }) { article ->
                        Card(onClick = { onOpen(article) }, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SavedCover(article.cover)
                                Text(article.title, Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                                IconButton({ removeSavedArticle(article.url) }) {
                                    Icon(Icons.Default.Favorite, "取消收藏")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SavedCover(url: String?) {
        if (url == null) return
        val bitmap by produceState<Bitmap?>(null, url) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = URL(url).openConnection() as HttpURLConnection
                    try {
                        connection.connectTimeout = 6000
                        connection.readTimeout = 6000
                        connection.instanceFollowRedirects = false
                        if (connection.responseCode != 200 || connection.contentLength > 8_000_000) return@runCatching null
                        connection.inputStream.use {
                            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                        }
                    } finally {
                        connection.disconnect()
                    }
                }.getOrNull()
            }
        }
        bitmap?.let {
            Image(it.asImageBitmap(), contentDescription = "文章封面",
                modifier = Modifier.padding(end = 12.dp).width(88.dp).height(64.dp),
                contentScale = ContentScale.Crop)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Reader() {
        var showSettings by rememberSaveable { mutableStateOf(false) }
        var showSearch by rememberSaveable { mutableStateOf(false) }
        var searchText by rememberSaveable { mutableStateOf("") }
        var searchSection by rememberSaveable { mutableStateOf(Section.News) }
        val submitSearch: () -> Unit = {
            if (searchText.isNotBlank()) {
                showSearch = false
                searchSite(searchSection, searchText)
            }
        }
        var showAbout by rememberSaveable { mutableStateOf(false) }
        var showSaved by rememberSaveable { mutableStateOf(false) }
        val drawer = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val articleUrl = articleAddress(currentUrl)
        val isSaved = savedArticles.any { it.url == articleUrl }
        BackHandler(enabled = drawer.isOpen || showSaved || canGoBack) {
            when {
                drawer.isOpen -> scope.launch { drawer.close() }
                showSaved -> showSaved = false
                else -> browser.goBack()
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val menuWidth = if (wide) maxWidth / 3 else maxWidth / 2
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = drawer.isOpen,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(menuWidth)) {
                    ReaderWordmark(Modifier.padding(horizontal = 24.dp, vertical = 20.dp))
                    NavigationDrawerItem(
                        label = { Text("首页") },
                        selected = !showSaved && currentUrl == Section.News.url,
                        icon = { Icon(Icons.Default.Home, null) },
                        onClick = {
                            showSaved = false
                            choose(Section.News)
                            scope.launch { drawer.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("文章收藏") },
                        selected = showSaved,
                        icon = { Icon(Icons.Default.Favorite, null) },
                        onClick = { showSaved = true; scope.launch { drawer.close() } },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("设置") },
                        selected = false,
                        icon = { Icon(Icons.Default.Settings, null) },
                        onClick = { scope.launch { drawer.close(); showSettings = true } },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("关于") },
                        selected = false,
                        icon = { Icon(Icons.Default.Info, null) },
                        onClick = { scope.launch { drawer.close(); showAbout = true } },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { if (showSaved) Text("文章收藏", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        navigationIcon = {
                            Row {
                                IconButton({ scope.launch { drawer.open() } }) {
                                    Icon(Icons.Default.Menu, "打开侧边菜单")
                                }
                            }
                        },
                        actions = {
                            if (!showSaved) {
                            IconButton({
                                searchSection = section
                                showSearch = true
                            }) {
                                Icon(Icons.Default.Search, "全站搜索")
                            }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!showSaved && articleUrl != null) {
                        Surface(color = MaterialTheme.colorScheme.surface) {
                            Column {
                                HorizontalDivider()
                                Row(
                                    Modifier.fillMaxWidth().navigationBarsPadding()
                                        .padding(horizontal = 20.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { toggleSavedArticle(articleUrl) },
                                        enabled = !failed,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (isSaved) "已收藏" else "收藏")
                                    }
                                    Button(
                                        onClick = { shareArticle(articleUrl) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Icon(Icons.Default.Share, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("转发")
                                    }
                                }
                            }
                        }
                    } else if (!wide && !showSaved) NavigationBar {
                        Section.entries.forEach { item ->
                            NavigationBarItem(
                                selected = section == item, onClick = { onSectionTap(item) },
                                icon = { SectionIcon(item) }, label = { Text(item.label) }
                            )
                        }
                    }
                }
            ) { insets ->
                Row(Modifier.fillMaxSize().padding(insets)) {
                    if (wide && !showSaved && articleUrl == null) NavigationRail {
                        Section.entries.forEach { item ->
                            NavigationRailItem(
                                selected = section == item, onClick = { onSectionTap(item) },
                                icon = { SectionIcon(item) }, label = { Text(item.label) }
                            )
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        AndroidView(factory = { browser }, modifier = Modifier.fillMaxSize(),
                            update = { it.visibility = if (showSaved) View.INVISIBLE else View.VISIBLE })
                        if (pageProgress < 100 && !failed && !pullRefreshing) {
                            LinearProgressIndicator(progress = { pageProgress / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = pullProgress > 0.12f || pullRefreshing,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                tonalElevation = 4.dp,
                                shadowElevation = 2.dp
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (pullRefreshing) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = null,
                                            modifier = Modifier.size(18.dp).graphicsLayer {
                                                rotationZ = 270f * pullProgress
                                            })
                                    }
                                    Text(
                                        when {
                                            pullRefreshing -> "正在刷新"
                                            pullProgress >= 1f -> "松开刷新"
                                            else -> "下拉刷新"
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        if (failed) Surface(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("网页加载失败")
                                    Button({ browser.reload() }) { Text("重试") }
                                }
                            }
                        }
                        if (!hasShownPage && currentUrl == Section.News.url && cachedHeadlines.isNotEmpty()) {
                            CachedHome { url -> browser.loadUrl(url) }
                        }
                        if (showSaved) SavedArticlesScreen { article ->
                            showSaved = false
                            val path = Uri.parse(article.url).path
                            Section.entries.firstOrNull { path == "/${it.slug}_body.php" }?.let { section = it }
                            browser.loadUrl(article.url)
                        }
                    }
                }
        }
            }
            if (openFailed) AlertDialog(
                onDismissRequest = { openFailed = false },
                title = { Text("无法打开链接") },
                text = { Text("系统没有可处理此链接的应用。") },
                confirmButton = { TextButton({ openFailed = false }) { Text("关闭") } }
            )
            if (showSearch) AlertDialog(
                onDismissRequest = { showSearch = false },
                title = { Text("全站搜索") },
                text = {
                    val keywordFocus = remember { FocusRequester() }
                    val keyboard = LocalSoftwareKeyboardController.current
                    val windowFocused = LocalWindowInfo.current.isWindowFocused
                    LaunchedEffect(windowFocused) {
                        if (windowFocused) {
                            keywordFocus.requestFocus()
                            withFrameNanos { }
                            keyboard?.show()
                        }
                    }
                    Column {
                        Section.entries.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { item ->
                                    FilterChip(
                                        selected = searchSection == item,
                                        onClick = { searchSection = item },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = { if (it.length <= 100) searchText = it },
                            label = { Text("关键词") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                            modifier = Modifier.fillMaxWidth().focusRequester(keywordFocus)
                        )
                    }
                },
                dismissButton = { TextButton({ showSearch = false }) { Text("取消") } },
                confirmButton = {
                    TextButton(onClick = submitSearch, enabled = searchText.isNotBlank()) { Text("搜索") }
                }
            )
            if (showSettings) AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("设置") },
                text = {
                    Column {
                        Text("主题模式", style = MaterialTheme.typography.titleMedium)
                        ReaderTheme.entries.forEach { mode ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                    selected = themeMode == mode,
                                    onClick = { setReaderTheme(mode) },
                                    role = Role.RadioButton
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = themeMode == mode, onClick = null)
                                Spacer(Modifier.width(12.dp))
                                Text(mode.label)
                            }
                        }
                    }
                },
                confirmButton = { TextButton({ showSettings = false }) { Text("完成") } }
            )
            if (showAbout) {
                @Suppress("DEPRECATION")
                val version = remember { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
                AlertDialog(
                    onDismissRequest = { showAbout = false },
                    title = { Text("关于") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReaderWordmark()
                            Text("版本 $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("开发者：Catnip233", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = {
                                openExternal(Uri.parse("https://github.com/Catnip233/MDfan"))
                            }, contentPadding = PaddingValues(0.dp)) {
                                Text("github.com/Catnip233/MDfan")
                            }
                        }
                    },
                    confirmButton = { TextButton({ showAbout = false }) { Text("关闭") } }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("section", section.name)
        outState.putBundle("history", Bundle().also { browser.saveState(it) })
    }

    override fun onDestroy() {
        (browser.parent as? ViewGroup)?.removeView(browser)
        browser.destroy()
        super.onDestroy()
    }
}
