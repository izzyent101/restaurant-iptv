package com.restaurant.iptv.data.net

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Keep system DNS first; recover public provider lookups over verified HTTPS. */
internal class FallbackDns(private val primary: Dns, private val fallback: Dns) : Dns {
    override fun lookup(hostname: String): List<InetAddress> = try {
        primary.lookup(hostname)
    } catch (error: UnknownHostException) {
        if (!hostname.contains('.') || hostname.endsWith(".local", true) || hostname.endsWith(".lan", true)) throw error
        fallback.lookup(hostname)
    }
}

object ProviderHttp {
    private val bootstrap = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    private val secureDns = DnsOverHttps.Builder()
        .client(bootstrap)
        .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
        .bootstrapDnsHosts(InetAddress.getByName("1.1.1.1"), InetAddress.getByName("1.0.0.1"))
        .includeIPv6(false)
        .build()

    val client: OkHttpClient = bootstrap.newBuilder()
        .dns(FallbackDns(Dns.SYSTEM, secureDns))
        .callTimeout(0, TimeUnit.SECONDS) // Live streams have no total-duration limit.
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}
