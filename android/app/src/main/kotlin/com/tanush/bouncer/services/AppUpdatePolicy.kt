package com.tanush.bouncer.services

import com.tanush.bouncer.data.AppJson
import kotlinx.serialization.Serializable

/**
 * When an install must update before it can be used. Two signals, either one sufficient:
 *
 * - **Play's in-app update priority.** CI uploads a release at [FORCED_PRIORITY] when its push
 *   carries a `Force-Update: yes` trailer (`ci.yml`). Play reports the highest priority of every
 *   version between the installed one and the latest, so a tester who skipped the forced release
 *   still gets it.
 * - **A minimum versionCode** in the `app-config` file of the `cricket-stats` bucket, set with
 *   `appwrite/tools/set-min-version.mjs`. It reaches installs Play has no update for: a sideloaded
 *   CI APK, or a Play Store whose update cache has not refreshed yet.
 *
 * Both exist so a server change that old builds cannot survive (a deleted function, a renamed
 * table) can retire those builds instead of leaving them silently broken.
 *
 * The remote minimum is honoured only when it is plausible ([MAX_PLAUSIBLE_VERSION_CODE],
 * [MAX_MINIMUM_LEAD]). It is data from a Storage file, and a file anyone could once replace must
 * not be able to lock every install out with a minimum no build satisfies.
 */
object AppUpdatePolicy {
    /** The in-app update priority Play's range tops out at; anything lower is optional. */
    const val FORCED_PRIORITY = 5

    /**
     * CI builds are `1000 + run number` (`ci.yml`); a local build is 8. A local build is never
     * gated, or a live minimum would lock the developer out of their own debug build.
     */
    const val CI_VERSION_CODE_FLOOR = 1000

    /**
     * The highest minimum this policy will ever honour. CI builds are `1000 + run number`, so this
     * is ~99,000 CI runs away. Anything above it is not a build that exists or will.
     */
    const val MAX_PLAUSIBLE_VERSION_CODE = 100_000

    /**
     * How far above the installed build a minimum may sit and still be honoured.
     *
     * A real minimum is a build that has shipped, so it is never far ahead of an install that is
     * still in use. A minimum thousands of builds ahead is either a typo or a forged `app-config`
     * (the file sat in a guest-writable bucket, Appwrite audit C2), and honouring it would lock the
     * install behind "Update Bouncer" with nothing to update to. 1,000 CI runs covers any install
     * old enough to still be worth retiring; one further behind is left alone rather than bricked.
     */
    const val MAX_MINIMUM_LEAD = 1_000

    fun playForces(installed: Int, updateAvailable: Boolean, priority: Int): Boolean =
        installed >= CI_VERSION_CODE_FLOOR && updateAvailable && priority >= FORCED_PRIORITY

    fun belowMinimum(installed: Int, minimum: Int?): Boolean =
        installed >= CI_VERSION_CODE_FLOOR &&
            minimum != null &&
            installed < minimum &&
            isPlausibleMinimum(installed, minimum)

    /**
     * True when a gated build was sent a minimum it refuses as implausible, which is worth
     * reporting: it is either a mistake in `set-min-version.mjs` or a tampered `app-config`. A
     * local build is never gated, so nothing it is sent counts.
     */
    fun implausibleMinimum(installed: Int, minimum: Int?): Boolean =
        installed >= CI_VERSION_CODE_FLOOR && minimum != null && !isPlausibleMinimum(installed, minimum)

    /**
     * Whether [minimum] could be a real retirement for [installed], rather than one no update can
     * satisfy. Only the remote minimum goes through this: Play's priority path is Play's own data.
     */
    private fun isPlausibleMinimum(installed: Int, minimum: Int): Boolean =
        minimum <= MAX_PLAUSIBLE_VERSION_CODE && minimum.toLong() - installed <= MAX_MINIMUM_LEAD

    /** The published minimum, or null when the file is unreadable or sets none. */
    fun parseMinimum(bytes: ByteArray): Int? =
        runCatching { AppJson.decodeFromString<AppConfig>(bytes.decodeToString()).minVersionCode }
            .getOrNull()
            ?.takeIf { it > 0 }

    @Serializable
    internal data class AppConfig(val minVersionCode: Int = 0)
}
