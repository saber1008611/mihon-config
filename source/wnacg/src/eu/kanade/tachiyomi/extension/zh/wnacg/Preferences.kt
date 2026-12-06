package eu.kanade.tachiyomi.extension.zh.wnacg

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.ListPreference
import androidx.preference.SwitchPreferenceCompat

internal const val IMG_DOMAINS_PREF = "imgDomains"
internal const val IMG_DOMAIN_PREF = "imgDomain"
internal const val LQ_PREF = "lowQualityWebp"
internal const val API_DOMAINS_PREF = "apiDomains"
internal const val API_LINE_PREF = "apiLine"

// 官方 app_config 的第一项是 qy0.ru，无代理直连不可用（2026-11-30 实测 000），
// 这里把实测可用的 wnimg1/3/4/6.cfd 排在前面，运行时会用 app_config 的列表覆盖。
private val DEFAULT_IMG_DOMAINS =
    listOf(
        "wnimg1.cfd",
        "wnimg3.cfd",
        "wnimg4.cfd",
        "wnimg6.cfd",
        "wnimg2.cfd",
        "qy0.ru",
    )

val SharedPreferences.imageDomains: List<String>
    get() {
        return getString(IMG_DOMAINS_PREF, null)
            ?.split(',')
            ?.filter(String::isNotBlank)
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_IMG_DOMAINS
    }

/**
 * 手動指定的圖片鏡像；空字串表示「自動」（按實測耗時選最快）。
 */
val SharedPreferences.imageDomain: String
    get() = getString(IMG_DOMAIN_PREF, "")?.takeIf { it in imageDomains } ?: ""

val SharedPreferences.useLq: Boolean
    get() = getBoolean(LQ_PREF, true)

/**
 * app_config 回報的接口域名（完整 URL）。為空時由源內建種子兜底。
 */
val SharedPreferences.apiDomains: List<String>
    get() {
        return getString(API_DOMAINS_PREF, null)
            ?.split(',')
            ?.filter(String::isNotBlank)
            ?.takeIf { it.isNotEmpty() }
            ?: emptyList()
    }

/**
 * 手動指定的接口線路（完整 URL）；空字串表示「自動」。
 */
val SharedPreferences.apiLine: String
    get() = getString(API_LINE_PREF, "") ?: ""

fun apiLinePreference(
    context: Context,
    domains: List<String>,
): ListPreference = ListPreference(context).apply {
    key = API_LINE_PREF
    title = "接口線路"
    entries = arrayOf("自動（啟動時探測 + 失敗自動換線）") + domains.toTypedArray()
    entryValues = arrayOf("") + domains.toTypedArray()
    summary = "%s"
    setDefaultValue("")
}

fun imageDomainPreference(
    context: Context,
    domains: List<String>,
): ListPreference = ListPreference(context).apply {
    key = IMG_DOMAIN_PREF
    title = "圖片鏡像"
    entries = arrayOf("自動（測速選最快）") + domains.toTypedArray()
    entryValues = arrayOf("") + domains.toTypedArray()
    summary = "%s"
    setDefaultValue("")
}

fun lowQualityPreference(context: Context): SwitchPreferenceCompat = SwitchPreferenceCompat(context).apply {
    key = LQ_PREF
    title = "使用降質 WebP（1280px）"
    summary = "預設開啟：單頁約 200KB（原圖 PNG 常 1–2MB，慢 5–10 倍）；關閉則下載原圖"
    setDefaultValue(true)
}
