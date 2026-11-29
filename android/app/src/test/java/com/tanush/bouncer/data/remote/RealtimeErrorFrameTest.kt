package com.tanush.bouncer.data.remote

import android.content.Context
import io.appwrite.Client
import io.appwrite.services.Realtime
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A Realtime error frame must reach `onError`, never the thread's uncaught-exception handler.
 *
 * ANDROID-5Y: with the project paused, the server answered the socket with
 * `{"type":"error", … "project_paused"}`. SDK 25.1.0 threw that from a coroutine with no handler,
 * which killed the app about two seconds after every launch. 27.1.0 delivers it to `onError`.
 * This drives the real SDK against a local socket, so a downgrade or an upstream regression fails
 * here instead of on users' phones.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RealtimeErrorFrameTest {

    private lateinit var server: MockWebServer
    private val uncaught = CopyOnWriteArrayList<Throwable>()
    private var previousHandler: Thread.UncaughtExceptionHandler? = null
    @Volatile private var serverSocket: WebSocket? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        // MockWebServer.close() waits for open sockets, so drop the server end first.
        serverSocket?.close(NORMAL_CLOSURE, null)
        server.close()
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        Dispatchers.resetMain()
    }

    @Test
    fun `project_paused error frame goes to onError and does not crash`() {
        server.enqueue(
            MockResponse.Builder()
                .webSocketUpgrade(object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        serverSocket = webSocket
                        webSocket.send(PROJECT_PAUSED_FRAME)
                    }
                })
                .build(),
        )
        val client = Client(mockContext())
            .setEndpoint("http://${server.hostName}:${server.port}/v1")
            .setEndpointRealtime("ws://${server.hostName}:${server.port}/v1")
            .setProject("test-project")
        val realtime = Realtime(client)
        val delivered = CountDownLatch(1)
        val errors = CopyOnWriteArrayList<Pair<Throwable?, Int?>>()
        realtime.onError { error, code ->
            errors += error to code
            delivered.countDown()
        }

        realtime.subscribe("databases.db.tables.t.rows.r") { }

        assertTrue("onError never fired", delivered.await(10, TimeUnit.SECONDS))
        // The SDK finishes the coroutine that delivered the frame; give a crash a moment to land.
        Thread.sleep(SETTLE_MS)
        realtime.disconnect()
        assertEquals("error frame escaped as an uncaught exception", emptyList<Throwable>(), uncaught.toList())
        assertTrue(errors.isNotEmpty())
    }

    private fun mockContext(): Context = mockk(relaxed = true) {
        every { packageName } returns "com.tanush.bouncer.test"
    }

    private companion object {
        const val SETTLE_MS = 500L
        const val NORMAL_CLOSURE = 1000
        const val PROJECT_PAUSED_FRAME =
            """{"type":"error","data":{"code":403,"message":"Project is paused","type":"project_paused"}}"""
    }
}
