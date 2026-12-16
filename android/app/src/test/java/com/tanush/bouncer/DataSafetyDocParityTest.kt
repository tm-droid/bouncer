package com.tanush.bouncer

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pins the Data safety answers in docs/PLAYSTORELISTING.md to the code they describe.
 *
 * Those answers are copied by hand into the Play Console, and they went stale once already: the
 * doc said `sendDefaultPii(true)` and "UUID used solely to sync favourite teams" long after both
 * had changed, and an inaccurate Data safety form is grounds for update rejection. These are the
 * facts that changed without the doc. When one of these assertions fails, update the doc's Data
 * safety section AND the Play Console form, then this test. The doc is a declared test input in
 * app/build.gradle.kts, so editing it re-runs this check.
 */
class DataSafetyDocParityTest {

    private val doc: String by lazy { File("../docs/PLAYSTORELISTING.md").readText() }
    private val manifest: String by lazy { File("src/main/AndroidManifest.xml").readText() }

    private fun manifestFlag(name: String): String? =
        Regex("""android:name="${Regex.escape(name)}"\s+android:value="([^"]*)"""").find(manifest)?.groupValues?.get(1)

    @Test
    fun `the doc states the sendDefaultPii value the manifest sets`() {
        val value = manifestFlag("io.sentry.send-default-pii")
        assertTrue("io.sentry.send-default-pii not found in the manifest", value != null)
        assertTrue(
            "AndroidManifest sets send-default-pii=$value; the Data safety section must say `sendDefaultPii` is **$value**",
            "`sendDefaultPii` is **$value**" in doc,
        )
    }

    @Test
    fun `the doc declares crash screenshots while the manifest attaches them`() {
        if (manifestFlag("io.sentry.attach-screenshot") == "true") {
            assertTrue(
                "Crash screenshots are on; the Data safety section must disclose io.sentry.attach-screenshot=true",
                "io.sentry.attach-screenshot=true" in doc,
            )
        }
    }

    @Test
    fun `the doc declares the device id header while the app sends it`() {
        val client = File("src/main/kotlin/com/tanush/bouncer/data/remote/AppwriteClient.kt").readText()
        if ("x-bouncer-device" in client) {
            assertTrue(
                "AppwriteClient sends x-bouncer-device; the Data safety section must declare it under Device or other IDs",
                "x-bouncer-device" in doc && "Device or other IDs" in doc,
            )
        }
    }
}
