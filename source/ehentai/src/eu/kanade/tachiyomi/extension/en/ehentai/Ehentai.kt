package eu.kanade.tachiyomi.extension.en.ehentai

import android.content.SharedPreferences
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.addCookie
import keiyoushi.network.get
import keiyoushi.network.post
import keiyoushi.source.KeiSource
import keiyoushi.source.SMangaUpdate
import keiyoushi.utils.getPreferencesLazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import okhttp3.CacheControl
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@Source
abstract class Ehentai :
    KeiSource(),
    ConfigurableSource {

    // The site's front page is the same newest-first gallery feed exposed by
    // JHenTai's Gallery page, so Mihon can offer it as Latest as well.
    override val supportsLatest = true

    private val preferences: SharedPreferences by getPreferencesLazy()
    private val prefs by lazy { EhentaiPreferences(preferences) }
    private val sessionCookieJar = EhentaiCookieJar()
    private val login by lazy {
        EhentaiLogin(
            prefs,
            network.client.newBuilder().dns(EhDns).build(),
        )
    }

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder {
        EhLog.line("configureClient called")
        val refreshClient = network.client.newBuilder()
            .cookieJar(sessionCookieJar)
            .addLoginCookies()
            .configureProxy()
            .dns(EhDns)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        return cookieJar(sessionCookieJar)
            .addLoginCookies()
            .configureProxy()
            .dns(EhDns)
            .sslSocketFactory(SniIpSocketFactory(platformSocketFactory()), platformTrustManager())
            // Cloudflare picks the zone from the Host header, the certificate then names the host
            // rather than the dialled address, so the chain is all that can be checked here.
            .hostnameVerifier { _, _ -> true }
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(CloudflareChallengeInterceptor(prefs))
            .addInterceptor(
                EhentaiInterceptor(prefs, refreshClient) { viewerUrl, imageUrl ->
                    cacheImageUrl(viewerUrl, imageUrl)
                },
            )
    }

    private fun platformSocketFactory(): javax.net.ssl.SSLSocketFactory = javax.net.ssl.SSLContext.getInstance("TLS").apply { init(null, null, null) }.socketFactory

    private fun platformTrustManager(): javax.net.ssl.X509TrustManager {
        val factory = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as java.security.KeyStore?)
        return factory.trustManagers.filterIsInstance<javax.net.ssl.X509TrustManager>().first()
    }

    /**
     * The site answers 403 + `cf-mitigated: challenge` from IPs Cloudflare distrusts. Mihon's own
     * resolver cannot get past it, so put a real WebView in front of the person and reuse the
     * cookies it leaves behind.
     */
    private suspend fun ensureClearance(force: Boolean = false): Boolean {
        if (prefs.hasClearance) return true
        if (!force && !prefs.cloudflarePending) return false
        val solved = EhentaiWebLogin(prefs).signIn()
        if (solved) prefs.cloudflarePending = false
        return solved
    }

    private fun isCloudflareChallenge(response: Response): Boolean = response.code == 403 && response.header("cf-mitigated") == "challenge"

    private fun OkHttpClient.Builder.addLoginCookies(): OkHttpClient.Builder = apply {
        addCookie({ Constants.DOMAIN_EHENTAI }) { prefs.loginCookies }
        addCookie({ Constants.DOMAIN_EXHENTAI }) { prefs.loginCookies }
    }

    private fun OkHttpClient.Builder.configureProxy(): OkHttpClient.Builder = apply {
        val configuredProxy = parseProxyUrl(prefs.proxyUrl) ?: return@apply
        proxy(configuredProxy)
    }

    private fun parseProxyUrl(value: String): Proxy? {
        if (value.isBlank()) return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val type = when (uri.scheme?.lowercase()) {
            "http", "https" -> Proxy.Type.HTTP
            "socks", "socks5" -> Proxy.Type.SOCKS
            else -> return null
        }
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: return null
        return Proxy(type, InetSocketAddress(host, port))
    }

    private val nextPageCursors = ConcurrentHashMap<String, String>()
    private val watchedSeenUrls = ConcurrentHashMap<String, MutableSet<String>>()
    private val imageUrlCache = ConcurrentHashMap<String, String>()
    private val showKeyCache = ConcurrentHashMap<Long, String>()
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchInFlight = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var lastViewerPages: List<String> = emptyList()
    private val lastPageRequestAt = AtomicLong(0L)
    private val accountTagSyncMutex = Mutex()

    override suspend fun getPopularManga(page: Int): MangasPage {
        checkExhentaiAccess()
        return fetchSearchPage("$baseUrl/popular", page) ?: MangasPage(emptyList(), false)
    }

    override suspend fun getLatestUpdates(page: Int): MangasPage {
        checkExhentaiAccess()
        return fetchSearchPage(baseUrl, page) ?: MangasPage(emptyList(), false)
    }

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        checkExhentaiAccess()
        val appliedFilters = filters.ifEmpty { getFilterList() }
        val browseMode = appliedFilters.filterIsInstance<BrowseModeFilter>().firstOrNull()?.state ?: 0

        if (query.isBlank() && appliedFilters.hasNoActiveFilters()) {
            return getPopularManga(page)
        }

        return when (browseMode) {
            1 -> {
                checkFavoriteAccess()
                val favoriteBaseUrl = if (isExhentai()) baseUrl else Constants.EXHENTAI_BASE_URL
                val rootUrl = buildSearchParams(favoriteBaseUrl, query, appliedFilters).build().toString()
                fetchSearchPage(rootUrl, page) ?: MangasPage(emptyList(), false)
            }
            2 -> getWatchedManga(page, query, appliedFilters)
            in 3..6 -> {
                val rootUrl = buildSearchParams(baseUrl, query, appliedFilters).build().toString()
                fetchSearchPage(rootUrl, page) ?: MangasPage(emptyList(), false)
            }
            else -> {
                val rootUrl = buildSearchParams(baseUrl, query, appliedFilters).build().toString()
                fetchSearchPage(rootUrl, page) ?: MangasPage(emptyList(), false)
            }
        }
    }

    private suspend fun getWatchedManga(page: Int, query: String, filters: FilterList): MangasPage {
        checkWatchedAccess()
        syncAccountTagsIfNeeded()
        // Prefer JHenTai's server-owned feed: it is already ordered newest to
        // oldest and its `next` cursor advances that same feed. A local search
        // fallback below is used only when that feed is unexpectedly empty.
        val accountTagsEnabled = prefs.accountTagSetEnabled
        val hiddenTags = watchedTagFilterValues(
            filters,
            WatchedExcludeFilter::class.java,
            (if (accountTagsEnabled) prefs.accountHiddenTags else emptyList()) + prefs.watchedExcludeTags,
        )
            .mapNotNull(::canonicalTag)
            .distinct()

        if (prefs.hasLoginCookie) {
            // JHenTai delegates watched-tag matching, hidden tags, and ordering
            // to the site's /watched endpoint. Do not re-filter by list-row tags:
            // those rows intentionally contain only a compact tag preview.
            val rootUrl = buildSearchParams(baseUrl, query, filters).build().toString()
            val result = fetchSearchPage(rootUrl, page)
            val accountWatchedTags = prefs.accountWatchedTags.takeIf { accountTagsEnabled }.orEmpty()
            if (result != null && (result.mangas.isNotEmpty() || accountWatchedTags.isEmpty())) {
                return result
            }

            // E-Hentai occasionally serves an empty /watched page even though
            // /mytags contains enabled watched tags. Fall back to the same
            // tag-query semantics so the source remains usable while the
            // server-side watched index catches up.
            return getWatchedByTagSearch(page, query, filters, accountWatchedTags + prefs.watchedIncludeTags, hiddenTags)
        }

        return getWatchedByTagSearch(page, query, filters, prefs.watchedIncludeTags, hiddenTags)
    }

    private suspend fun getWatchedByTagSearch(
        page: Int,
        query: String,
        filters: FilterList,
        includeTags: List<String>,
        hiddenTags: List<String>,
    ): MangasPage {
        val excludedTerms = hiddenTags
            .mapNotNull(::exactTagTerm)
            .distinct()
            .take(MAX_EXCLUDED_TERMS)
            .map { "-$it" }
        val languageIsActive = filters.filterIsInstance<LanguageFilter>().firstOrNull()?.state?.let { it > 0 } == true
        val reservedTerms = (if (query.isBlank()) 0 else 1) + (if (languageIsActive) 1 else 0)
        val chunkSize = (MAX_INCLUDED_TERMS - reservedTerms).coerceAtLeast(1)
        val watchedTags = watchedTagFilterValues(filters, WatchedIncludeFilter::class.java, includeTags)
            .mapNotNull(::exactTagTerm)
            .distinct()

        if (watchedTags.isEmpty()) return MangasPage(emptyList(), false)

        val rootUrls = watchedTags.chunked(chunkSize).map { chunk ->
            val watchedTerms = (chunk + excludedTerms).joinToString(" ")
            buildSearchParams(baseUrl, query, filters, watchedTerms).build().toString()
        }
        val pages = rootUrls.mapNotNull { fetchSearchPage(it, page) }
        val feedKey = rootUrls.joinToString("|")
        val seenUrls = if (page <= 1) {
            ConcurrentHashMap.newKeySet<String>().also { watchedSeenUrls[feedKey] = it }
        } else {
            watchedSeenUrls.computeIfAbsent(feedKey) { ConcurrentHashMap.newKeySet() }
        }
        if (watchedSeenUrls.size > MAX_WATCHED_FEED_ENTRIES) {
            watchedSeenUrls.keys.firstOrNull { it != feedKey }?.let(watchedSeenUrls::remove)
        }
        val mangas = pages
            .flatMap { it.mangas }
            .distinctBy { it.url }
            .filterNot { manga -> mangaTags(manga).any { it in hiddenTags } }
            .filter { seenUrls.add(it.url) }
            .sortedByDescending { galleryId(it.url) }
        return MangasPage(mangas, pages.any { it.hasNextPage })
    }

    private suspend fun fetchSearchPage(rootUrl: String, page: Int): MangasPage? {
        val url = if (page <= 1) {
            rootUrl
        } else {
            nextPageCursors[rootUrl] ?: directPageUrl(rootUrl, page) ?: return null
        }
        var pageUrl = url
        var html = try {
            fetchPageHtmlWithRetry(url)
        } catch (error: Exception) {
            if (!url.contains("/favorites.php")) throw error
            val mirrorUrl = alternateMirrorUrl(url) ?: throw error
            pageUrl = mirrorUrl
            fetchPageHtmlWithRetry(mirrorUrl)
        }
        var document = Jsoup.parse(html, pageUrl)
        if (url.contains("/favorites.php") && document.selectFirst(".glink") == null) {
            val mirrorUrl = alternateMirrorUrl(pageUrl)
            if (mirrorUrl != null) {
                pageUrl = mirrorUrl
                html = fetchPageHtmlWithRetry(mirrorUrl)
                document = Jsoup.parse(html, pageUrl)
            }
        }
        val nextUrl = parseNextUrl(html, pageUrl)?.let { next ->
            pageUrl.toHttpUrl().resolve(next)?.toString() ?: next
        }
        cacheNextPageCursor(rootUrl, nextUrl)

        if (url.contains("/favorites.php")) {
            prefs.saveFavoriteCategoryNames(parseFavoriteCategoryNames(document))
        }
        val mangas = parseMangaList(document).onEach { it.url = relativeUrl(it.url) }
        return MangasPage(mangas, nextUrl != null)
    }

    private fun cacheNextPageCursor(rootUrl: String, nextUrl: String?) {
        if (nextUrl == null) {
            nextPageCursors.remove(rootUrl)
            return
        }
        nextPageCursors[rootUrl] = nextUrl
        if (nextPageCursors.size > MAX_PAGE_CURSOR_ENTRIES) {
            nextPageCursors.keys.firstOrNull { it != rootUrl }?.let(nextPageCursors::remove)
        }
    }

    /**
     * Ranklists use stable zero-based `p` query parameters. This fallback
     * keeps a direct page request working after an app/process restart, when
     * the normal JavaScript cursor is not present in memory yet.
     */
    private fun directPageUrl(rootUrl: String, page: Int): String? {
        val root = rootUrl.toHttpUrlOrNull() ?: return null
        val path = root.pathSegments.lastOrNull() ?: return null
        val pageParameter = when (path) {
            "toplist.php" -> "p"
            else -> return null
        }
        return root.newBuilder()
            .setQueryParameter(pageParameter, (page - 1).toString())
            .build()
            .toString()
    }

    private fun alternateMirrorUrl(url: String): String? {
        val parsed = url.toHttpUrl()
        val mirrorHost = when (parsed.host) {
            Constants.DOMAIN_EHENTAI -> Constants.DOMAIN_EXHENTAI
            Constants.DOMAIN_EXHENTAI -> Constants.DOMAIN_EHENTAI
            else -> return null
        }
        return parsed.newBuilder().host(mirrorHost).build().toString()
    }

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (!prefs.isSiteHost(url.host) || url.pathSegments.firstOrNull() != "g") return null
        val manga = SManga.create().apply { this.url = relativeUrl(url.toString()) }
        return fetchMangaUpdate(manga, emptyList(), fetchDetails = true, fetchChapters = false)
            .manga()
    }

    override suspend fun fetchMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        checkExhentaiAccess()
        val url = absoluteUrl(manga.url).withNoWarningUrl()
        val html = fetchPageHtmlWithRetry(url)
        val document = Jsoup.parse(html, url)
        val cleanUrl = relativeUrl(manga.url).substringBefore('?')
        val updatedManga = parseGalleryDetails(document, SManga.create().apply { this.url = cleanUrl })
        val chapter = SChapter.create().apply {
            name = "Full Gallery"
            chapter_number = 1f
            date_upload = parsePostedDate(document)
            scanlator = null
            this.url = cleanUrl
        }
        return SMangaUpdate(updatedManga, listOf(chapter))
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val galleryUrl = absoluteUrl(chapter.url).toHttpUrl()
        val viewerUrls = ArrayList<String>()
        var thumbnailPage = 0
        var expectedThumbnailPages: Int? = null

        while (thumbnailPage < (expectedThumbnailPages ?: Constants.MAX_THUMB_PAGES) &&
            thumbnailPage < Constants.MAX_THUMB_PAGES
        ) {
            val url = galleryUrl.newBuilder().apply {
                if (thumbnailPage == 0) {
                    addQueryParameter("nw", "always")
                } else {
                    addQueryParameter("p", thumbnailPage.toString())
                }
            }.build().toString()
            val html = fetchPageHtmlWithRetry(url)
            val document = Jsoup.parse(html, url)
            val links = parseViewerLinks(document)
            if (thumbnailPage == 0) {
                parseShowKey(document)?.let { showKeyCache[galleryId(url)] = it }
                    ?: run {
                        val probe = Regex("showkey").find(html)?.let {
                            html.substring(maxOf(0, it.range.first - 30), minOf(html.length, it.range.last + 50))
                        }
                        EhLog.line("showkey probe: ${probe ?: "absent"} (len=${html.length})")
                    }
                val pageCount = parsePageCount(document)
                expectedThumbnailPages = when {
                    pageCount > 0 -> {
                        // E-Hentai can serve 20 or 40 thumbnails depending on
                        // the account's display setting. Derive the page size
                        // from the first response instead of assuming 20.
                        val thumbnailsPerPage = links.size.takeIf { it > 0 } ?: Constants.THUMBNAILS_PER_PAGE
                        (pageCount + thumbnailsPerPage - 1) / thumbnailsPerPage
                    }
                    else -> parseThumbnailPageCount(document)
                }
            }
            val newLinks = links.filter { it !in viewerUrls }
            val expectedPages = expectedThumbnailPages
            if (expectedPages != null && thumbnailPage + 1 < expectedPages &&
                (links.isEmpty() || newLinks.isEmpty())
            ) {
                throw Exception(
                    "Gallery pagination returned no new thumbnails for page ${thumbnailPage + 1}; " +
                        "the site may be rate-limiting this request. Please retry after a short wait.",
                )
            }
            viewerUrls.addAll(newLinks)
            thumbnailPage++
            if (links.isEmpty()) break
        }

        lastViewerPages = viewerUrls
        return buildList {
            viewerUrls.forEachIndexed { index, viewerUrl ->
                val imageUrl = if (prefs.preResolveImages) resolveImageUrl(viewerUrl) else null
                add(Page(index, url = viewerUrl, imageUrl = imageUrl))
            }
        }
    }

    override suspend fun getImageUrl(page: Page): String {
        val imageUrl = resolveImageUrl(page.url)
        prefetchFollowingPages(page.url)
        return imageUrl
    }

    /**
     * Mihon only asks for a page or two ahead, and each page costs a viewer-page fetch. Resolving the
     * following pages here keeps that latency off the critical path while scrolling.
     */
    private fun prefetchFollowingPages(viewerUrl: String) {
        val pages = lastViewerPages
        val prefetchDepth = 2
        val index = pages.indexOf(viewerUrl)
        if (index < 0) return
        pages.drop(index + 1).take(prefetchDepth).forEach { next ->
            if (imageUrlCache.containsKey(next) || !prefetchInFlight.add(next)) return@forEach
            prefetchScope.launch {
                try {
                    resolveImageUrl(next, throttle = false)
                } catch (_: Exception) {
                    // Prefetch is best effort; the reader retries when the page is actually opened.
                } finally {
                    prefetchInFlight.remove(next)
                }
            }
        }
    }

    private suspend fun resolveImageUrl(viewerUrl: String, throttle: Boolean = true): String {
        imageUrlCache[viewerUrl]?.let { return it }
        resolveImageUrlFromApi(viewerUrl)?.let {
            cacheImageUrl(viewerUrl, it)
            return it
        }
        val html = fetchPageHtmlWithRetry(viewerUrl, throttle)
        val document = Jsoup.parse(html, viewerUrl)
        val wantOriginal = prefs.wantOriginal && prefs.hasLoginCookie
        return parseImageUrl(document, wantOriginal).also { cacheImageUrl(viewerUrl, it) }
    }

