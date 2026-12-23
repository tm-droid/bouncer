package com.tanush.bouncer.ui.navigation

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import org.junit.Assert.assertEquals
import org.junit.Test

/** The bar-or-rail rule behind [AdaptiveNavigationFrame]. */
class AdaptiveNavigationTest {

    @Test
    fun `a compact window keeps the bottom bar`() {
        assertEquals(AppNavigationLayout.BottomBar, navigationLayoutFor(WindowWidthSizeClass.Compact))
    }

    @Test
    fun `medium and expanded windows take the rail`() {
        assertEquals(AppNavigationLayout.Rail, navigationLayoutFor(WindowWidthSizeClass.Medium))
        assertEquals(AppNavigationLayout.Rail, navigationLayoutFor(WindowWidthSizeClass.Expanded))
    }

    @Test
    fun `lists stop growing at the expanded breakpoint`() {
        assertEquals(840f, MaxListContentWidth.value)
    }
}
