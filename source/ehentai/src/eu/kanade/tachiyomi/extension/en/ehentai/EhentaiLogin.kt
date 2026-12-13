package eu.kanade.tachiyomi.extension.en.ehentai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Turns a forum account into the two cookies the site actually authenticates with.
 *
 * The site has no JSON login API: signing in means POSTing the forum login form and harvesting
 * `ipb_member_id` / `ipb_pass_hash` from `Set-Cookie`. ExHentai additionally needs `igneous`,
 * which is issued by exhentai.org itself once the two cookies are present.
 */
internal class EhentaiLogin(
    private val prefs: EhentaiPreferences,
    private val client: OkHttpClient,
) {

    private val mutex = Mutex()
    private var lastAttemptAt = 0L

    /** Logs in when credentials are configured and no usable cookie has been stored yet. */
    suspend fun ensureLoggedIn() {
        if (prefs.username.isBlank() || prefs.password.isBlank()) return
        if (hasSessionCookie()) return
        if (System.currentTimeMillis() - lastAttemptAt < RETRY_COOLDOWN_MS) return

        mutex.withLock {
            if (hasSessionCookie()) return
            if (System.currentTimeMillis() - lastAttemptAt < RETRY_COOLDOWN_MS) return
            lastAttemptAt = System.currentTimeMillis()
            prefs.saveLoginCookies(signIn(prefs.username, prefs.password))
        }
    }

    /** `igneous` may still be missing (ExHentai unreachable); the two forum cookies are enough. */
    private fun hasSessionCookie(): Boolean = prefs.loginCookies.map { it.first }.containsAll(listOf(NAME_MEMBER_ID, NAME_PASS_HASH))

    private suspend fun signIn(username: String, password: String): Map<String, String> = withContext(Dispatchers.IO) {
        // Same field set EhViewer posts; anything extra makes the forum reject the request.
        val body = FormBody.Builder()
            .add("UserName", username)
            .add("PassWord", password)
            .add("submit", "Log me in")
            .add("CookieDate", "1")
            .add("temporary_https", "off")
            .build()

        val request = Request.Builder()
            .url("$FORUM_URL?act=Login&CODE=01")
            .post(body)
            .header("User-Agent", Constants.DEFAULT_USER_AGENT)
            .header("Referer", "$FORUM_URL?act=Login&CODE=00")
            .header("Origin", FORUM_HOST_URL)
            .build()

        val cookies = LinkedHashMap<String, String>()
        val page = client.newCall(request).execute().use { response ->
            response.headers("Set-Cookie").forEach { line -> cookies.absorb(line) }
            response.body.string()
        }

        if (!cookies.containsKey(NAME_MEMBER_ID) || !cookies.containsKey(NAME_PASS_HASH)) {
            throw IllegalStateException(loginFailureReason(page))
        }

        fetchIgneous(cookies)
        cookies.filterKeys { it in SAVED_COOKIES }
    }

    private suspend fun fetchIgneous(cookies: MutableMap<String, String>) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(Constants.EXHENTAI_BASE_URL)
            .header("User-Agent", Constants.DEFAULT_USER_AGENT)
            .header("Cookie", cookies.entries.joinToString("; ") { (name, value) -> "$name=$value" })
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                response.headers("Set-Cookie").forEach { line -> cookies.absorb(line) }
            }
        }
    }

    private fun loginFailureReason(page: String): String = when {
        page.contains("Username or password incorrect", ignoreCase = true) -> "用户名或密码错误"
        page.contains("cloudflare", ignoreCase = true) -> "被 Cloudflare 拦截：登录失败"
        page.contains("temporarily banned", ignoreCase = true) -> "该 IP 被站点临时封禁，稍后再试"
        else -> "登录失败：站点没有返回登录 Cookie"
    }

    private fun MutableMap<String, String>.absorb(setCookieLine: String) {
        val pair = setCookieLine.substringBefore(';').split('=', limit = 2)
        if (pair.size != 2) return

        val name = pair[0].trim()
        val value = pair[1].trim()
        if (name in SAVED_COOKIES && value.isNotEmpty()) this[name] = value
    }

    private companion object {
        const val FORUM_URL = "https://forums.e-hentai.org/index.php"
        const val FORUM_HOST_URL = "https://forums.e-hentai.org"
        const val RETRY_COOLDOWN_MS = 5 * 60 * 1000L
        const val NAME_MEMBER_ID = "ipb_member_id"
        const val NAME_PASS_HASH = "ipb_pass_hash"
        val SAVED_COOKIES = setOf(NAME_MEMBER_ID, NAME_PASS_HASH, "igneous")
    }
}
