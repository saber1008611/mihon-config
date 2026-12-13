package eu.kanade.tachiyomi.extension.en.ehentai

import okhttp3.Dns
import java.net.InetAddress

/**
 * Resolves the e-hentai family from a hard-coded address table instead of the system resolver.
 *
 * The table is lifted from EhViewer 2.0.2.11 (`com.hippo.ehviewer.client.EhHosts`, built-in hosts).
 * EhViewer's DNS is polluted for these domains, so the sites publish anycast/edge addresses that
 * still resolve the right vhost once TLS carries the original SNI.
 */
object EhDns : Dns {

    private val HOSTS: Map<String, List<String>> = mapOf(
        // Order matters: the first entries are the edges that answer a bare-IP SNI without
        // dropping the handshake, the rest are kept as last-resort fallbacks.
        "e-hentai.org" to listOf(
            "172.66.132.196",
            "172.66.140.62",
            "104.20.18.168",
            "104.20.19.168",
            "172.67.2.238",
        ),
        "repo.e-hentai.org" to listOf("104.20.19.168", "172.67.2.238", "104.20.18.168"),
        "forums.e-hentai.org" to listOf("172.66.132.196", "172.66.140.62"),
        "upld.e-hentai.org" to listOf("89.149.221.236", "95.211.208.236"),
        "ehgt.org" to listOf(
            "185.132.132.79",
            "185.132.132.76",
            "62.112.8.152",
        ),
        "exhentai.org" to listOf(
            "178.175.128.251",
            "178.175.128.252",
            "178.175.128.253",
            "178.175.128.254",
            "178.175.129.251",
            "178.175.129.252",
            "178.175.129.253",
            "178.175.129.254",
            "178.175.132.19",
            "178.175.132.20",
            "178.175.132.21",
            "178.175.132.22",
        ),
        "upld.exhentai.org" to listOf("178.175.129.254", "178.175.128.254", "178.175.132.22"),
        "s.exhentai.org" to listOf(
            "178.175.132.21",
            "178.175.132.22",
            "178.175.129.253",
            "178.175.129.254",
            "178.175.128.253",
            "178.175.128.254",
        ),
    )

    private val addressCache = HashMap<String, List<InetAddress>>()

    fun isPinned(hostname: String): Boolean = HOSTS.containsKey(hostname) ||
        HOSTS.keys.any { hostname.endsWith(".$it") }

    override fun lookup(hostname: String): List<InetAddress> {
        val pinned = HOSTS[hostname]
            ?: HOSTS.entries.firstOrNull { hostname.endsWith(".${it.key}") }?.value
        if (pinned == null) {
            val system = Dns.SYSTEM.lookup(hostname)
            EhLog.line("dns $hostname -> system ${system.joinToString(",") { it.hostAddress }}")
            return system
        }

        val cached = synchronized(addressCache) { addressCache[hostname] }
        if (cached != null) return cached

        val resolved = pinned
            .mapNotNull { literal ->
                runCatching { InetAddress.getByName(literal) }.getOrNull()
            }
            .ifEmpty { return Dns.SYSTEM.lookup(hostname) }

        synchronized(addressCache) { addressCache[hostname] = resolved }
        EhLog.line("dns $hostname -> ${resolved.joinToString(",") { it.hostAddress }}")
        return resolved
    }
}
