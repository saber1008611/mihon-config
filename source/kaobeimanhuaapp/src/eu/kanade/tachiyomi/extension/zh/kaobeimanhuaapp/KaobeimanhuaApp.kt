package eu.kanade.tachiyomi.extension.zh.kaobeimanhuaapp

import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.preference.ListPreference
import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.fetch
import keiyoushi.network.get
import keiyoushi.network.rateLimit
import keiyoushi.source.KeiSource
import keiyoushi.source.SMangaUpdate
import keiyoushi.utils.firstInstanceOrNull
import keiyoushi.utils.getPreferencesLazy
import keiyoushi.utils.parseAs
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.time.Duration.Companion.milliseconds

/**
 * Reads the site the way its own Android app does: every API call carries the app's identity
 * headers, an HMAC-SHA256 signature over the second-resolution timestamp, and the app's query
 * rewriting, and chapter lists and pages come from the app endpoints rather than the HTML ones.
 *
 * `210` is a one hour lockout the server names as a cracked client. It is keyed on the address and
 * the device identity, not on one bad request: the same lock hits the reference app on the same
 * connection, so it is answered by keeping the request pattern identical to a phone in a person's
 * hand — one call at a time, images fetched with no headers at all — and never by retrying.
 */
@Source
abstract class KaobeimanhuaApp :
    KeiSource(),
    ConfigurableSource {

    private val pref by getPreferencesLazy()

    private val imageWidth get() = pref.getString(PREF_IMAGE_WIDTH, "1500") ?: "1500"

    private val identity by lazy { AppIdentity(pref) }

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        ListPreference(screen.context).apply {
            key = PREF_IMAGE_WIDTH
            title = "圖片畫質"
            entries = arrayOf("流暢 800px（省流量，翻頁快）", "高清 1500px（站點默認）")
            entryValues = arrayOf("800", "1500")
            setDefaultValue("1500")
            summary = "%s"
        }.also(screen::addPreference)
    }

    // The app is one request at a time because a person drives it; Mihon's library update is not.
    // A 500 ms floor between API calls keeps the request pattern inside what a phone does by hand.
    override fun OkHttpClient.Builder.configureClient() = rateLimit(2, interval = 500.milliseconds) { it.host in API_HOSTS }
        .addInterceptor(ImageHostFailover())

    private val preferredHost = AtomicReference(API_HOSTS.first())
    private val dumpOnce = java.util.concurrent.atomic.AtomicBoolean(false)

    override suspend fun getPopularManga(page: Int): MangasPage = getComics(page, "-popular", null)

    override suspend fun getLatestUpdates(page: Int): MangasPage = getComics(page, "-datetime_updated", null)

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        if (query.isBlank()) {
            val ordering = filters.firstInstanceOrNull<SortFilter>()?.ordering ?: "-datetime_updated"
            return getComics(page, ordering, filters.firstInstanceOrNull<ThemeFilter>()?.selected)
        }
        return apiResults(
            "search/comic",
            "q" to query.trim(),
            "limit" to PAGE_SIZE.toString(),
            "offset" to ((page - 1) * PAGE_SIZE).toString(),
        ).parseAs<ComicListDto>().toMangasPage()
    }

    private suspend fun getComics(page: Int, ordering: String, theme: String?): MangasPage = apiResults(
        "comics",
        "free_type" to "1",
        "ordering" to ordering,
        "theme" to theme,
        "limit" to PAGE_SIZE.toString(),
        "offset" to ((page - 1) * PAGE_SIZE).toString(),
    ).parseAs<ComicListDto>().toMangasPage()

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (url.host.removePrefix("www.") !in DOMAINS) return null
        val segments = url.pathSegments
        val pathWord = when {
            segments[0] == "comic" -> segments.getOrNull(1)
            segments[0] != "h5" -> null
            segments.getOrNull(1) == "details" -> segments.getOrNull(3)
            segments.getOrNull(1) == "comicContent" -> segments.getOrNull(2)
            else -> null
        }?.takeIf { it.isNotEmpty() } ?: return null
        return getComic(pathWord).comic.toSMangaDetails().apply { initialized = true }
    }

    override fun getMangaUrl(manga: SManga): String = "$baseUrl/${manga.url.trimStart('/')}"

    override fun getChapterUrl(chapter: SChapter): String {
        val (pathWord, uuid) = chapter.parts()
        return "$baseUrl/comic/$pathWord/chapter/$uuid"
    }

    override suspend fun fetchMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val details = if (fetchDetails || fetchChapters) {
            try {
                getComic(manga.pathWord)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
        val chapterList = when {
            !fetchChapters -> chapters
            else -> {
                val groups = details?.groups?.takeIf { it.isNotEmpty() }
                    ?: mapOf("default" to GroupDto("default", "默認"))
                // The app opens a comic on its `default` group and asks for another group only when
                // the reader picks that tab. Asking for every group up front is what a scraper does,
                // and a group the guest may not read answers 210, which starts the server's hour.
                // Only the two public groups are safe: a translation team's group is member-only and
                // answers 210 to a guest, so it is never requested.
                val public = listOfNotNull(groups["default"], groups["tankobon"])
                if (public.isEmpty()) {
                    throw Exception("[直連] 此作品只有漢化組分組（${groups.keys}），遊客不可讀")
                }
                Log.i(TAG, "catalog groups of ${manga.pathWord} = ${groups.keys}, using ${public.map { it.pathWord }}")
                var list: List<SChapter> = emptyList()
                for (group in public) {
                    list = getChapters(manga.pathWord, group)
                    if (list.isNotEmpty()) break
                }
                list
            }
        }
        return SMangaUpdate(details?.comic?.toSMangaDetails() ?: manga, chapterList)
    }

    private suspend fun getComic(pathWord: String): ComicDetailsDto = apiResults("comic2/$pathWord").parseAs()

    private suspend fun getChapters(pathWord: String, group: GroupDto): List<SChapter> {
        val chapters = mutableListOf<ChapterDto>()
        while (true) {
            val page = apiResults(
                "comic/$pathWord/group/${group.pathWord}/chapters",
                "limit" to CHAPTER_PAGE_SIZE.toString(),
                "offset" to chapters.size.toString(),
            ).parseAs<ChapterListDto>()
            chapters += page.list
            Log.i(TAG, "group=${group.pathWord} total=${page.total} got=${page.list.size}")
            if (page.list.isEmpty() || chapters.size >= page.total) break
        }
        return chapters.asReversed().map { it.toSChapter(group) }
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val (pathWord, uuid) = chapter.parts()
        val pages = withWidth(
            apiResults("comic/$pathWord/chapter2/$uuid", noAuth = true)
                .parseAs<ChapterPagesDto>()
                .toPages(),
        )
        return pages.mapIndexed { index, url -> Page(index, imageUrl = url) }
    }

    override fun getFilterList(data: JsonElement?): FilterList = FilterList(
        Filter.Header("輸入關鍵字搜尋時，篩選不會生效"),
        SortFilter(),
        ThemeFilter(),
    )

    // Images come off the resource CDN and the app asks for them with no headers at all: no
    // identity, no token, no referer. Sending the API identity to an image URL is the one thing an
    // official install never does, so nothing is added here.
    override fun getImageRequest(page: Page): Request = Request.Builder()
        .url(page.imageUrl!!)
        .fetch(Fetch.NONE)
        .build()

    /**
     * The headers the app sends: its identity, the signed timestamp, and a bare guest token. A
     * browser header here, or an app header missing, is what the API reads as a cracked client.
     */
    private fun appHeaders(): Headers {
        val timestamp = (System.currentTimeMillis() / 1000).toString()
        return Headers.Builder()
            .set("User-Agent", "COPY/$APP_VERSION")
            .set("source", "copyApp")
            .set("version", APP_VERSION)
            .set("versioncode", APP_VERSION_CODE)
            .set("platform", APP_PLATFORM)
            .set("region", "0")
            .set("webp", "1")
            .set("Accept", "application/json")
            .set("Accept-Language", "")
            .set("Content-Type", "application/x-www-form-urlencoded")
            .set("referer", "com.copymanga.app-$APP_VERSION")
            .set("device", identity.device)
            .set("deviceinfo", identity.deviceInfo)
            .set("pseudoid", identity.pseudoId)
            .set("umstring", identity.umString)
            .set("dt", identity.dateHeader)
            .set("X-auth-timestamp", timestamp)
            .set("X-auth-signature", identity.signature(timestamp))
            .set("Authorization", "Token")
            .build()
    }

    /**
     * The app drops the web's query keys and adds its own, so the same endpoints see the same
     * parameters as they do from the app.
     */
    private fun appQuery(path: String, query: Array<out Pair<String, String?>>): List<Pair<String, String>> {
        val result = query
            .filter { it.second != null && it.first !in DROPPED_QUERY }
            .map { it.first to it.second!! }
            .toMutableList()
        result += "platform" to APP_PLATFORM
        if (path == SEARCH_PATH && result.none { it.first == "q_type" }) {
            result += "q_type" to ""
        }
        if (COMIC2_PATH.matches(path) || path.contains("/chapter2/") || path.endsWith("/chapters")) {
            result.removeAll { it.first == "in_mainland" || it.first == "request_id" }
            result += "in_mainland" to "false"
            // The app's logged URLs for these paths carry no `request_id` at all, so neither do ours:
            // an extra key is a difference the server can see.
        }
        return result
    }

    /**
     * Tries the API hosts in order, starting from the last one that answered. A server answer ends
     * the rotation: only a transport failure means the next host may work.
     */
    private suspend fun apiResults(
        path: String,
        vararg query: Pair<String, String?>,
        noAuth: Boolean = false,
    ): JsonElement {
        checkLock()
        var message: String? = null
        var failure: Exception? = null
        val preferred = preferredHost.get()
        for (host in listOf(preferred) + API_HOSTS.filter { it != preferred }) {
            val url = "https://$host/api/v3".toHttpUrl().newBuilder()
                .addPathSegments(path)
                .apply { appQuery(path, query).forEach { (name, value) -> addQueryParameter(name, value) } }
                .build()
            val headers = appHeaders().newBuilder().apply { if (noAuth) set("X-No-Auth", "1") }.build()
            if (dumpOnce.compareAndSet(false, true)) Log.i(TAG, "url=$url headers=$headers")
            val body = try {
                client.get(url, headers, Fetch.NONE).body.string()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                Log.w(TAG, "transport fail $host: ${e.message}")
                continue
            }
            val response = try {
                body.parseAs<ResponseDto>()
            } catch (e: Exception) {
                throw Exception("[直連] 返回非 JSON")
            }
            Log.i(TAG, "${response.code} $url")
            if (response.code == 200) {
                preferredHost.set(host)
                return response.results ?: throw Exception(NOT_JSON)
            }

            if (response.code == LOCK_CODE && DELISTED.containsMatchIn(response.message.orEmpty().trimStart())) {
                throw Exception("[直連] ${response.message.orEmpty()}")
            }
            if (response.code == LOCK_CODE) {
                // Every hit restarts the server's hour, so the source stops asking instead of
                // retrying: the lock is written down and the next attempt is refused locally.
                startLock()
                Log.w(TAG, "210 $url msg=${response.message.orEmpty()} body=${body.take(240)}")
                throw Exception("[直連] [${response.code}] ${response.message.orEmpty()}")
            }
            Log.w(TAG, "${response.code} on $url")
            message = "[${response.code}] ${response.message.orEmpty()}"
            break
        }
        throw Exception("[直連] " + (message ?: failure?.message ?: REQUEST_FAILED))
    }

    private fun startLock() {
        pref.edit().putLong(PREF_LOCK_UNTIL, System.currentTimeMillis() + LOCK_DURATION).apply()
    }

    private fun checkLock() {
        val left = pref.getLong(PREF_LOCK_UNTIL, 0L) - System.currentTimeMillis()
        if (left > 0) {
            val minutes = (left + 59_999) / 60_000
            throw Exception("[直連] 風控冷卻中，還需 $minutes 分鐘；這期間任何請求都會讓服務端重新計時")
        }
    }

    // Library rows written by the previous source use "/comic/<pathWord>" and "<pathWord>/chapter/<uuid>"
    private val SManga.pathWord get() = url.trimEnd('/').substringAfterLast('/')

    private fun SChapter.parts(): Pair<String, String> {
        val parts = url.trim('/').split('/')
        val at = parts.indexOf("chapter")
        return if (at > 0 && parts.size > at + 1) parts[at - 1] to parts[at + 1] else parts[0] to parts.getOrElse(1) { "" }
    }

    private fun withWidth(urls: List<String>) = urls.map { url ->
        if (IMAGE_SIZE.containsMatchIn(url)) url.replace(IMAGE_SIZE) { ".c${imageWidth}x${it.groupValues[1]}" } else url
    }

    private class AppIdentity(private val pref: SharedPreferences) {
        val pseudoId: String = stored(PREF_PSEUDO_ID) { newId(PSEUDO_ID_LENGTH) }
        val umString: String = stored(PREF_UM_STRING) { newId(UM_STRING_LENGTH) }

        // The app sends Build.ID as `device` and "MODEL-DEVICE" as `deviceinfo`, not the androidId
        val device: String = Build.ID.takeIf { it.isNotBlank() } ?: UNKNOWN_DEVICE
        val deviceInfo: String = "${Build.MODEL}-${Build.DEVICE}".takeIf { it != "-" } ?: UNKNOWN_DEVICE
        val dateHeader: String get() = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())

        fun signature(timestamp: String): String = hmacHex(TAP, timestamp)

        private fun stored(key: String, generate: () -> String): String {
            pref.getString(key, null)?.takeIf { it.isNotBlank() }?.let { return it }
            return generate().also { pref.edit().putString(key, it).apply() }
        }

        private fun newId(length: Int) = UUID.randomUUID().toString().replace("-", "").take(length)

        private fun hmacHex(key: String, message: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key.toByteArray(), "HmacSHA256"))
            return mac.doFinal(message.toByteArray()).joinToString("") {
                (it.toInt() and 0xFF).toString(16).padStart(2, '0')
            }
        }
    }

    companion object {
        private const val APP_VERSION = "3.1.1"
        private const val APP_VERSION_CODE = "85"
        private const val APP_PLATFORM = "3"

        // The signature key the app ships with: the server checks the signature, not the key
        private const val TAP = "3af08590311032efe0660550a0563a53"

        private const val PSEUDO_ID_LENGTH = 16
        private const val UM_STRING_LENGTH = 32
        private const val UNKNOWN_DEVICE = "unknown"

        private const val TAG = "KaobeiDirect"
        private val DELISTED = Regex("[该該此本]?(作品|漫画|漫畫)已[经經]?被?(下架|合[并併])")
        private const val PREF_PSEUDO_ID = "APP_PSEUDO_ID_2"
        private const val PREF_UM_STRING = "APP_UM_STRING_2"
        private const val PREF_LOCK_UNTIL = "LOCK_UNTIL_2"
        private const val LOCK_DURATION = 60L * 60 * 1000

        private const val PAGE_SIZE = 30
        private const val CHAPTER_PAGE_SIZE = 100
        private const val LOCK_CODE = 210

        private const val NOT_JSON = "站點返回了非 JSON 響應（可能是維護頁），請稍後重試"
        private const val REQUEST_FAILED = "請求失敗"

        private const val PREF_IMAGE_WIDTH = "IMAGE_WIDTH"
        private const val SEARCH_PATH = "search/comic"
        private val COMIC2_PATH = Regex("comic2/[^/]+")
        private val IMAGE_SIZE = Regex("\\.c\\d+x(\\.\\w+)$")
        private val DROPPED_QUERY = setOf("_t", "_update", "platform")

        // The app talks to its own API hosts; the older ones are the web hosts, and calling an
        // app endpoint on a web host is what the site answers with the cracked-client notice
        private val API_HOSTS = listOf(
            "api.copy202601.com",
            "api.copy202602.com",
            "api.copy4000.com",
        )

        private val DOMAINS = setOf("mangacopy.com", "copy4000.com", "copy5000.com", "copy20.com", "copymanga.fun")
    }
}

// The images live on per-comic subdomains of the same domain, and one of them being unreachable is common
private class ImageHostFailover : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        if (!host.endsWith(".mangafunb.fun")) return chain.proceed(request)

        var failure: IOException? = null
        val candidates = listOf(host) + SUBDOMAINS.map { "$it.mangafunb.fun" }.filter { it != host }
        for (candidate in candidates) {
            val retry = request.newBuilder()
                .url(request.url.newBuilder().host(candidate).build())
                .build()
            try {
                return chain.proceed(retry)
            } catch (e: IOException) {
                failure = e
            }
        }
        throw failure ?: IOException("$host unreachable")
    }

    private companion object {
        val SUBDOMAINS = listOf("sd", "sg", "sm", "sw", "st", "sx", "s3")
    }
}
