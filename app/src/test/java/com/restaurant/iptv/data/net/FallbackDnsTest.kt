package com.restaurant.iptv.data.net

import okhttp3.Dns
import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.UnknownHostException

class FallbackDnsTest {
    private fun dns(block: (String) -> List<InetAddress>) = object : Dns {
        override fun lookup(hostname: String) = block(hostname)
    }
    private val address = InetAddress.getByAddress(byteArrayOf(1, 2, 3, 4))
    @Test fun successfulSystemDnsDoesNotUseFallback() {
        val dns = FallbackDns(dns { listOf(address) }, dns { error("Must not call fallback") })
        assertEquals(listOf(address), dns.lookup("example.xyz"))
    }
    @Test fun failedPublicLookupUsesFallbackWithOriginalHostname() {
        val dns = FallbackDns(dns { throw UnknownHostException() }, dns {
            assertEquals("example.xyz", it)
            listOf(address)
        })
        assertEquals(listOf(address), dns.lookup("example.xyz"))
    }
    @Test fun localNamesAreNotSentToPublicResolver() {
        val dns = FallbackDns(dns { throw UnknownHostException() }, dns { error("Private lookup leaked") })
        for (name in listOf("tv", "tv.local", "tv.lan")) {
            assertTrue(runCatching { dns.lookup(name) }.exceptionOrNull() is UnknownHostException)
        }
    }
}
