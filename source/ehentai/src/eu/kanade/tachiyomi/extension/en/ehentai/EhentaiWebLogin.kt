package eu.kanade.tachiyomi.extension.en.ehentai

import android.util.Log
import android.webkit.CookieManager
import keiyoushi.utils.NativeWebViewApi
import keiyoushi.utils.WebViewScope
import keiyoushi.utils.runWebView
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Solves the Cloudflare gate the way EhViewer does: a real, visible WebView where the person ticks
 * the challenge and (optionally) signs in, then harvests the cookies out of the shared
 * CookieManager.
 *
 * Cookies matter more than the login here: `cf_clearance` is what stops Cloudflare from answering
 * 403 to every request, and Mihon's own resolver gives up before it can be obtained.
 */
internal class EhentaiWebLogin(
    private val prefs: EhentaiPreferences,
) {

    suspend fun signIn(): Boolean {
        if (System.currentTimeMillis() - prefs.webLoginAttemptedAt < retryCooldownMs) {
            Log.d(logTag, "signIn skipped: cooldown")
            return false
        }
        prefs.webLoginAttemptedAt = System.currentTimeMillis()

        val cookies = runCatching {
            runWebView<Map<String, String>>(timeout = 5.minutes) {
                configureForCloudflare()
                loadUrl(forumLoginUrl)
                showToUser()

                var loadedSite = false
                var clearedTicks = 0
                var ticks = 0
                poll(1.seconds) {
                    if (ticks % 5 == 0) {
                        Log.d(logTag, "tick=" + ticks + " loadedSite=" + loadedSite + " forum=" + cookieMap(forumUrl).keys + " site=" + cookieMap(siteUrl).keys)
                    }
                    val forumCookies = cookieMap(forumUrl)
                    val siteCookies = cookieMap(siteUrl)

                    if (!loadedSite &&
                        (
                            forumCookies.containsKey(forumMemberId) ||
                                siteCookies.containsKey(nameClearance) ||
                                ticks > settledTicks
                            )
                    ) {
                        loadedSite = true
                        loadUrl(siteUrl)
                        return@poll
                    }

                    if (loadedSite && siteCookies.containsKey(nameClearance)) {
                        val loggedIn = siteCookies.containsKey(nameMemberId) && siteCookies.containsKey(namePassHash)
                        if (loggedIn) {
                            resolve(siteCookies + cookieMap(exhentaiUrl))
                        } else {
                            clearedTicks++
                            // Clearance without a session is enough to browse; don't keep the person waiting.
                            if (clearedTicks > settledTicks) resolve(siteCookies + cookieMap(exhentaiUrl))
                        }
                    }
                    ticks++
                }
            }
        }.getOrNull() ?: return false

        Log.d(logTag, "signIn cookies=" + cookies.keys + " hasClearance=" + cookies.containsKey(nameClearance))
        if (cookies.isEmpty()) return false
        prefs.saveLoginCookies(cookies)
        return cookies.containsKey(nameClearance) || cookies.containsKey(nameMemberId)
    }

    @OptIn(NativeWebViewApi::class)
    private fun WebViewScope<Map<String, String>>.configureForCloudflare() {
        // Claim the WebView's own engine version: a desktop Chrome UA on a Chromium WebView
        // trips Cloudflare's client-hint check and the challenge never completes.
        userAgent = reducedChromeUserAgent(userAgent)
        prefs.clearanceUserAgent = userAgent
        useWideViewPort = true
        loadWithOverviewMode = true
        withNativeWebView { webView ->
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                // Turnstile is a cross-site iframe; without third-party cookies the challenge never completes.
                setAcceptThirdPartyCookies(webView, true)
            }
        }
    }

    private fun reducedChromeUserAgent(raw: String): String = raw
        .replace("Version/4.0 ", "")
        .replace("; wv", "")
        .replace(" wv", "")
        .trim()

    private fun cookieMap(url: String): Map<String, String> {
        val line = CookieManager.getInstance().getCookie(url).orEmpty()
        if (line.isEmpty()) return emptyMap()
        return line.split(';')
            .mapNotNull { part ->
                val name = part.substringBefore('=', "").trim()
                val value = part.substringAfter('=', "").trim()
                if (name.isEmpty() || value.isEmpty()) null else name to value
            }
            .toMap()
    }

    private val siteUrl = Constants.DEFAULT_BASE_URL
    private val exhentaiUrl = Constants.EXHENTAI_BASE_URL
    private val forumUrl = "https://forums.e-hentai.org/"
    private val forumLoginUrl = "$forumUrl" + "index.php?act=Login&CODE=00"

    private val forumMemberId = "member_id"
    private val nameMemberId = "ipb_member_id"
    private val namePassHash = "ipb_pass_hash"
    private val nameClearance = "cf_clearance"

    private val settledTicks = 6
    private val logTag = "EhCF"
    private val retryCooldownMs = 2 * 60 * 1000L
}
