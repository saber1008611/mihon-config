package eu.kanade.tachiyomi.extension.en.ehentai

import java.util.concurrent.ConcurrentHashMap

/**
 * E-Hentai hands every page to a different H@H node, and their throughput from here varies by two
 * orders of magnitude. Remember how each node behaved so a page can be bounced to another one
 * before it burns a full read timeout.
 *
 * Nodes of one H@H client share its hostname suffix (`<random>.<client>.hath.network`); when a
 * client sits behind carrier NAT every one of its nodes is unreachable, so failures are also
 * counted per client and a client is dropped after a couple of misses.
 */
internal object EhNodeStats {

    private const val SLOW_MILLIS = 6_000L
    private const val FAILURE_WEIGHT = 3
    private const val CLIENT_FAILURE_LIMIT = 2

    private class Sample {
        @Volatile var millis = 0L

        @Volatile var failures = 0

        @Volatile var successes = 0
    }

    private val samples = ConcurrentHashMap<String, Sample>()
    private val clientFailures = ConcurrentHashMap<String, Int>()

    /** `abcd.<client>.hath.network` -> `<client>`; empty for anything that is not a H@H node. */
    fun clientOf(host: String): String {
        if (!host.endsWith(".hath.network")) return ""
        return host.removeSuffix(".hath.network").substringAfterLast('.', "")
    }

    fun recordSuccess(host: String, millis: Long) {
        val sample = samples.getOrPut(host) { Sample() }
        sample.millis = millis
        sample.successes++
        clientOf(host).takeIf(String::isNotEmpty)?.let(clientFailures::remove)
    }

    fun recordFailure(host: String) {
        samples.getOrPut(host) { Sample() }.failures++
        clientOf(host).takeIf(String::isNotEmpty)?.let { client ->
            clientFailures.merge(client, 1, Int::plus)
        }
    }

    /** A carrier-NAT node that refuses TCP will never serve this client; drop the whole client at once. */
    fun banClient(host: String) {
        clientOf(host).takeIf(String::isNotEmpty)?.let { clientFailures[it] = CLIENT_FAILURE_LIMIT }
    }

    fun isSlow(host: String): Boolean {
        val sample = samples[host] ?: return false
        if (sample.failures * FAILURE_WEIGHT >= sample.successes + 1) return true
        return sample.millis > SLOW_MILLIS
    }

    /** True when this host, or its H@H client, has already burned too many requests. */
    fun isUnusable(host: String): Boolean {
        if (isSlow(host)) return true
        val client = clientOf(host).takeIf(String::isNotEmpty) ?: return false
        return (clientFailures[client] ?: 0) >= CLIENT_FAILURE_LIMIT
    }

    fun summary(): String = samples.entries
        .sortedByDescending { it.value.millis }
        .joinToString(" | ") { (host, sample) -> "$host ${sample.millis}ms ok=${sample.successes} fail=${sample.failures}" }
}
