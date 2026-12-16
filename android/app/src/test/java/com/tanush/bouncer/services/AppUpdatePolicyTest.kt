package com.tanush.bouncer.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {

    private val ciBuild = AppUpdatePolicy.CI_VERSION_CODE_FLOOR + 140

    @Test
    fun `Play forces only a priority 5 update that is available`() {
        assertTrue(AppUpdatePolicy.playForces(ciBuild, updateAvailable = true, priority = 5))
        assertFalse(AppUpdatePolicy.playForces(ciBuild, updateAvailable = true, priority = 4))
        assertFalse(AppUpdatePolicy.playForces(ciBuild, updateAvailable = false, priority = 5))
    }

    @Test
    fun `a build below the published minimum is retired, one at or above it is not`() {
        assertTrue(AppUpdatePolicy.belowMinimum(ciBuild, ciBuild + 1))
        assertFalse(AppUpdatePolicy.belowMinimum(ciBuild, ciBuild))
        assertFalse(AppUpdatePolicy.belowMinimum(ciBuild, null))
    }

    @Test
    fun `a local build is never gated`() {
        // A local build is versionCode 8; a live minimum must not lock out a debug build.
        assertFalse(AppUpdatePolicy.belowMinimum(8, ciBuild))
        assertFalse(AppUpdatePolicy.playForces(8, updateAvailable = true, priority = 5))
    }

    @Test
    fun `a minimum no build could satisfy is ignored, not obeyed`() {
        // Appwrite audit C2: app-config sat in a guest-writable bucket, so one upload of
        // {"minVersionCode": 2147483647} would have locked every install behind "Update Bouncer"
        // with nothing to update to.
        assertFalse(AppUpdatePolicy.belowMinimum(ciBuild, Int.MAX_VALUE))
        assertFalse(AppUpdatePolicy.belowMinimum(ciBuild, AppUpdatePolicy.MAX_PLAUSIBLE_VERSION_CODE + 1))
        assertFalse(AppUpdatePolicy.belowMinimum(ciBuild, ciBuild + AppUpdatePolicy.MAX_MINIMUM_LEAD + 1))
        assertTrue(AppUpdatePolicy.implausibleMinimum(ciBuild, Int.MAX_VALUE))
        assertTrue(AppUpdatePolicy.implausibleMinimum(ciBuild, ciBuild + AppUpdatePolicy.MAX_MINIMUM_LEAD + 1))
    }

    @Test
    fun `a minimum within the plausible lead still retires the build`() {
        assertTrue(AppUpdatePolicy.belowMinimum(ciBuild, ciBuild + AppUpdatePolicy.MAX_MINIMUM_LEAD))
        assertFalse(AppUpdatePolicy.implausibleMinimum(ciBuild, ciBuild + AppUpdatePolicy.MAX_MINIMUM_LEAD))
        assertFalse(AppUpdatePolicy.implausibleMinimum(ciBuild, ciBuild))
        assertFalse(AppUpdatePolicy.implausibleMinimum(ciBuild, null))
    }

    @Test
    fun `the plausible ceiling holds even when the lead would allow it`() {
        val nearCeiling = AppUpdatePolicy.MAX_PLAUSIBLE_VERSION_CODE - 10
        assertTrue(AppUpdatePolicy.belowMinimum(nearCeiling, AppUpdatePolicy.MAX_PLAUSIBLE_VERSION_CODE))
        assertFalse(AppUpdatePolicy.belowMinimum(nearCeiling, AppUpdatePolicy.MAX_PLAUSIBLE_VERSION_CODE + 1))
    }

    @Test
    fun `a local build never reports a minimum as implausible`() {
        // A debug build is versionCode 8, so any real minimum is far "ahead" of it. It is never
        // gated, and a published minimum must not raise an error from every developer launch.
        assertFalse(AppUpdatePolicy.implausibleMinimum(8, ciBuild))
        assertFalse(AppUpdatePolicy.implausibleMinimum(8, Int.MAX_VALUE))
    }

    @Test
    fun `the app-config file parses, and anything unreadable is no minimum`() {
        assertEquals(1234, AppUpdatePolicy.parseMinimum("""{"minVersionCode":1234,"note":"x"}""".toByteArray()))
        assertNull(AppUpdatePolicy.parseMinimum("""{"minVersionCode":0}""".toByteArray()))
        assertNull(AppUpdatePolicy.parseMinimum("""{}""".toByteArray()))
        assertNull(AppUpdatePolicy.parseMinimum("<html>".toByteArray()))
    }
}
