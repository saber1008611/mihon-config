package eu.kanade.tachiyomi.extension.en.ehentai

import android.util.Log
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Signs in the way EhViewer does: one plain form post to the forum's login handler, then a visit to
 * the gallery front page so the site hands out the `igneous` cookie that ExHentai needs.
 *
 * The extension used to require people to copy three cookies out of a browser; this replaces that.
 */
internal class EhentaiLogin(private val prefs: EhentaiPreferences) {

    private val cookieJar = InMemoryCookieJar()

    private val client = OkHttpClient.Builder()
        .dns(EhentaiDns)
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", Constants.DEFAULT_USER_AGENT)
                    .build(),
            )
        }
        .build()

    suspend fun signIn(): Boolean {
        val username = prefs.username
        val password = prefs.password
        if (username.isBlank() || password.isBlank()) return false
        if (prefs.loginCredentials == username + "\u0000" + password && prefs.hasLoginCookie) return true

        val formBody = FormBody.Builder()
            .add("UserName", username)
            .add("PassWord", password)
            .add("CookieDate", "1")
            .add("submit", "Log me in")
            .build()

        val loginRequest = Request.Builder()
            .url("$FORUMS_URL/index.php?act=Login&CODE=01")
            .post(formBody)
            .header("Referer", "$FORUMS_URL/index.php?act=Login&CODE=00")
            .header("Origin", FORUMS_URL)
            .build()

        val loginResponse = runCatching { client.newCall(loginRequest).execute() }
            .onFailure { Log.w(TAG, "login request failed", it) }
            .getOrNull() ?: return false
        loginResponse.use { it.body.string() }

        val memberId = cookieJar.value("ipb_member_id")
        val passHash = cookieJar.value("ipb_pass_hash")
        if (memberId.isNullOrBlank() || passHash.isNullOrBlank()) {
            Log.w(TAG, "no session cookie came back; check account or captcha")
            return false
        }

        // The gallery host is where `igneous` is minted, and ExHentai refuses everything without it.
        val homeRequest = Request.Builder()
            .url(Constants.DEFAULT_BASE_URL + "/")
            .header("Referer", FORUMS_URL + "/")
            .build()
        runCatching { client.newCall(homeRequest).execute() }
            .onFailure { Log.w(TAG, "home request failed", it) }
            .getOrNull()
            ?.use { it.body.string() }

        val igneous = cookieJar.value("igneous")
        prefs.saveLogin(memberId, passHash, igneous.orEmpty(), username + "\u0000" + password)
        Log.d(TAG, "signed in: member=$memberId igneous=${!igneous.isNullOrBlank()}")
        return true
    }

    private class InMemoryCookieJar : CookieJar {
        private val cookies = mutableMapOf<String, Cookie>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookies.forEach { this.cookies[it.name] = it }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> = cookies.values.toList()

        fun value(name: String): String? = cookies[name]?.value
    }

    private companion object {
        const val TAG = "EhLogin"
        const val FORUMS_URL = "https://forums.e-hentai.org"
    }
}
