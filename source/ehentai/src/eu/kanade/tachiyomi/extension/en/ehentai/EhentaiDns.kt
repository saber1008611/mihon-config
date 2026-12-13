package eu.kanade.tachiyomi.extension.en.ehentai

import android.util.Log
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
        val pinned = PINNED[hostname]
            ?.mapNotNull { ip -> runCatching { InetAddress.getByName(ip) }.getOrNull() }
            .orEmpty()
        // Keep the system answers behind the pinned ones: when the edge addresses are unreachable
        // the plain resolver still gets a chance instead of failing the whole call.
        val system = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrDefault(emptyList())
        val merged = (pinned + system).distinctBy { it.hostAddress }
        Log.d("EhDns", "lookup $hostname -> ${merged.joinToString { it.hostAddress }}")
        if (merged.isEmpty()) throw java.net.UnknownHostException(hostname)
        return merged
    }
}
