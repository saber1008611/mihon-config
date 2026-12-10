package eu.kanade.tachiyomi.extension.zh.wnacg

import androidx.preference.PreferenceScreen
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.get
import keiyoushi.source.KeiSource
import keiyoushi.source.SMangaUpdate
import keiyoushi.utils.firstInstanceOrNull
import keiyoushi.utils.getPreferences
import keiyoushi.utils.parseAs
import keiyoushi.utils.tryParseDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

@Source
abstract class WnacgApp :
    KeiSource(),
    ConfigurableSource {
    private val preferences = getPreferences { }

    // 接口與圖片都是「誰快用誰」：真實請求耗時就是樣本，啟動後幾次請求內就收斂到最快的線路
    private val apiPicker = LinePicker(API_SEEDS.mapNotNull { it.toHttpUrlOrNull()?.host })
    private val imagePicker = LinePicker(preferences.imageDomains, bySpeed = true)
    private val imageMeasured = AtomicBoolean(false)
    private val measureScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 降質 WebP 可用性（null = 還沒試過），見 lqWorks()
    @Volatile private var lqAvailable: Boolean? = null
    @Volatile private var lqCheckedAt: Long? = null

    override fun Headers.Builder.configureHeaders(): Headers.Builder = set("User-Agent", USER_AGENT)

    override suspend fun fetchBaseUrls(client: OkHttpClient): List<String> {
        for (seed in API_SEEDS) {
            try {
                val url =
                    seed
                        .toHttpUrl()
                        .newBuilder()
                        .addQueryParameter("ctl", "api")
                        .addQueryParameter("act", "app_config")
                        .build()
                val envelope =
                    withTimeout(SEED_TIMEOUT_MS) {
                        client
                            .get(url, Fetch.XHR)
                            .parseAs<Envelope<ConfigData>>()
                    }
                val config =
                    envelope.data
                        ?.payload
                        ?.parseAs<ConfigPayload>()
                        ?: continue

                val imgDomains =
                    config.domains.img
                        .map {
                            it
                                .trim()
                                .removePrefix("https://")
                                .removePrefix("http://")
                                .trimEnd('/')
                        }.filter(String::isNotEmpty)
                if (imgDomains.isNotEmpty()) {
                    // app_config 的第一項是 qy0.ru（國內直連 000），不能照抄；
                    // 候選 = 下發的 + 內建實測清單，真正的快慢由第一次看章節時按實際下載速度量出來。
                    val ordered = (imgDomains + preferences.imageDomains).distinct()
                    preferences
                        .edit()
                        .putString(IMG_DOMAINS_PREF, ordered.joinToString(","))
                        .apply()
                    imagePicker.reset(ordered)
                }

                val apiDomains =
                    config.domains.api
                        .map { it.trimEnd('/') }
                        .filter(String::isNotEmpty)
                if (apiDomains.isNotEmpty()) {
                    preferences
                        .edit()
                        .putString(API_DOMAINS_PREF, apiDomains.joinToString(","))
                        .apply()
                    apiPicker.reset(apiDomains.mapNotNull { it.toHttpUrlOrNull()?.host })
                    return apiDomains
                }
            } catch (_: Exception) {
            }
        }
        return emptyList()
    }

    /**
     * 量圖床速度要花幾秒，**不能擋住取圖的請求**：先讓這一章立刻用目前最快的圖床出圖，
     * 量測在背景跑完，下一章開始就用實測最快的。量測失敗不影響任何流程。
     */
    private fun warmUpImageHosts(sampleUrl: String) {
        if (!imageMeasured.compareAndSet(false, true)) return
        if (preferences.imageDomain.isNotEmpty()) return
        measureScope.launch {
            runCatching { measureImageHosts(sampleUrl) }
        }
    }

    /**
     * 用真實的圖片 URL 併發量一遍每台圖床的下載速度（各取前 32KB），
     * 之後就一直用最快的那台。圖床「首字節很快、吞吐很慢」的情況很常見，
     * 光探根域名或只量延遲都會挑錯，所以這裡量的是字節/毫秒。
     */
    private suspend fun measureImageHosts(sampleUrl: String) {

        val template = (if (sampleUrl.startsWith("//")) "https:$sampleUrl" else sampleUrl).toHttpUrlOrNull() ?: return
        val prefix =
            when {
                template.host == WNACG_IMAGE_HOST -> ""
                template.host.endsWith(".$WNACG_IMAGE_HOST") -> template.host.removeSuffix(".$WNACG_IMAGE_HOST")
                else -> return
            }
        val candidates =
            imagePicker
                .order()
                .filterNot { imagePicker.isCoolingDown(it) }
                .take(5)
                .map { domain -> if (prefix.isEmpty()) domain else "$prefix.$domain" }
                .ifEmpty { listOf(template.host) }

        coroutineScope {
            candidates
                .map { host ->
                    async {
                        val started = System.nanoTime()
                        val bytes =
                            runCatching {
                                withTimeout(IMG_PROBE_TIMEOUT_MS) {
                                    client
                                        .get(
                                            template.newBuilder().host(host).build(),
                                            Fetch.IMAGE,
                                            ensureSuccess = false,
                                        ).use { response ->
                                            if (!response.isSuccessful) return@use 0L
                                            val source = response.body.source()
                                            val sink = Buffer()
                                            var total = 0L
                                            while (total < IMG_PROBE_BYTES) {
                                                val read = source.read(sink, 16 * 1024L)
                                                if (read == -1L) break
                                                total += read
                                                sink.clear()
                                            }
                                            total
                                        }
                                }
                            }.getOrDefault(0L)
                        val millis = (System.nanoTime() - started) / 1_000_000.0
                                        val domain = if (prefix.isEmpty()) host else host.removeSuffix(".$prefix")
                        if (bytes > 0L) {
                            imagePicker.recordSpeed(domain, millis, bytes)
                        } else {
                            imagePicker.fail(domain, 300_000L)
                        }
                    }
                }.awaitAll()
        }
    }

    override suspend fun getPopularManga(page: Int): MangasPage = rankingPage(page, DEFAULT_PERIOD)

    override suspend fun getLatestUpdates(page: Int): MangasPage = albumPage(page, cateId = 0)

    override suspend fun getSearchMangaList(
        page: Int,
        query: String,
        filters: FilterList,
    ): MangasPage {
        val tag =
            filters
                .firstInstanceOrNull<TagFilter>()
                ?.state
                ?.trim()
                .orEmpty()
        val keyword = listOf(query.trim(), tag).filter(String::isNotEmpty).joinToString(" ")

        if (keyword.isNotEmpty()) {
            return searchPage(page, keyword)
        }

        val cateId = filters.firstInstanceOrNull<CategoryFilter>()?.selectedId() ?: 0
        if (cateId != 0) {
            return albumPage(page, cateId)
        }

        val period = filters.firstInstanceOrNull<RankingFilter>()?.period() ?: DEFAULT_PERIOD
        return rankingPage(page, period)
    }

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        val aid = aidFrom(url.toString()) ?: return null
        return detail(aid).toSManga().also { it.initialized = true }
    }

    override suspend fun fetchMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val aid = aidFrom(manga.url) ?: throw IOException("無法解析相冊 ID")
        val dto = detail(aid)

        return SMangaUpdate(
            if (fetchDetails) dto.toSManga() else manga,
            if (fetchChapters) listOf(dto.toChapter(manga)) else chapters,
        )
    }

    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val aid = aidFrom(chapter.url) ?: throw IOException("無法解析相冊 ID")
        val data = pages(aid)
        val useLq = preferences.useLq

        // 降質 WebP 不是每條線路都給（實測 webp.* 鏡像會回 403），
        // 先用第一張試一次：拿不到就整章退回原圖，
        // 否則每張圖都要在六台鏡像上各撞一次 403，一頁要等好幾秒。
        val lqUsable = useLq && data.pages.firstOrNull()?.lq?.isNotBlank() == true &&
            runCatching { lqWorks(data.pages.first().lq!!.toImageUrl()) }.getOrDefault(false)

        val raws =
            data.pages.map { page ->
                if (lqUsable) {
                    page.lq?.takeIf(String::isNotBlank) ?: page.url
                } else {
                    page.url
                }
            }

        raws.firstOrNull()?.let { warmUpImageHosts(it) }

        val pages = raws.mapIndexed { index, raw -> Page(index, imageUrl = raw.toImageUrl()) }
        return pages
    }

    override val supportsFilterFetching: Boolean get() = true

    override suspend fun fetchFilterData(): JsonElement = client.get(apiUrl("category_tree"), Fetch.XHR).parseAs<JsonElement>()

    override fun getFilterList(data: JsonElement?): FilterList {
        val tree =
            data
                ?.let {
                    runCatching { it.parseAs<Envelope<CategoryTreeDto>>().data?.tree }
                        .getOrNull()
                        ?.takeIf { list -> list.isNotEmpty() }
                }
                ?: FALLBACK_CATEGORIES

        return FilterList(
            Filter.Header("分類僅在關鍵詞為空時生效；填寫關鍵詞時使用站內全文搜索"),
            CategoryFilter(tree.toCategoryEntries()),
            Filter.Separator(),
            Filter.Header("排行僅在關鍵詞和分類都為空時生效"),
            RankingFilter(),
            Filter.Separator(),
            Filter.Header("標籤會以空格拼接到關鍵詞，多個條件同時匹配"),
            TagFilter(),
        )
    }

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        screen.addPreference(apiLinePreference(screen.context, (preferences.apiDomains + API_SEEDS).distinct()))
        screen.addPreference(imageDomainPreference(screen.context, preferences.imageDomains))
        screen.addPreference(lowQualityPreference(screen.context))
    }

    override fun getMangaUrl(manga: SManga): String {
        val aid = aidFrom(manga.url) ?: return super.getMangaUrl(manga)
        return "https://www.wnacg.com/photos-index-aid-$aid.html"
    }

    override fun getChapterUrl(chapter: SChapter): String {
        val aid = aidFrom(chapter.url) ?: return super.getChapterUrl(chapter)
        return "https://www.wnacg.com/photos-index-aid-$aid.html"
    }

    private suspend fun albumPage(
        page: Int,
        cateId: Int,
    ): MangasPage {
        val data =
            client
                .get(
                    apiUrl(
                        "albums",
                        "cate_id" to cateId.toString(),
                        "page" to page.toString(),
                        "limit" to PAGE_SIZE.toString(),
                    ),
                    Fetch.XHR,
                ).parseAs<Envelope<AlbumListDto>>()
                .requireData()

        return MangasPage(data.list.map { it.toSManga() }, data.page < data.pages)
    }

    private suspend fun rankingPage(
        page: Int,
        period: String,
    ): MangasPage {
        val data =
            client
                .get(
                    apiUrl("ranking", "type" to period, "page" to page.toString()),
                    Fetch.XHR,
                ).parseAs<Envelope<RankingDto>>()
                .requireData()

        val hasNext = data.list.size >= RANKING_PAGE_SIZE && data.ended == 0
        return MangasPage(data.list.map { it.toSManga() }, hasNext)
    }

    private suspend fun searchPage(
        page: Int,
        keyword: String,
    ): MangasPage {
        val data =
            client
                .get(
                    apiUrl(
                        "search",
                        "kw" to keyword,
                        "page" to page.toString(),
                        "limit" to PAGE_SIZE.toString(),
                    ),
                    Fetch.XHR,
                ).parseAs<Envelope<SearchDto>>()
                .requireData()

        return MangasPage(data.list.map { it.toSManga() }, !data.ended && data.list.isNotEmpty())
    }

    private suspend fun detail(aid: Long): DetailDto = client
        .get(apiUrl("detail", "aid" to aid.toString()), Fetch.XHR)
        .parseAs<Envelope<DetailDto>>()
        .requireData()

    private suspend fun pages(aid: Long): PagesDto = client
        .get(apiUrl("pages", "aid" to aid.toString()), Fetch.XHR)
        .parseAs<Envelope<PagesDto>>()
        .requireData()

    private fun apiUrl(
        action: String,
        vararg params: Pair<String, String>,
    ): HttpUrl = apiBase()
        .toHttpUrl()
        .newBuilder()
        .addQueryParameter("ctl", "api")
        .addQueryParameter("act", action)
        .apply { params.forEach { (key, value) -> addQueryParameter(key, value) } }
        .build()

    override fun OkHttpClient.Builder.configureClient() = apply {
        addInterceptor(::handleApiHostFailure)
        addInterceptor(::handleImageHostFailure)
    }

    private val apiBaseUrls: List<String>
        get() = (preferences.apiDomains + API_SEEDS)
            .map { it.trimEnd('/') }
            .filter { it.toHttpUrlOrNull() != null }
            .distinct()

    private val apiHosts: Set<String>
        get() = (apiBaseUrls + baseUrl).mapNotNull { it.toHttpUrlOrNull()?.host }.toSet() + apiPicker.order()

    private fun apiBase(): String = preferences.apiLine
        .trimEnd('/')
        .takeIf { it.isNotEmpty() && it in apiBaseUrls }
        ?: "https://${apiPicker.best()}"

    /**
     * 接口線路自動切換：按實測耗時排序，最快的一台失敗就換下一台並重試一次；
     * 手動選了線路時不動使用者的選擇。
     */
    private fun handleApiHostFailure(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        if (url.host !in apiHosts) return chain.proceed(request)

        val manual = preferences.apiLine.isNotEmpty()
        val started = System.nanoTime()
        val response = try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (!chain.call().isCanceled()) apiPicker.fail(url.host)
            throw e
        }
        val elapsed = (System.nanoTime() - started) / 1_000_000.0
        if (response.isSuccessful) apiPicker.record(url.host, elapsed)

        if (manual) return response
        if (request.method != "GET" || response.code < 500 || response.priorResponse != null) return response
        if (chain.call().isCanceled()) return response

        apiPicker.fail(url.host, 30_000L)
        val nextHost = apiPicker.order().firstOrNull { it != url.host } ?: return response
        response.close()
        return chain.proceed(
            request
                .newBuilder()
                .url(url.newBuilder().host(nextHost).build())
                .build(),
        )
    }

    /**
     * 圖片域名自動切換：按實測耗時排序（手動選了鏡像就只走那一個），
     * 取不到圖（連不上、非圖片、404/5xx）就換下一個，失敗的進冷卻。
     */
    private fun handleImageHostFailure(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val domains = preferences.imageDomains
        val current = domains.firstOrNull { url.host == it || url.host.endsWith(".$it") }
            ?: return chain.proceed(request)
        val prefix = if (url.host == current) "" else url.host.removeSuffix(".$current")

        val manual = preferences.imageDomain
        val order = when {
            manual.isNotEmpty() -> listOf(manual)
            imagePicker.hasSamples() -> imagePicker.order()
            // 還沒測速：直接用內建實測可用、最快的幾台，避免先撞死域名
            else -> DEFAULT_IMG_DOMAINS
        }
        val hosts = order.distinct().map { if (prefix.isEmpty()) it else "$prefix.$it" }

        var last: Exception? = null
        for (host in hosts) {
            if (chain.call().isCanceled()) throw IOException("Canceled")
            val attempt = if (host == url.host) {
                request
            } else {
                request.newBuilder().url(url.newBuilder().host(host).build()).build()
            }
            val bare = bareDomain(host, prefix)
            val started = System.nanoTime()
            val response = try {
                chain.proceed(attempt)
            } catch (e: IOException) {
                if (chain.call().isCanceled()) throw e
                imagePicker.fail(bare)
                last = e
                continue
            }
            if (isImageResponse(response)) {
                imagePicker.record(bare, (System.nanoTime() - started) / 1_000_000.0)
                return response
            }
            response.close()
            // 403 是「這條線不給這個前綴」（例如 webp.* 整片被擋），換鏡像結果一樣，別再空轉六次
            if (response.code == 403) {
                last = IOException("image HTTP 403 @ $host")
                break
            }
            imagePicker.fail(bare, 30_000L)
            last = IOException("image HTTP ${response.code} @ $host")
        }
        throw last as? IOException ?: IOException("image host unavailable")
    }

    private fun bareDomain(host: String, prefix: String): String =
        if (prefix.isEmpty()) host else host.removeSuffix(".$prefix")

    /** 圖片域名：手動指定優先；還沒測速（例如列表頁封面）時用內建實測最快的那台。 */
    private fun imageHost(): String = preferences.imageDomain.ifEmpty {
        if (imagePicker.hasSamples()) imagePicker.best() else DEFAULT_IMG_DOMAINS.first()
    }

    private fun isImageResponse(response: Response): Boolean =
        response.isSuccessful && response.body.contentType()?.type?.startsWith("image") == true

    /**
     * 試一張降質 WebP：拿得到圖才算可用（403/404 說明這條線根本不給 WebP）。
     * 10 分鐘內只試一次，免得每章都多一個請求。
     */
    private suspend fun lqWorks(url: String): Boolean {
        val now = System.currentTimeMillis()
        val checkedAt = lqCheckedAt
        if (checkedAt != null && now - checkedAt < 600_000L) return lqAvailable == true
        val ok = runCatching {
            withTimeout(3_000L) {
                client
                    .get(url.toHttpUrlOrNull() ?: return@withTimeout false, Fetch.IMAGE, ensureSuccess = false)
                    .use { response -> isImageResponse(response) }
            }
        }.getOrDefault(false)
        lqAvailable = ok
        lqCheckedAt = now
        return ok
    }


    private fun AlbumDto.toSManga(): SManga {
        val dto = this
        return SManga.create().apply {
            url = "/aid/${dto.id}"
            title = dto.title
            thumbnail_url = dto.cover?.takeIf(String::isNotBlank)?.toImageUrl()
        }
    }

    private fun DetailDto.toSManga(): SManga {
        val dto = this
        return SManga.create().apply {
            url = "/aid/${dto.id}"
            title = dto.title
            author = dto.author
            artist = dto.author
            thumbnail_url = dto.cover?.takeIf(String::isNotBlank)?.toImageUrl()
            genre = (listOfNotNull(dto.category) + dto.tags.orEmpty()).distinct().joinToString().ifEmpty { null }
            description = dto.buildDescription()
            status =
                when {
                    dto.isSeries == 0 -> SManga.COMPLETED
                    dto.seriesStatus == 1 -> SManga.ONGOING
                    dto.seriesStatus == 2 -> SManga.COMPLETED
                    else -> SManga.UNKNOWN
                }
            update_strategy = if (dto.isSeries == 1) UpdateStrategy.ALWAYS_UPDATE else UpdateStrategy.ONLY_FETCH_ONCE
        }
    }

    private fun DetailDto.toChapter(manga: SManga): SChapter {
        val dto = this
        return SChapter.create().apply {
            url = manga.url
            name = if (dto.isSeries == 1) "合集全本" else "全本"
            chapter_number = 1f
            date_upload = dto.time?.let {
                CHAPTER_DATE_FORMAT.tryParseDate(it, CHAPTER_ZONE)
            } ?: 0L
        }
    }

    private fun DetailDto.buildDescription(): String {
        val dto = this
        return buildString {
            dto.desc?.trim()?.takeIf(String::isNotEmpty)?.let {
                appendLine(it)
                appendLine()
            }
            dto.category?.let { appendLine("分類：$it") }
            if (dto.isSeries == 1) {
                appendLine("類型：合集")
            } else {
                appendLine("頁數：${dto.pages}")
            }
            dto.author?.let { appendLine("作者：$it") }
            if (dto.favCount > 0) appendLine("收藏：${dto.favCount}")
            if (dto.authorTougao > 0) appendLine("投稿數：${dto.authorTougao}")
        }.trim()
    }

    private fun String.toImageUrl(): String {
        val normalized = if (startsWith("//")) "https:$this" else this
        val url = normalized.toHttpUrlOrNull() ?: return normalized
        val host = url.host
        val prefix =
            when {
                host == WNACG_IMAGE_HOST -> ""
                host.endsWith(".$WNACG_IMAGE_HOST") -> host.removeSuffix(".$WNACG_IMAGE_HOST")
                else -> return normalized
            }

        val domain = imageHost()
        val newHost = if (prefix.isEmpty()) domain else "$prefix.$domain"
        return url
            .newBuilder()
            .host(newHost)
            .build()
            .toString()
    }

    private fun aidFrom(text: String): Long? = AID_REGEXES.firstNotNullOfOrNull {
        it
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
    }

    private fun <T> Envelope<T>.requireData(): T = data ?: throw IOException(msg?.takeIf(String::isNotBlank) ?: "接口返回錯誤（code=$code）")

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val WNACG_IMAGE_HOST = "wnacg.download"
        private const val DEFAULT_PERIOD = "week"
        private const val PAGE_SIZE = 24
        private const val RANKING_PAGE_SIZE = 20

        // app_config 单次尝试的上限；一个种子卡住不会把整次探测拖到 30s。
        private const val SEED_TIMEOUT_MS = 8_000L

        // 圖床測速：每台只讀前 64KB，最多等 6s（死域名會立刻連不上，慢域名也不至於卡太久）。
        private const val IMG_PROBE_TIMEOUT_MS = 8_000L
        private const val IMG_PROBE_BYTES = 64L * 1024

        // 2026-11-30 无代理实测（app_config，毫秒）：wnapi3.cfd 1.4s、wnapi5.cfd 6.8s、wnfun1.buzz 6.9s、
        // wnfun1.site 6.6s、wnapi4.cfd 12s 超时 ⇒ 按可用性排序，未列入的运行时会由 app_config 的 domains.api 覆盖。
        private val API_SEEDS =
            listOf(
                "https://api.wnapi3.cfd",
                "https://api.wnapi5.cfd",
                "https://api.wnfun1.buzz",
                "https://api.wnfun1.site",
                "https://api.wnapi4.cfd",
            )

        private val CHAPTER_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        private val CHAPTER_ZONE = ZoneId.of("Asia/Taipei")

        private val AID_REGEXES =
            listOf(
                Regex("""/aid/(\d+)"""),
                Regex("""photos-(?:index|slide|list|gallery)(?:-page-\d+)?-aid-(\d+)"""),
                Regex("""[?&]aid=(\d+)"""),
            )
    }
}
