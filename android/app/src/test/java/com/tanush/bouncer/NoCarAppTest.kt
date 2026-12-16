package com.tanush.bouncer

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Android Auto support was removed (December 2026, the owner's decision). Its service was an
 * exported manifest entry backed by the Car App library, so a half-removal fails at runtime rather
 * than at compile time: a manifest entry whose class is gone lets a car host bind a missing service,
 * and a leftover `minCarApiLevel` or IOT category keeps the app listed as a car app.
 */
class NoCarAppTest {

    @Test
    fun `the manifest declares no car app service`() {
        val manifest = locate("app/src/main/AndroidManifest.xml").readText()
        for (marker in listOf("androidx.car.app", "com.google.android.gms.car.application", "automotive_app_desc")) {
            assertFalse("AndroidManifest.xml still mentions $marker", manifest.contains(marker))
        }
    }

    @Test
    fun `the Car App library is not a dependency`() {
        val catalog = locate("gradle/libs.versions.toml").readText()
        assertFalse("libs.versions.toml still lists androidx.car.app", catalog.contains("androidx.car.app"))
        val build = locate("app/build.gradle.kts").readText()
        assertFalse("app/build.gradle.kts still depends on libs.car.app", build.contains("libs.car.app"))
    }

    @Test
    fun `no car descriptor resource is left`() {
        val xmlDir = locate("app/src/main/res/xml")
        assertFalse("res/xml/automotive_app_desc.xml is back", File(xmlDir, "automotive_app_desc.xml").exists())
    }

    private fun locate(relativePath: String): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relativePath)
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        error("could not find $relativePath from ${System.getProperty("user.dir")}")
    }
}
