package com.tanush.bouncer.network

import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrapeFetcherTimeoutTest {

    /** A page that trickles in never trips the read timeout, so only a bound on the whole call ends it. */
    @Test
    fun `a stalled page ends at the caller's timeout, as a timeout`() {
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse.Builder().body("x".repeat(1_000)).throttleBody(1, 200, TimeUnit.MILLISECONDS).build(),
            )
            val started = System.nanoTime()
            assertThrows(SocketTimeoutException::class.java) {
                ScrapeFetcher.getString(server.url("/").toString(), "test", timeoutMs = 500)
            }
            val tookMs = (System.nanoTime() - started) / 1_000_000
            assertTrue("took $tookMs ms", tookMs in 400..5_000)
        }
    }
}
