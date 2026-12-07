package com.restaurant.iptv.data.net

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class XtreamClientTest {
    @Test fun compressedHttpsLoginAndBomAreAccepted() = runBlocking {
        val bytes = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write("\uFEFF{\"user_info\":{\"auth\":1,\"status\":\"Active\"}}".toByteArray()) }
        }.toByteArray()
        val engine = MockEngine { req ->
            assertEquals("https", req.url.protocol.name)
            assertEquals(443, req.url.port)
            assertEquals("application/json", req.headers[HttpHeaders.Accept])
            assertEquals("RestaurantIPTV/1.0 (Android)", req.headers[HttpHeaders.UserAgent])
            respond(bytes, HttpStatusCode.OK, headersOf(HttpHeaders.ContentEncoding, "gzip"))
        }
        HttpClient(engine) { install(ContentEncoding) { gzip(); deflate() } }.use {
            assertTrue(XtreamClient(it).authenticate("https://example.test", "user", "secret").ok)
        }
    }

    @Test fun rejectedResponseReportsStatusWithoutLeakingCredentials() = runBlocking {
        val engine = MockEngine { respond("secret", HttpStatusCode(511, "Network Authentication Required")) }
        HttpClient(engine).use {
            val error = runCatching { XtreamClient(it).authenticate("https://example.test", "user", "secret") }.exceptionOrNull()
            assertTrue(error!!.message!!.contains("511"))
            assertFalse(error.message!!.contains("secret"))
            assertFalse(error.message!!.contains("example.test"))
        }
    }

    @Test fun malformedChannelResponseCannotReplaceSavedChannelsWithEmptyList() = runBlocking {
        val engine = MockEngine { req ->
            respond(if (req.url.parameters["action"] == "get_live_categories") "[]" else "<html>Unavailable</html>")
        }
        HttpClient(engine).use {
            assertTrue(runCatching { XtreamClient(it).fetchLiveChannels(1, "https://example.test", "user", "secret") }.isFailure)
        }
    }
}
