package com.example.ui.theme

import android.graphics.Matrix
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

class PolygonShape(
    private val polygon: RoundedPolygon
) : Shape {
    private val androidPath = android.graphics.Path()
    private val matrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        androidPath.reset()
        polygon.toPath(androidPath)
        matrix.reset()
        matrix.setScale(size.width / 2f, size.height / 2f)
        matrix.postTranslate(size.width / 2f, size.height / 2f)
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

class MorphPolygonShape(
    private val morph: Morph,
    private val progress: Float
) : Shape {
    private val androidPath = android.graphics.Path()
    private val matrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        androidPath.reset()
        morph.toPath(progress.coerceIn(0f, 1f), androidPath)
        matrix.reset()
        matrix.setScale(size.width / 2f, size.height / 2f)
        matrix.postTranslate(size.width / 2f, size.height / 2f)
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

object LuzIslaExpressiveShapes {
    val SquirclePolygon: RoundedPolygon by lazy {
        RoundedPolygon(
            numVertices = 4,
            radius = 1f,
            rounding = CornerRounding(radius = 0.44f, smoothing = 0.6f)
        )
    }

    val ScallopEmblemPolygon: RoundedPolygon by lazy {
        RoundedPolygon.star(
            numVerticesPerRadius = 8,
            radius = 1f,
            innerRadius = 0.86f,
            rounding = CornerRounding(radius = 0.24f, smoothing = 0.5f),
            innerRounding = CornerRounding(radius = 0.24f, smoothing = 0.5f)
        )
    }

    val SoftBurstPolygon: RoundedPolygon by lazy {
        RoundedPolygon.star(
            numVerticesPerRadius = 6,
            radius = 1f,
            innerRadius = 0.80f,
            rounding = CornerRounding(radius = 0.26f, smoothing = 0.55f),
            innerRounding = CornerRounding(radius = 0.22f, smoothing = 0.5f)
        )
    }

    val SquircleShape: Shape by lazy { PolygonShape(SquirclePolygon) }

    val EmblemMorph: Morph by lazy { Morph(SquirclePolygon, ScallopEmblemPolygon) }

    val BurstMorph: Morph by lazy { Morph(SquirclePolygon, SoftBurstPolygon) }
}

@Composable
fun rememberMorphPolygonShape(
    morph: Morph,
    active: Boolean,
    motionEnabled: Boolean = LocalExpressiveMotionEnabled.current
): Shape {
    if (LocalLiteMode.current) {
        return androidx.compose.foundation.shape.CircleShape
    }
    if (!motionEnabled) {
        return remember(morph, active) {
            MorphPolygonShape(morph, if (active) 1f else 0f)
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = LuzIslaMotion.bouncySpring(true),
        label = "morph_polygon_progress"
    )
    return remember(morph, progress) {
        MorphPolygonShape(morph, progress)
    }
}
