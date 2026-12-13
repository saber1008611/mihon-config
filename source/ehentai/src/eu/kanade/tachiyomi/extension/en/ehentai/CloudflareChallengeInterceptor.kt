package eu.kanade.tachiyomi.extension.en.ehentai

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Flags Cloudflare's challenge so the next screen can put a WebView in front of the person instead
 * of failing with "unable to bypass Cloudflare".
 */
internal class CloudflareChallengeInterceptor(
    private val prefs: EhentaiPreferences,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == 403 && response.header("cf-mitigated") == "challenge") {
            prefs.cloudflarePending = true
        }
        return response
    }
}
