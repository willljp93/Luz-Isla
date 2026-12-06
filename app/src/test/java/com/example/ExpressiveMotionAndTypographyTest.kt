package com.example

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.LuzIslaTypography
import com.example.ui.theme.asTabularNumeric
import com.example.ui.theme.expressiveSurfaceOverlayColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveMotionAndTypographyTest {

    @Test
    fun motionTokensReturnSpringsWhenEnabledAndSnapWhenDisabled() {
        val spatialEnabled = LuzIslaMotion.spatialSpring<Float>(enabled = true)
        val snappyEnabled = LuzIslaMotion.snappySpring<Float>(enabled = true)
        val bouncyEnabled = LuzIslaMotion.bouncySpring<Float>(enabled = true)
        val tweenEnabled = LuzIslaMotion.effectTween<Float>(enabled = true, durationMillis = 220)

        assertTrue(spatialEnabled is SpringSpec)
        assertTrue(snappyEnabled is SpringSpec)
        assertTrue(bouncyEnabled is SpringSpec)
        assertTrue(tweenEnabled is TweenSpec)

        assertTrue(LuzIslaMotion.spatialSpring<Float>(enabled = false) is SnapSpec)
        assertTrue(LuzIslaMotion.snappySpring<Float>(enabled = false) is SnapSpec)
        assertTrue(LuzIslaMotion.bouncySpring<Float>(enabled = false) is SnapSpec)
        assertTrue(LuzIslaMotion.effectTween<Float>(enabled = false) is SnapSpec)
    }

    @Test
    fun typographyExposesExpressiveHierarchyAndTabularNumericHelper() {
        assertTrue(LuzIslaTypography.displayMedium.fontSize > LuzIslaTypography.displaySmall.fontSize)
        assertTrue(LuzIslaTypography.headlineLarge.fontSize > LuzIslaTypography.headlineMedium.fontSize)

        val tabularStyle = LuzIslaTypography.titleMedium.asTabularNumeric()
        assertEquals("tnum", tabularStyle.fontFeatureSettings)
        assertEquals(LuzIslaTypography.titleMedium.fontSize, tabularStyle.fontSize)
    }

    @Test
    fun expressiveShapesAndSurfaceOverlayTokensAreValid() {
        assertNotNull(LuzIslaExpressiveShapes.SquirclePolygon)
        assertNotNull(LuzIslaExpressiveShapes.ScallopEmblemPolygon)
        assertNotNull(LuzIslaExpressiveShapes.SoftBurstPolygon)
        assertNotNull(LuzIslaExpressiveShapes.SquircleShape)
        assertNotNull(LuzIslaExpressiveShapes.EmblemMorph)
        assertNotNull(LuzIslaExpressiveShapes.BurstMorph)

        val base = Color(0xFF10201B)
        val blurDark = expressiveSurfaceOverlayColor(base = base, isDark = true, blurSupported = true)
        val solidDark = expressiveSurfaceOverlayColor(base = base, isDark = true, blurSupported = false)
        val blurLight = expressiveSurfaceOverlayColor(base = base, isDark = false, blurSupported = true)
        val solidLight = expressiveSurfaceOverlayColor(base = base, isDark = false, blurSupported = false)

        assertTrue(blurDark.alpha < solidDark.alpha)
        assertTrue(blurLight.alpha < solidLight.alpha)
        assertTrue(blurDark.alpha in 0.7f..0.85f)
        assertTrue(solidLight.alpha > 0.9f)
    }
}
