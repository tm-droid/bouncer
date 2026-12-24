package com.tanush.bouncer.baselineprofile

import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val TAG = "ContentBenchmark"
private const val RUNS = 7
private const val CONTENT_WAIT_MS = 30_000L
private const val SETTLE_MS = 3_000L
private const val AGE_SCRIPT = "/data/local/tmp/age-saved-lists.sh"

/**
 * How long a reader waits for something to read, which the startup benchmark cannot say: it stops at
 * the first frame, and that may be a skeleton. Every run is logged under `ContentBenchmark`.
 *
 * Expects an app that is past onboarding and has loaded Home once. The numbers include the network,
 * so compare two builds minutes apart on one connection, by their medians.
 */
@RunWith(AndroidJUnit4::class)
class ContentBenchmark {

    /** `enabledRules` is how a baseline-profile run turns benchmarks off; it only reaches those with a rule. */
    @Before
    fun skipInProfileRuns() = assumeTrue(
        "a profile run",
        InstrumentationRegistry.getArguments().getString("androidx.benchmark.enabledRules") == null,
    )

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    /** From the launch intent to the first match row on Recent, with the lists saved by the run before. */
    @Test
    fun coldStartToMatches() = measure("coldStartToMatches") {
        launchCold()
        recentRowsFrom(SystemClock.elapsedRealtime())
    }

    /**
     * [coldStartToMatches] with the saved lists made five hours old before each launch: the first open
     * of the day. Needs a rooted emulator (`adb root`) with [AGE_SCRIPT] pushed, and is skipped without.
     */
    @Test
    fun firstOpenOfTheDay() {
        assumeTrue("no $AGE_SCRIPT", device.executeShellCommand("ls $AGE_SCRIPT").trim() == AGE_SCRIPT)
        measure("firstOpenOfTheDay") {
            launchCold { check("aged" in device.executeShellCommand("sh $AGE_SCRIPT")) { "could not age the lists" } }
            recentRowsFrom(SystemClock.elapsedRealtime())
        }
    }

    /** From tapping a finished match to its scorecard's first batting table, on the Scorecard tab. */
    @Test
    fun matchToScorecard() = measure("matchToScorecard") {
        launchCold()
        check(device.wait(Until.hasObject(By.text("Recent")), CONTENT_WAIT_MS))
        device.findObject(By.text("Recent")).click()
        check(device.wait(Until.hasObject(MATCH_ROW), CONTENT_WAIT_MS))
        Thread.sleep(SETTLE_MS)
        val started = SystemClock.elapsedRealtime()
        device.findObject(MATCH_ROW).click()
        check(device.wait(Until.hasObject(By.text("Scorecard")), CONTENT_WAIT_MS))
        device.findObject(By.text("Scorecard")).click()
        waitFor(By.text("Batter"), started)
    }

    private fun recentRowsFrom(started: Long): Long {
        check(device.wait(Until.hasObject(By.text("Recent")), CONTENT_WAIT_MS))
        device.findObject(By.text("Recent")).click()
        return waitFor(MATCH_ROW, started)
    }

    private fun waitFor(content: BySelector, started: Long): Long {
        assertTrue("$content never came", device.wait(Until.hasObject(content), CONTENT_WAIT_MS))
        return SystemClock.elapsedRealtime() - started
    }

    private fun launchCold(whileStopped: () -> Unit = {}) {
        device.pressHome()
        device.executeShellCommand("am force-stop $TARGET_PACKAGE")
        Thread.sleep(SETTLE_MS)
        whileStopped()
        val context = instrumentation.context
        val intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(TARGET_PACKAGE))
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun measure(name: String, run: () -> Long) {
        val times = List(RUNS) { run() }
        Log.i(TAG, "$name median=${times.sorted()[RUNS / 2]} all=$times")
    }

    private companion object {
        val MATCH_ROW: BySelector = By.textContains(" · ")
    }
}