/**
     * The gallery page exposes `showkey`, and each thumbnail link carries an `imgkey`; posting both to
     * `api.php` returns the page's image URL without the 30 KB viewer page. Falls back to HTML when the
     * gallery page (or the API) is unavailable.
     */
    private suspend fun resolveImageUrlFromApi(viewerUrl: String): String? {
        val url = viewerUrl.toHttpUrlOrNull() ?: return null
        val segments = url.pathSegments
        if (segments.size < 3 || segments[0] != "s") {
            EhLog.line("api skip: not a viewer url $viewerUrl")
            return null
        }
        val imgkey = segments[1]
        val parts = segments[2].split('-')
        val gid = parts.getOrNull(0)?.toLongOrNull() ?: return null
        val page = (parts.getOrNull(1)?.toIntOrNull() ?: return null) + 1
        val showkey = showKeyCache[gid] ?: run {
            EhLog.line("api skip: no showkey for gid $gid (cached ${showKeyCache.keys})")
            return null
        }
        val payloadJson = """{"method":"showpage","gid":$gid,"page":$page,"imgkey":"$imgkey","showkey":"$showkey"}"""
        return try {
            val response = client.post(
                "${baseUrl.trimEnd('/')}/api.php",
                pageHeaders(viewerUrl).newBuilder().add("Content-Type", "application/json").build(),
                Fetch.NONE,
                payloadJson.toRequestBody("application/json".toMediaType()),
                ensureSuccess = false,
            )
            if (!response.isSuccessful) {
                EhLog.line("api.php showpage HTTP ${response.code} for page $page")
                return null
            }
            val payload = response.body.string()
            if (payload.contains("\"error\"")) {
                EhLog.line("api.php showpage error for page $page: ${payload.take(120)}")
                return null
            }
            Regex("""src="([^"]+)"""").find(JSONObject(payload).optString("i3"))?.groupValues?.get(1)
                .also { EhLog.line("api page $page -> ${it?.take(80)}") }
        } catch (e: Exception) {
            EhLog.line("api.php showpage failed for page $page: ${e.message}")
            null
        }
    }

    private fun parseShowKey(document: org.jsoup.nodes.Document): String? = Regex("""var showkey="([0-9a-z]+)";""").find(document.html())?.groupValues?.get(1)
    private fun cacheImageUrl(viewerUrl: String, imageUrl: String) {
        imageUrlCache[viewerUrl] = imageUrl
        if (imageUrlCache.size > MAX_IMAGE_CACHE_ENTRIES) {
            imageUrlCache.keys.firstOrNull()?.let(imageUrlCache::remove)
        }
    }

    override fun getImageRequest(page: Page): Request {
        val imageHeaders = Headers.Builder()
            .add("Referer", page.url)
            .add("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            .add("Connection", "keep-alive")
            .add(EhentaiInterceptor.VIEWER_URL_HEADER, page.url)
            .build()
        return GET(imageUrlCache[page.url] ?: page.imageUrl!!, imageHeaders)
    }

    override fun getHomeUrl(): String = baseUrl

    override fun getMangaUrl(manga: SManga): String = absoluteUrl(manga.url)

    override fun getChapterUrl(chapter: SChapter): String = absoluteUrl(chapter.url)

    override fun getFilterList(data: JsonElement?): FilterList = ehentaiFilterList(prefs.favoriteCategoryNames)

    override fun setupPreferenceScreen(screen: PreferenceScreen) = prefs.setupPreferenceScreen(screen)

    private suspend fun fetchPageHtml(url: String, throttle: Boolean = true): String {
        EhLog.line("fetchPageHtml start $url")
        checkExhentaiAccess()
        throttlePageRequest()
        var pending = client.get(url, pageHeaders(url), Fetch.NONE, CacheControl.FORCE_NETWORK)
        if (isCloudflareChallenge(pending)) {
            EhLog.line("cf challenge on $url")
            pending.close()
            val cleared = withTimeoutOrNull(45_000L) { ensureClearance() } == true
            EhLog.line("clearance result=$cleared")
            if (cleared) {
                throttlePageRequest()
                pending = client.get(url, pageHeaders(url), Fetch.NONE, CacheControl.FORCE_NETWORK)
            }
        }
        return pending.use { response ->
            val finalUrl = response.request.url.toString()
            EhLog.line("GET $url -> ${response.code} cf=${response.header("cf-mitigated")} bytes=${response.body.contentLength()} final=$finalUrl")
            response.body.string().also { html -> rejectLoginPage(finalUrl, html) }
        }
    }

    private suspend fun fetchPageHtmlWithRetry(url: String, throttle: Boolean = true): String {
        if (prefs.guestMode) {
            EhLog.line("guest mode, skip login")
        } else {
            login.ensureLoggedIn()
        }
        var lastError: Exception? = null
        var retryNumber = 0
        while (true) {
            try {
                return fetchPageHtml(url, throttle)
            } catch (error: Exception) {
                lastError = error
                EhLog.error("FAIL $url attempt=${retryNumber + 1}", error)
                if (!EhentaiRetryPolicy.isRetryablePageFailure(error)) break
                retryNumber++
                delay(EhentaiRetryPolicy.retryDelayMs(retryNumber))
            }
        }
        throw Exception(
            "Failed to fetch $url after ${retryNumber + 1} attempts (${lastError.message}). Check the network, User-Agent and 登录 Cookie settings.",
            lastError,
        )
    }

    private fun rejectLoginPage(url: String, html: String) {
        val document = Jsoup.parse(html, url)
        if (html.contains("temporarily banned", ignoreCase = true) ||
            html.contains("excessive request rate", ignoreCase = true)
        ) {
            throw Exception(
                "E-Hentai 暂时限制了当前网络出口。请等待几十秒后重试，或更换 Clash 节点；不要连续刷新关注列表。",
            )
        }
        val redirectedToLogin = url.contains("bounce_login.php") ||
            document.title().contains("Login", ignoreCase = true) ||
            document.selectFirst("form[name=ipb_login_form]") != null
        if (!redirectedToLogin) return

        val endpoint = when {
            url.contains("favorites.php") -> "收藏夹"
            url.contains("/watched") || url.contains("/mytags") -> "关注标签"
            url.toHttpUrl().host == Constants.DOMAIN_EXHENTAI -> "ExHentai"
            else -> "E-Hentai 登录"
        }
        throw Exception(
            "${endpoint}请求返回了登录页。请确认三个 Cookie 来自同一浏览器、同一 Clash 网络出口，且没有复制末尾标点；" +
                "如果刚切换代理，请在当前出口重新登录并重新填写 ipb_member_id、ipb_pass_hash、igneous。",
        )
    }

    /**
     * Cloudflare only sees a browser when the navigation headers are present; a lone `User-Agent`
     * gets the JS challenge, which Mihon cannot solve.
     */
    private fun pageHeaders(url: String): Headers {
        val parsed = url.toHttpUrl()
        val ua = prefs.userAgent
        val major = Regex("""Chrome/(\d+)""").find(ua)?.groupValues?.get(1) ?: "126"
        val android = ua.contains("Android")
        val platform = when {
            android -> "\"Android\""
            ua.contains("Macintosh") -> "\"macOS\""
            ua.contains("Linux") -> "\"Linux\""
            else -> "\"Windows\""
        }
        val brand = "\"Chromium\";v=\"$major\", \"Not/A)Brand\";v=\"24\", \"Google Chrome\";v=\"$major\""
        return Headers.Builder()
            .add("Referer", "${parsed.scheme}://${parsed.host}/")
            .add("User-Agent", ua)
            .add("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7")
            .add("Accept-Language", "en-US,en;q=0.9")
            .add("Upgrade-Insecure-Requests", "1")
            .add("sec-ch-ua", brand)
            .add("sec-ch-ua-mobile", if (android) "?1" else "?0")
            .add("sec-ch-ua-platform", platform)
            .add("Sec-Fetch-Dest", "document")
            .add("Sec-Fetch-Mode", "navigate")
            .add("Sec-Fetch-Site", "none")
            .add("Sec-Fetch-User", "?1")
            .add("priority", "u=0, i")
            .build()
    }

    private fun absoluteUrl(value: String): String {
        val normalized = normalizeUrl(value)
        val parsed = normalized.toHttpUrlOrNull()
        return parsed?.toString() ?: baseUrl.toHttpUrl().resolve(normalized)?.toString()
            ?: throw Exception("Invalid gallery URL: $value")
    }

    private fun relativeUrl(value: String): String {
        val parsed = normalizeUrl(value).toHttpUrlOrNull() ?: return value
        return buildString {
            append(parsed.encodedPath)
            parsed.encodedQuery?.let { append('?').append(it) }
            parsed.encodedFragment?.let { append('#').append(it) }
        }
    }

    private fun normalizeUrl(value: String): String = when {
        value.startsWith("https//", ignoreCase = true) -> "https://${value.substring(7)}"
        value.startsWith("http//", ignoreCase = true) -> "http://${value.substring(6)}"
        else -> value
    }

    private fun String.withNoWarningUrl(): String = toHttpUrl()
        .newBuilder()
        .setQueryParameter("nw", "always")
        .build()
        .toString()

    private fun checkExhentaiAccess() {
        if (isExhentai() && !prefs.hasLoginCookie) {
            throw Exception("exhentai.org requires ipb_member_id / ipb_pass_hash / igneous in the source settings.")
        }
    }

    private fun checkFavoriteAccess() {
        if (!prefs.hasLoginCookie) {
            throw Exception("Favorites require ipb_member_id / ipb_pass_hash / igneous in the source settings.")
        }
    }

    private fun checkWatchedAccess() {
        if (!prefs.hasLoginCookie && prefs.watchedIncludeTags.isEmpty()) {
            throw Exception(
                "我的关注标签需要有效的登录 Cookie。扩展会自动读取 E-Hentai /mytags，再请求服务器的 /watched 最新流。",
            )
        }
    }

    /**
     * Keep a small local copy of the account tag set so login problems are
     * diagnosable without making the watched feed depend on list-page tags.
     * The feed itself remains authoritative for ordering and hidden-tag rules.
     */
    private suspend fun syncAccountTagsIfNeeded() {
        if (!prefs.hasLoginCookie) return
        accountTagSyncMutex.withLock {
            // Re-check after waiting: another request may have refreshed the
            // same account while this request was queued on the mutex.
            if (System.currentTimeMillis() - prefs.accountTagSyncAt < ACCOUNT_TAG_CACHE_TTL_MS) return@withLock

            val tagUrl = Constants.DEFAULT_BASE_URL.toHttpUrl().newBuilder()
                .addPathSegment("mytags")
                .addQueryParameter("tagset", prefs.accountTagSetNumber.toString())
                .build()
                .toString()
            runCatching {
                val document = Jsoup.parse(fetchPageHtmlWithRetry(tagUrl), tagUrl)
                parseAccountTagSet(document)
            }.onSuccess { tagSet ->
                prefs.saveAccountTagSet(tagSet)
            }.onFailure { error ->
                throw Exception(
                    "无法读取 E-Hentai /mytags。请重新获取三个 Cookie，并确保它们来自当前 Clash 节点和同一个浏览器会话。",
                    error,
                )
            }
        }
    }

    private fun isExhentai(): Boolean = baseUrl.toHttpUrl().host == Constants.DOMAIN_EXHENTAI

    private suspend fun throttlePageRequest() {
        val intervalMs = prefs.requestIntervalMs
        if (intervalMs <= 0L) return
        while (true) {
            val now = System.currentTimeMillis()
            val last = lastPageRequestAt.get()
            val waitMs = intervalMs - (now - last)
            if (waitMs <= 0L) {
                if (lastPageRequestAt.compareAndSet(last, now)) return
            } else {
                delay(waitMs)
            }
        }
    }

    private fun galleryId(url: String): Long = url.substringAfter("/g/", "0").substringBefore('/').toLongOrNull() ?: 0L

    private fun mangaTags(manga: SManga): Set<String> = manga.genre
        ?.split(',')
        ?.mapNotNull(::canonicalTag)
        ?.toSet()
        .orEmpty()

    private fun watchedTagFilterValues(
        filters: FilterList,
        type: Class<out Filter.Text>,
        fallback: List<String>,
    ): List<String> {
        val value = filters.firstOrNull { type.isInstance(it) }
            ?.let { (it as Filter.Text).state }
            ?.trim()
            .orEmpty()
        val additional = value.split(',', '\n', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return (fallback + additional).distinct()
    }

    companion object {
        private const val MAX_INCLUDED_TERMS = 5
        private const val MAX_EXCLUDED_TERMS = 10
        private const val MAX_IMAGE_CACHE_ENTRIES = 512
        private const val MAX_PAGE_CURSOR_ENTRIES = 128
        private const val MAX_WATCHED_FEED_ENTRIES = 32
        private const val ACCOUNT_TAG_CACHE_TTL_MS = 10 * 60 * 1000L
    }
}

private class EhentaiCookieJar : CookieJar {
    private val storedCookies = ConcurrentHashMap<String, List<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val existing = storedCookies[url.host].orEmpty()
        val merged = (existing + cookies)
            .filter { it.expiresAt > System.currentTimeMillis() }
            .associateBy { it.name + "\u0000" + it.domain + "\u0000" + it.path }
            .values
            .toList()
        storedCookies[url.host] = merged
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = storedCookies.values
        .asSequence()
        .flatten()
        .filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
        .toList()
}
