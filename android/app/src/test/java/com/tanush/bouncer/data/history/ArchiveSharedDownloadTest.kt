package com.tanush.bouncer.data.history

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** A match's card, commentary and info load side by side, and each of them wants the same archive file. */
class ArchiveSharedDownloadTest {

    @Before
    fun setUp() = mockkObject(StaticSite)

    @After
    fun tearDown() = unmockkObject(StaticSite)

    @Test
    fun `callers asking together share one download`() = runTest {
        val id = "990000001"
        coEvery { StaticSite.fetch(any(), any(), any(), any()) } coAnswers {
            delay(DOWNLOAD_MS)
            """{"v":1,"id":"$id"}""".toByteArray()
        }

        val matches = List(3) { async { ArchiveClient.match(id) } }.awaitAll()

        assertEquals(listOf(id, id, id), matches.map { it?.id })
        coVerify(exactly = 1) { StaticSite.fetch(any(), any(), any(), any()) }
    }

    @Test
    fun `a match the archive does not hold is asked for once`() = runTest {
        coEvery { StaticSite.fetch(any(), any(), any(), any()) } coAnswers {
            delay(DOWNLOAD_MS)
            null
        }

        val matches = List(3) { async { ArchiveClient.match("990000002") } }.awaitAll()

        assertEquals(listOf(null, null, null), matches)
        coVerify(exactly = 1) { StaticSite.fetch(any(), any(), any(), any()) }
    }

    private companion object {
        /** Long enough that all three callers arrive while the download is still running. */
        const val DOWNLOAD_MS = 200L
    }
}
