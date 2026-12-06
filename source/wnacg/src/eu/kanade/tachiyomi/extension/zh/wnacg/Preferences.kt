package eu.kanade.tachiyomi.extension.zh.wnacg

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.ListPreference
import androidx.preference.SwitchPreferenceCompat

internal const val IMG_DOMAINS_PREF = "imgDomains"
internal const val IMG_DOMAIN_PREF = "imgDomain"
// 換過 key：舊版預設是「原圖」，沿用舊 key 會讓老使用者一直用 2MB 的 PNG。
internal const val LQ_PREF = "lowQualityWebpV2"
internal const val API_DOMAINS_PREF = "apiDomains"
internal const val API_LINE_PREF = "apiLine"

// 2026-12-06 無代理實測（同一張 1280px WebP，203842B）：
// wnimg4 2.1s、wnimg6 2.6s、wnimg3 3.7s、wnimg1 7.1s 都 200；wnimg2.cfd / qy0.ru 連不上。
// 所以按實測速度排，死的兩台墊底（仍保留，讓 app_config 換域名後有機會復活）。
internal val DEFAULT_IMG_DOMAINS =
    listOf(
        "wnimg4.cfd",
        "wnimg6.cfd",
        "wnimg3.cfd",
        "wnimg1.cfd",
        "wnimg2.cfd",
        "qy0.ru",
    )

/**
 * 候選圖片域名：設定裡存的（app_config 下發）在前，內建實測清單在後兜底。
 * 存過一組全是死域名的話，也不會把整台車開進溝裡。
 */
val SharedPreferences.imageDomains: List<String>
    get() {
        val stored =
            getString(IMG_DOMAINS_PREF, null)
                ?.split(',')
                ?.map(String::trim)
                ?.filter(String::isNotBlank)
                .orEmpty()
        return (stored + DEFAULT_IMG_DOMAINS).distinct()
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
