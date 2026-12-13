package eu.kanade.tachiyomi.extension.en.ehentai

import android.content.SharedPreferences
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.DEFAULT_USER_AGENT
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.DOMAIN_EHENTAI
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.DOMAIN_EXHENTAI
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_ACCOUNT_HIDDEN_TAGS
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_ACCOUNT_TAG_SET
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_ACCOUNT_TAG_SET_ENABLED
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_ACCOUNT_TAG_SYNC_AT
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_ACCOUNT_WATCHED_TAGS
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_CLEARANCE_UA
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_CLOUDFLARE_PENDING
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_COOKIE
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_FAVORITE_NAMES
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_GUEST_MODE
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_IMAGE_QUALITY
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_PASSWORD
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_REQUEST_INTERVAL
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_USERNAME
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_WATCHED_EXCLUDE_TAGS
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_WATCHED_INCLUDE_TAGS
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.PREF_WEB_LOGIN_AT
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.QUALITY_ORIGINAL
import eu.kanade.tachiyomi.extension.en.ehentai.Constants.QUALITY_STANDARD

/**
 * Settings the source actually needs. Everything else is pinned to a fixed default so the screen
 * stays at three entries.
 */
class EhentaiPreferences(
    private val preferences: SharedPreferences,
) {

    /** Login cookies parsed out of the single pasted `Cookie:` line. */
    val loginCookies: List<Pair<String, String>>
        get() = parseCombinedCookie(preferences.getString(PREF_COOKIE, "").orEmpty()).toList()

    val cookie: String
        get() = loginCookies.joinToString("; ") { (name, value) -> "$name=$value" }

    val hasLoginCookie: Boolean
        get() = loginCookies.map { it.first }.containsAll(LOGIN_COOKIE_NAMES)

    /** Guest mode skips the account login entirely: only public pages are requested. */
    val guestMode: Boolean
        get() = preferences.getBoolean(PREF_GUEST_MODE, true)

    val username: String
        get() = preferences.getString(PREF_USERNAME, "").orEmpty().trim()

    val password: String
        get() = preferences.getString(PREF_PASSWORD, "").orEmpty()

    /** Stores cookies produced by the account/password login. */
    fun saveLoginCookies(cookies: Map<String, String>) {
        preferences.edit()
            .putString(PREF_COOKIE, cookies.entries.joinToString("; ") { (name, value) -> "$name=$value" })
            .apply()
    }

    fun clearLoginCookies() {
        preferences.edit().putString(PREF_COOKIE, "").apply()
    }

    /** cf_clearance is bound to one IP + UA and is what keeps Cloudflare from challenging again. */
    val hasClearance: Boolean
        get() = loginCookies.any { (name, _) -> name == "cf_clearance" }

    /** Set when the site answered with a Cloudflare challenge; cleared once the gate is passed. */
    var cloudflarePending: Boolean
        get() = preferences.getBoolean(PREF_CLOUDFLARE_PENDING, false)
        set(value) = preferences.edit().putBoolean(PREF_CLOUDFLARE_PENDING, value).apply()

    var webLoginAttemptedAt: Long
        get() = preferences.getLong(PREF_WEB_LOGIN_AT, 0L)
        set(value) = preferences.edit().putLong(PREF_WEB_LOGIN_AT, value).apply()

    /** The UA that solved Cloudflare; cf_clearance is bound to it, so requests must reuse it. */
    var clearanceUserAgent: String
        get() = preferences.getString(PREF_CLEARANCE_UA, "").orEmpty().ifBlank { DEFAULT_USER_AGENT }
        set(value) = preferences.edit().putString(PREF_CLEARANCE_UA, value).apply()

    val userAgent: String
        get() = clearanceUserAgent

    /** Whether the user asked for original images (requires a valid login cookie). */
    val wantOriginal: Boolean
        get() = preferences.getString(PREF_IMAGE_QUALITY, QUALITY_STANDARD) == QUALITY_ORIGINAL

    val preResolveImages: Boolean
        get() = false

    /** Delay between page-type requests (list / gallery / viewer), 0 = disabled. */
    val requestIntervalMs: Long
        get() = preferences.getString(PREF_REQUEST_INTERVAL, "300")?.toLongOrNull() ?: 300L

    val proxyUrl: String
        get() = ""

    /** Optional local terms used to narrow the account's server-generated watched feed. */
    val watchedIncludeTags: List<String>
        get() = parseTagList(preferences.getString(PREF_WATCHED_INCLUDE_TAGS, "").orEmpty())

    val watchedExcludeTags: List<String>
        get() = parseTagList(preferences.getString(PREF_WATCHED_EXCLUDE_TAGS, "").orEmpty())

    /** Account-managed tags copied from /mytags for status and fallback diagnostics. */
    val accountWatchedTags: List<String>
        get() = parseTagList(preferences.getString(PREF_ACCOUNT_WATCHED_TAGS, "").orEmpty())

    val accountHiddenTags: List<String>
        get() = parseTagList(preferences.getString(PREF_ACCOUNT_HIDDEN_TAGS, "").orEmpty())

    /** Whether the currently selected E-Hentai tag set is enabled. */
    val accountTagSetEnabled: Boolean
        get() = preferences.getBoolean(PREF_ACCOUNT_TAG_SET_ENABLED, true)

    val accountTagSetNumber: Int
        get() = runCatching { preferences.getString(PREF_ACCOUNT_TAG_SET, null) }.getOrNull()
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
            ?: runCatching { preferences.getInt(PREF_ACCOUNT_TAG_SET, 1) }.getOrDefault(1)

    val accountTagSyncAt: Long
        get() = preferences.getLong(PREF_ACCOUNT_TAG_SYNC_AT, 0L)

    fun saveAccountTagSet(tagSet: AccountTagSet) {
        val watched = tagSet.tags.filter { it.watched }.map { it.name }.distinct()
        val hidden = tagSet.tags.filter { it.hidden }.map { it.name }.distinct()
        preferences.edit().apply {
            putString(PREF_ACCOUNT_WATCHED_TAGS, watched.joinToString("\n"))
            putString(PREF_ACCOUNT_HIDDEN_TAGS, hidden.joinToString("\n"))
            putBoolean(PREF_ACCOUNT_TAG_SET_ENABLED, tagSet.enabled)
            putString(PREF_ACCOUNT_TAG_SET, tagSet.selectedNumber.toString())
            putLong(PREF_ACCOUNT_TAG_SYNC_AT, System.currentTimeMillis())
            apply()
        }
    }

    /** Favorite category labels are learned from favorites.php after login. */
    val favoriteCategoryNames: Array<String>
        get() {
            val saved = preferences.getString(PREF_FAVORITE_NAMES, "")
                ?.split('|')
                .orEmpty()
            return Array(10) { index ->
                saved.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "收藏夹 ${index + 1}"
            }
        }

    fun saveFavoriteCategoryNames(names: List<String>) {
        val cleaned = names.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        if (cleaned.size == 10) {
            preferences.edit().putString(PREF_FAVORITE_NAMES, cleaned.joinToString("|")).apply()
        }
    }

    /**
     * True when the host (or any subdomain) belongs to the e-hentai family,
     * i.e. the only place the login cookie may be sent.
     */
    fun isSiteHost(host: String): Boolean = host == DOMAIN_EHENTAI || host.endsWith(".$DOMAIN_EHENTAI") ||
        host == DOMAIN_EXHENTAI || host.endsWith(".$DOMAIN_EXHENTAI")

    fun setupPreferenceScreen(screen: PreferenceScreen) {
        SwitchPreferenceCompat(screen.context).apply {
            key = PREF_GUEST_MODE
            title = "游客模式（不登录）"
            summary = "打开后只用公开页面，不提交账号密码；E-Hentai 热门/最近更新/搜索都能用。"
            setDefaultValue(true)
        }.also(screen::addPreference)
        val context = screen.context

        EditTextPreference(context).apply {
            key = PREF_USERNAME
            title = "账号"
            summary = "论坛用户名。被 Cloudflare 拦下时登录会失败"
            dialogTitle = "账号"
            setDefaultValue("")
            setOnPreferenceChangeListener { _, _ ->
                clearLoginCookies()
                false
            }
        }.let { screen.addPreference(it) }

        EditTextPreference(context).apply {
            key = PREF_PASSWORD
            title = "密码"
            summary = "论坛密码，只保存在本机；改了账号或密码会清掉旧 Cookie"

            dialogTitle = "密码"
            setDefaultValue("")
            setOnBindEditTextListener { it.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
            setOnPreferenceChangeListener { _, _ ->
                clearLoginCookies()
                false
            }
        }.let { screen.addPreference(it) }

        ListPreference(context).apply {
            key = PREF_IMAGE_QUALITY
            title = "图片质量"
            summary = "原图需要有效登录 Cookie；取不到时自动退回标准图"
            entries = arrayOf("标准图（默认）", "原图")
            entryValues = arrayOf(QUALITY_STANDARD, QUALITY_ORIGINAL)
            setDefaultValue(QUALITY_STANDARD)
        }.let { screen.addPreference(it) }

        ListPreference(context).apply {
            key = PREF_REQUEST_INTERVAL
            title = "请求间隔"
            summary = "页面请求（列表 / 详情 / 看图页）之间的等待时间。抓太急会被 509 甚至临时封 IP，默认 1 秒。图片下载不受影响。"
            entries = arrayOf("关闭", "0.5 秒", "1 秒（默认）", "2 秒")
            entryValues = arrayOf("0", "500", "1000", "2000")
            setDefaultValue("1000")
        }.let { screen.addPreference(it) }
    }
}

private fun parseCombinedCookie(raw: String): Map<String, String> = raw
    .removePrefix("Cookie:")
    .split(';')
    .mapNotNull { part ->
        val pieces = part.trim().split('=', limit = 2)
        if (pieces.size != 2) return@mapNotNull null

        val name = pieces[0].trim()
        if (name !in LOGIN_COOKIE_NAMES) return@mapNotNull null

        normalizeCookieValue(pieces[1])?.let { name to it }
    }
    .toMap()

private val LOGIN_COOKIE_NAMES = setOf("ipb_member_id", "ipb_pass_hash", "igneous")

private fun normalizeCookieValue(raw: String): String? {
    val value = raw.trim().trim('"', '\'').trimEnd { it.isWhitespace() || it in TRAILING_COOKIE_PUNCTUATION }
    return value.takeIf { it.isNotEmpty() && it.all { char -> char.code in 0x21..0x7E } }
}

private fun parseTagList(raw: String): List<String> = raw
    .split(',', '\n', '\r')
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .distinct()

private val TRAILING_COOKIE_PUNCTUATION = setOf('.', ',', ':', ';', '!', '?', '\u3002', '\uFF0E', '\uFF0C', '\uFF1B')
