package eu.kanade.tachiyomi.extension.en.ehentai

import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * The Great Firewall resets any ClientHello whose SNI names one of the e-hentai hosts, while a
 * bare IP in the SNI is left alone and Cloudflare still routes the request by its `Host` header.
 * OkHttp always puts the URL host into the SNI, so swap it for the address we actually dialled.
 */
internal class SniIpSocketFactory(private val delegate: SSLSocketFactory) : SSLSocketFactory() {

    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(socket: Socket, host: String, port: Int, autoClose: Boolean): Socket {
        val ssl = delegate.createSocket(socket, host, port, autoClose) as SSLSocket
        // Only the pinned edges need the IP in the SNI; a H@H node routes by its own hostname.
        if (!EhDns.isPinned(host)) return ssl
        val literal = runCatching { socket.inetAddress }.getOrNull() ?: return ssl
        rewriteSni(ssl, literal)
        return ssl
    }

    override fun createSocket(host: String, port: Int): Socket = rewriteSni(delegate.createSocket(host, port) as SSLSocket, null)

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket = rewriteSni(delegate.createSocket(host, port, localHost, localPort) as SSLSocket, null)

    override fun createSocket(host: InetAddress, port: Int): Socket = rewriteSni(delegate.createSocket(host, port) as SSLSocket, host)

    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket = rewriteSni(delegate.createSocket(address, port, localAddress, localPort) as SSLSocket, address)

    private fun rewriteSni(ssl: SSLSocket, address: InetAddress?): SSLSocket {
        val literal = address?.hostAddress ?: return ssl
        if (literal.contains(':')) return ssl
        runCatching {
            val params = ssl.sslParameters
            params.serverNames = listOf(SNIHostName(literal))
            ssl.sslParameters = params
        }
        return ssl
    }
}
