package eu.kanade.tachiyomi.extension.en.ehentai

import eu.kanade.tachiyomi.network.GET
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

/**
 * Adds the configured browser User-Agent to every request.
 *
 * Referer headers are set at request-construction time (page requests use
 * `baseUrl/`, image requests use the viewer page URL) because the two kinds
 * of requests are built by different code paths.
 */
class EhentaiInterceptor(
    private val prefs: EhentaiPreferences,
    private val fallbackClient: OkHttpClient? = null,
    private val onImageUrlRefreshed: ((viewerUrl: String, imageUrl: String) -> Unit)? = null,
) : Interceptor {

    companion object {
        /** Internal request context used to refresh a failed H@H image URL. */
        const val VIEWER_URL_HEADER = "X-Ehentai-Viewer-Url"
        private val RELOAD_KEY_REGEX = Regex("""return\s+nl\(['\"]([^'\"]+)['\"]\)""")

        /** Slow nodes are dropped early; the page is re-resolved against another H@H node. */
        private const val IMAGE_READ_TIMEOUT_SECONDS = 8L
        private const val SLOW_IMAGE_READ_TIMEOUT_SECONDS = 16L
        private const val IMAGE_CONNECT_TIMEOUT_SECONDS = 6L

        /** Enough attempts to outlive a handful of dead H@H nodes. */
        private const val MAX_IMAGE_RETRIES = 5
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder = request.newBuilder()

        builder.header("User-Agent", prefs.userAgent)

        var requestWithHeaders = builder.build()
        val retryableImageHost = isImageHost(requestWithHeaders.url.host)
        val viewerUrl = request.header(VIEWER_URL_HEADER) ?: request.header("Referer")
        var retryNumber = 0
        var readTimeoutSeconds = IMAGE_READ_TIMEOUT_SECONDS
        if (retryableImageHost && viewerUrl != null && EhNodeStats.isUnusable(requestWithHeaders.url.host)) {
            refreshImageUrl(viewerUrl, preferOriginal = false)?.let { refreshedUrl ->
                EhLog.line("IMG hop ${requestWithHeaders.url.host} -> ${refreshedUrl.toHttpUrl().host}")
                requestWithHeaders = requestWithHeaders.newBuilder()
                    .url(refreshedUrl)
                    .removeHeader(VIEWER_URL_HEADER)
                    .build()
            }
        }
        while (true) {
            try {
                val startedAt = System.nanoTime()
                val activeChain = if (retryableImageHost) {
                    chain
                        .withConnectTimeout(IMAGE_CONNECT_TIMEOUT_SECONDS.toInt(), TimeUnit.SECONDS)
                        .withReadTimeout(readTimeoutSeconds.toInt(), TimeUnit.SECONDS)
                } else {
                    chain
                }
                val response = activeChain.proceed(requestWithHeaders)
                val elapsed = (System.nanoTime() - startedAt) / 1_000_000
                if (isImageHost(response.request.url.host)) {
                    if (response.isSuccessful) EhNodeStats.recordSuccess(response.request.url.host, elapsed)
                    EhLog.line("IMG ${response.request.url.host} -> ${response.code} len=${response.header("content-length")} ${elapsed}ms")
                } else {
                    EhLog.line("REQ ${requestWithHeaders.method} ${requestWithHeaders.url.host}${requestWithHeaders.url.encodedPath} -> ${response.code}")
                }
                val responseBody = if (response.code == 403) {
                    response.peekBody(64 * 1024L).string()
                } else {
                    ""
                }
                if (retryableImageHost && EhentaiRetryPolicy.isRetryableImageResponse(response.code, responseBody)) {
                    response.close()
                    retryNumber++
                    waitBeforeRetry(retryNumber)
                    refreshImageUrl(viewerUrl, preferOriginal = retryNumber % 4 == 0, failedHost = requestWithHeaders.url.host)?.let { refreshedUrl ->
                        viewerUrl?.let { onImageUrlRefreshed?.invoke(it, refreshedUrl) }
                        requestWithHeaders = requestWithHeaders.newBuilder()
                            .url(refreshedUrl)
                            .removeHeader(VIEWER_URL_HEADER)
                            .build()
                        continue
                    }
                    return response
                }
                return response
            } catch (e: IOException) {
                EhLog.error("IO ${requestWithHeaders.url.host}${requestWithHeaders.url.encodedPath}", e)
                if (!retryableImageHost || !EhentaiRetryPolicy.isRetryableNetworkFailure(e)) throw e
                EhNodeStats.recordFailure(requestWithHeaders.url.host)
                if (retryNumber >= MAX_IMAGE_RETRIES) throw e
                // A read timeout usually means the node is still building its copy of the file;
                // asking the same node again is cheaper than a full `nl()` round trip.
                val connectTimedOut = e is java.net.SocketTimeoutException &&
                    e.message.orEmpty().contains("failed to connect")
                if (e is java.net.SocketTimeoutException && !connectTimedOut && retryNumber == 0) {
                    // Same node, more patience: slow H@H nodes finish in 10-15s.
                    retryNumber++
                    readTimeoutSeconds = SLOW_IMAGE_READ_TIMEOUT_SECONDS
                    continue
                }
                retryNumber++
                waitBeforeRetry(retryNumber)
                val preferOriginal = e.isTlsHandshakeFailure() || retryNumber % 4 == 0
                refreshImageUrl(viewerUrl, preferOriginal, requestWithHeaders.url.host)?.let { refreshedUrl ->
                    viewerUrl?.let { onImageUrlRefreshed?.invoke(it, refreshedUrl) }
                    requestWithHeaders = requestWithHeaders.newBuilder()
                        .url(refreshedUrl)
                        .removeHeader(VIEWER_URL_HEADER)
                        .build()
                    continue
                }
                throw e
            }
        }
    }

    private fun waitBeforeRetry(retryNumber: Int) {
        try {
            TimeUnit.MILLISECONDS.sleep(EhentaiRetryPolicy.retryDelayMs(retryNumber))
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Retry interrupted", error)
        }
    }

    private fun isImageHost(host: String): Boolean = host == "hath.network" || host.endsWith(".hath.network") ||
        host == "ehgt.org" || host.endsWith(".ehgt.org")

    /**
     * Hath URLs expire and can also point at a temporarily unavailable node.
     * E-Hentai exposes the JavaScript `nl(key)` reload endpoint for exactly this
     * case; fetch it without the extension interceptor, then retry the image.
     */
    private fun refreshImageUrl(viewerUrl: String?, preferOriginal: Boolean, failedHost: String? = null): String? {
        val client = fallbackClient ?: return null
        if (viewerUrl.isNullOrBlank()) return null
        return try {
            val headers = Headers.Builder()
                .add("User-Agent", prefs.userAgent)
                .add("Referer", "${viewerUrl.toHttpUrl().scheme}://${viewerUrl.toHttpUrl().host}/")
                .build()
            val viewerHtml = client.newCall(GET(viewerUrl, headers)).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body.string()
            }
            val viewerDocument = Jsoup.parse(viewerHtml, viewerUrl)
            if (preferOriginal) {
                // A standard viewer has no /fullimg/ link. Keep going to the
                // nl() reload endpoint instead of returning the same broken
                // image URL that triggered the retry.
                runCatching {
                    viewerDocument.select(Constants.VIEWER_ORIGINAL_LINK)
                        .firstOrNull { it.attr("href").contains("/fullimg/") }
                        ?.absUrl("href")
                }.getOrNull()?.takeIf(String::isNotBlank)?.let { return it }
            }
            // `nl()` hands the page to another H@H node, but it can land on the same one; re-roll
            // until the node actually changes so a dead node does not burn the retry budget.
            repeat(3) {
                val html = if (it == 0) {
                    viewerHtml
                } else {
                    client.newCall(GET(viewerUrl, headers)).execute().use { response ->
                        if (!response.isSuccessful) return null
                        response.body.string()
                    }
                }
                val reloadKey = RELOAD_KEY_REGEX.find(html)?.groupValues?.get(1) ?: return null
                val reloadUrl = viewerUrl.toHttpUrl().newBuilder()
                    .addQueryParameter("nl", reloadKey)
                    .build()
                    .toString()
                val reloadHtml = client.newCall(GET(reloadUrl, headers)).execute().use { response ->
                    if (!response.isSuccessful) return null
                    response.body.string()
                }
                val candidate = Jsoup.parse(reloadHtml, reloadUrl).selectFirst("img#img[src]")?.absUrl("src")
                    ?: return null
                val candidateHost = candidate.toHttpUrl().host
                val failedClient = failedHost?.let(EhNodeStats::clientOf).orEmpty()
                val sameClient = failedClient.isNotEmpty() && EhNodeStats.clientOf(candidateHost) == failedClient
                if (!sameClient && !EhNodeStats.isUnusable(candidateHost)) return candidate
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun IOException.isTlsHandshakeFailure(): Boolean = generateSequence<Throwable>(this) { it.cause }.any { it is SSLHandshakeException }
}
