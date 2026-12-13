package eu.kanade.tachiyomi.extension.en.ehentai

import okhttp3.Dns
import java.net.InetAddress

/**
 * EhViewer survives on plain networks by talking to the published edge addresses instead of asking
 * the local resolver, which is intermittently poisoned for these hostnames. The addresses below are
 * the Cloudflare anycast pairs the sites publish in their own HTTPS records.
 */
internal object EhentaiDns : Dns {

    private val PINNED = mapOf(
        "e-hentai.org" to listOf("172.66.132.196", "172.66.140.62"),
        "forums.e-hentai.org" to listOf("172.66.132.196", "172.66.140.62"),
        "repo.e-hentai.org" to listOf("172.66.132.196", "172.66.140.62"),
        "upld.e-hentai.org" to listOf("89.149.221.236", "95.211.208.236"),
        "exhentai.org" to listOf("104.21.56.202", "172.67.187.219"),
        "challenges.cloudflare.com" to listOf("104.18.94.41", "104.18.95.41"),
    )

    override fun lookup(hostname: String): List<InetAddress> {
        PINNED[hostname]?.let { addresses ->
            val resolved = addresses.mapNotNull { ip -> runCatching { InetAddress.getByName(ip) }.getOrNull() }
            if (resolved.isNotEmpty()) return resolved
        }
        return Dns.SYSTEM.lookup(hostname)
    }
}
