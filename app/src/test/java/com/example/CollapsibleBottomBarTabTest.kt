package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode
import com.example.ui.components.CollapseTabSeamOverlap
import com.example.ui.components.CollapsibleBarTopTab
import com.example.ui.components.CollapsibleBottomBarFrame
import com.example.ui.components.expressiveBottomBarBorderAlpha
import com.example.ui.components.expressiveBottomBarColor
import com.example.ui.theme.LuzIslaTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class CollapsibleBottomBarTabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val defaultTabs = listOf(
        NavTabItem(HomeRoute, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavTabItem(CalendarRoute, "Calendario", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
        NavTabItem(CircuitsRoute, "Circuitos", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_circuits"),
        NavTabItem(SettingsRoute, "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    @Test
    fun fusedCollapseTabAddsZeroMeasuredBarHeightAndOverlapsPillTopEdge() {
        var showTab by mutableStateOf(false)
        var measuredHeightAuto = -1
        var measuredHeightPill = -1
        var collapseCount = 0

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, liteMode = false) {
                Box(modifier = Modifier.width(380.dp)) {
                    CollapsibleBottomBarFrame(
                        showCollapseTab = showTab,
                        collapseTab = {
                            CollapsibleBarTopTab(
                                isDark = false,
                                blurSupported = true,
                                onCollapse = { collapseCount++ }
                            )
                        },
                        bottomBar = {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                ExpressiveFloatingBottomBar(
                                    tabs = defaultTabs,
                                    isSelected = { it.route == HomeRoute },
                                    hasAppUpdateAvailable = false,
                                    isDark = false,
                                    blurSupported = true,
                                    motionEnabled = false,
                                    onSelectTab = {}
                                )
                            }
                        },
                        onBarHeightMeasured = { h ->
                            if (!showTab) measuredHeightAuto = h else measuredHeightPill = h
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue("Expected positive auto bar height", measuredHeightAuto > 0)

        showTab = true
        composeRule.waitForIdle()
        assertEquals(
            "Fused collapse tab must add zero extra height to measured bottom bar height",
            measuredHeightAuto,
            measuredHeightPill
        )

        val tabBounds = composeRule.onNodeWithTag("bottom_bar_collapse_pill")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Ocultar barra de navegación")
                )
            )
            .getUnclippedBoundsInRoot()
        val barBounds = composeRule.onNodeWithTag("main_bottom_bar").getUnclippedBoundsInRoot()

        val tabCenterX = (tabBounds.left + tabBounds.right) / 2
        val barCenterX = (barBounds.left + barBounds.right) / 2
        assertTrue(
            "Tab should be horizontally centered on the pill (tab=$tabCenterX, bar=$barCenterX)",
            abs((tabCenterX - barCenterX).value) <= 1f
        )

        val actualOverlap = tabBounds.bottom - barBounds.top
        assertTrue(
            "Tab bottom should overlap pill top border by ~${CollapseTabSeamOverlap} (actual=$actualOverlap)",
            abs((actualOverlap - CollapseTabSeamOverlap).value) <= 1.5f
        )

        composeRule.onNodeWithTag("bottom_bar_collapse_pill").performClick()
        composeRule.waitForIdle()
        assertEquals(1, collapseCount)

        composeRule.onNodeWithTag("bottom_bar_collapse_pill").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertEquals(2, collapseCount)
    }

    @Test
    fun middleNavigationTabsStayClickableWithFusedCollapseTabInDarkAndLiteModes() {
        var selectedRoute by mutableStateOf<Any>(HomeRoute)
        var collapseCount = 0

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, liteMode = true) {
                Box(modifier = Modifier.width(360.dp)) {
                    CollapsibleBottomBarFrame(
                        showCollapseTab = true,
                        collapseTab = {
                            CollapsibleBarTopTab(
                                isDark = true,
                                blurSupported = false,
                                onCollapse = { collapseCount++ }
                            )
                        },
                        bottomBar = {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                ExpressiveFloatingBottomBar(
                                    tabs = defaultTabs,
                                    isSelected = { it.route == selectedRoute },
                                    hasAppUpdateAvailable = false,
                                    isDark = true,
                                    blurSupported = false,
                                    motionEnabled = false,
                                    onSelectTab = { selectedRoute = it }
                                )
                            }
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_calendar").performClick()
        composeRule.waitForIdle()
        assertEquals(CalendarRoute, selectedRoute)
        assertEquals("Tapping Calendario must not trigger collapse", 0, collapseCount)

        composeRule.onNodeWithTag("nav_circuits").performClick()
        composeRule.waitForIdle()
        assertEquals(CircuitsRoute, selectedRoute)
        assertEquals("Tapping Circuitos must not trigger collapse", 0, collapseCount)
    }

    @Test
    fun bottomBarColorsAndBordersAreStrictlyOpaqueInLiteMode() {
        var liteLightColor = Color.Unspecified
        var liteDarkColor = Color.Unspecified
        var liteLightBorderAlpha = -1f
        var liteDarkBorderAlpha = -1f
        var normalDarkBorderAlpha = -1f

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, liteMode = true) {
                liteLightColor = expressiveBottomBarColor(isDark = false, blurSupported = true)
                liteLightBorderAlpha = expressiveBottomBarBorderAlpha(isDark = false)
            }
            LuzIslaTheme(themeMode = ThemeMode.DARK, liteMode = true) {
                liteDarkColor = expressiveBottomBarColor(isDark = true, blurSupported = true)
                liteDarkBorderAlpha = expressiveBottomBarBorderAlpha(isDark = true)
            }
            LuzIslaTheme(themeMode = ThemeMode.DARK, liteMode = false) {
                normalDarkBorderAlpha = expressiveBottomBarBorderAlpha(isDark = true)
            }
        }

        composeRule.waitForIdle()
        assertEquals(1f, liteLightColor.alpha, 0.0001f)
        assertEquals(1f, liteDarkColor.alpha, 0.0001f)
        assertEquals(1f, liteLightBorderAlpha, 0.0001f)
        assertEquals(1f, liteDarkBorderAlpha, 0.0001f)
        assertTrue("Normal mode border keeps subtle translucency", normalDarkBorderAlpha < 1f)
    }
}
