package com.tanush.bouncer.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val ITERATIONS = 5
private const val LIST_WAIT_MS = 15_000L
private const val SWIPE_STEPS = 20
private const val TAB_SWIPES = 3
private const val FLINGS = 3

/**
 * Frame times on the screens people scroll. Compare `frameDurationCpuMs` and `frameOverrunMs` between
 * two builds on the same device; an emulator's absolute numbers say nothing about a phone's.
 *
 * Recent is used throughout: it always lists matches, where Live is empty between games.
 */
@RunWith(AndroidJUnit4::class)
class FrameBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun scrollHome() = frames(setup = { openRecent() }) {
        val list = checkNotNull(device.findObject(By.scrollable(true).hasDescendant(MATCH_ROW))) { "no match list" }
        list.setGestureMargin(device.displayWidth / 5)
        repeat(FLINGS) { list.fling(Direction.DOWN) }
        repeat(FLINGS) { list.fling(Direction.UP) }
    }

    @Test
    fun openMatch() = frames(setup = { openRecent() }) {
        openFirstMatch()
        device.waitForIdle()
    }

    @Test
    fun swipeMatchTabs() = frames(
        setup = {
            openRecent()
            openFirstMatch()
            device.waitForIdle()
        },
    ) {
        repeat(TAB_SWIPES) { swipeTab(forward = true) }
        repeat(TAB_SWIPES) { swipeTab(forward = false) }
    }

    private fun frames(
        setup: MacrobenchmarkScope.() -> Unit,
        measure: MacrobenchmarkScope.() -> Unit,
    ) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        iterations = ITERATIONS,
        // No startupMode: COLD closes the app after setupBlock, and the measured part would run on the launcher.
        setupBlock = {
            killProcess()
            pressHome()
            grantNotificationPermission()
            startActivityAndWait()
            dismissFirstRun()
            setup()
        },
        measureBlock = measure,
    )

    private fun MacrobenchmarkScope.openRecent() {
        showRecentMatches()
        check(device.wait(Until.hasObject(MATCH_ROW), LIST_WAIT_MS)) { "Recent listed no matches" }
    }

    private fun MacrobenchmarkScope.openFirstMatch() {
        checkNotNull(device.findObject(MATCH_ROW)) { "no match row to open" }.click()
        check(device.wait(Until.hasObject(By.desc("Back")), LIST_WAIT_MS)) { "the match did not open" }
    }

    private fun MacrobenchmarkScope.swipeTab(forward: Boolean) {
        val right = device.displayWidth * 4 / 5
        val left = device.displayWidth / 5
        val y = device.displayHeight * 2 / 3
        if (forward) device.swipe(right, y, left, y, SWIPE_STEPS) else device.swipe(left, y, right, y, SWIPE_STEPS)
        device.waitForIdle()
    }

    private companion object {
        /** Every match row carries a "format · series" line; nothing else on Home uses the separator. */
        val MATCH_ROW = By.textContains(" · ")
    }
}
