package eu.kanade.tachiyomi.extension.zh.wnacg

import java.util.concurrent.ConcurrentHashMap

/**
 * 一條線路的「誰快用誰」選擇器。
 *
 * - 默認按**響應耗時**（EWMA）排序，適合接口這種小響應；
 * - [bySpeed] = true 時按**下載速度**（KB/s，EWMA）排序，適合圖床這種大文件 ——
 *   圖床「首字節很快但吞吐很慢」的情況很常見，只按耗時排會挑錯線路；
 * - 沒測過的線路排在最前，保證每條線路先被採樣一次；
 * - 失敗的線路進冷卻期，冷卻期內墊底，冷卻完也不會再搶到前面去等滿超時。
 */
internal class LinePicker(
    hosts: List<String>,
    private val alpha: Double = 0.35,
    private val cooldownMs: Long = 60_000L,
    private val bySpeed: Boolean = false,
) {
    @Volatile private var pool = hosts.distinct()
    private val scores = ConcurrentHashMap<String, Double>()
    private val speeds = ConcurrentHashMap<String, Double>()
    private val cooling = ConcurrentHashMap<String, Long>()

    fun reset(hosts: List<String>) {
        if (hosts.isNotEmpty()) pool = hosts.distinct()
    }

    fun best(): String = order().first()

    /** 是否已经有用真實下載量出來的樣本（失敗佔位的 0.0 不算）。 */
    fun hasSamples(): Boolean = if (bySpeed) speeds.values.any { it > 0.0 } else scores.isNotEmpty()

    /** 優先順序：沒測過的最前，測過的按耗時升序 / 速度降序，冷卻中的墊底。 */
    fun order(): List<String> = pool.sortedBy { score(it) }

    fun record(host: String, millis: Double) {
        if (!millis.isFinite() || millis <= 0.0) return
        scores.compute(host) { _, old ->
            if (old == null || old >= FAILED_MS) millis else old * (1 - alpha) + millis * alpha
        }
    }

    /** [bytes] 字節在 [millis] 毫秒內下載完成（= KB/s）。 */
    fun recordSpeed(host: String, millis: Double, bytes: Long) {
        if (bytes <= 0L || !millis.isFinite() || millis <= 0.0) return
        val kbps = bytes / millis
        speeds.compute(host) { _, old ->
            if (old == null || old <= 0.0) kbps else old * (1 - alpha) + kbps * alpha
        }
    }

    fun fail(host: String, cooldown: Long = cooldownMs) {
        cooling[host] = System.currentTimeMillis() + cooldown
        // 失敗過的線路不能繼續算「未測」，否則冷卻結束後又會排到最前面
        scores.putIfAbsent(host, FAILED_MS)
        speeds.putIfAbsent(host, 0.0)
    }

    fun isCoolingDown(host: String): Boolean = (cooling[host] ?: 0L) > System.currentTimeMillis()

    /**
     * 圖床模式下分四段：測到速度的（越快越前）→ 沒測過的 → 失敗過的 → 冷卻中的。
     * 關鍵是「沒測過」和「失敗過」都不能排在「測到速度的」前面，
     * 否則會把一張圖交給連不上的域名，使用者看到的就是一片空白。
     */
    private fun score(host: String): Double = when {
        isCoolingDown(host) -> COOLING
        bySpeed -> {
            val speed = speeds[host]
            when {
                speed == null -> UNMEASURED_SPEED
                speed <= 0.0 -> FAILED_SPEED
                else -> -speed
            }
        }
        else -> scores[host] ?: UNMEASURED
    }

    private companion object {
        /** 沒測過：排序時永遠排在最前，先被採樣一次。 */
        const val UNMEASURED = -1.0e12

        /** 失敗過的線路佔位耗時，冷卻結束後仍排在真正可用的線路之後。 */
        const val FAILED_MS = 30_000.0

        /** 圖床模式的三個分界線：測到速度的一定在沒測過的前面。 */
        const val UNMEASURED_SPEED = 1.0e6
        const val FAILED_SPEED = 2.0e6
        const val COOLING = 1.0e9
    }
}
