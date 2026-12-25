package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SpiderWebHighlight
import com.example.ui.theme.SpiderWebLine
import com.example.ui.theme.SpyderBgCharcoal
import com.example.ui.theme.SpyderCyan
import com.example.ui.theme.SpyderSurfaceDark
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Full-bleed pure black background decorated with crisp neon-blue tinted geometric spider webs
 * echoing the Spyder binary spider identity.
 */
@Composable
fun SpiderWebBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SpyderBgCharcoal,
                        SpyderSurfaceDark,
                        SpyderBgCharcoal
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseDim = min(size.width, size.height)
            // Top-right corner neon-blue web
            drawCornerSpiderWeb(
                anchor = Offset(size.width * 0.96f, size.height * 0.03f),
                maxRadius = baseDim * 0.62f,
                startAngleDeg = 95f,
                sweepAngleDeg = 175f,
                spokes = 9,
                rings = 7,
                lineColor = SpiderWebLine.copy(alpha = 0.28f),
                highlightColor = SpiderWebHighlight.copy(alpha = 0.16f)
            )
            // Bottom-left corner neon-blue web
            drawCornerSpiderWeb(
                anchor = Offset(size.width * 0.03f, size.height * 0.94f),
                maxRadius = baseDim * 0.56f,
                startAngleDeg = -95f,
                sweepAngleDeg = 165f,
                spokes = 8,
                rings = 6,
                lineColor = SpiderWebLine.copy(alpha = 0.24f),
                highlightColor = SpiderWebHighlight.copy(alpha = 0.14f)
            )
            // Subtle top-left anchor web
            drawCornerSpiderWeb(
                anchor = Offset(0f, size.height * 0.22f),
                maxRadius = baseDim * 0.28f,
                startAngleDeg = -55f,
                sweepAngleDeg = 115f,
                spokes = 6,
                rings = 4,
                lineColor = SpiderWebLine.copy(alpha = 0.18f),
                highlightColor = SpiderWebHighlight.copy(alpha = 0.11f)
            )
        }
        content()
    }
}

private fun DrawScope.drawCornerSpiderWeb(
    anchor: Offset,
    maxRadius: Float,
    startAngleDeg: Float,
    sweepAngleDeg: Float,
    spokes: Int,
    rings: Int,
    lineColor: Color,
    highlightColor: Color
) {
    val spokeAnglesRad = (0 until spokes).map { index ->
        val fraction = if (spokes > 1) index.toFloat() / (spokes - 1) else 0f
        Math.toRadians((startAngleDeg + sweepAngleDeg * fraction).toDouble())
    }

    for (angle in spokeAnglesRad) {
        val end = Offset(
            x = anchor.x + (cos(angle) * maxRadius).toFloat(),
            y = anchor.y + (sin(angle) * maxRadius).toFloat()
        )
        drawLine(
            color = highlightColor,
            start = anchor,
            end = end,
            strokeWidth = 1.3f
        )
    }

    for (ringIdx in 1..rings) {
        val r = maxRadius * (ringIdx.toFloat() / rings)
        val path = Path()
        for (i in spokeAnglesRad.indices) {
            val angle = spokeAnglesRad[i]
            val pt = Offset(
                x = anchor.x + (cos(angle) * r).toFloat(),
                y = anchor.y + (sin(angle) * r).toFloat()
            )
            if (i == 0) {
                path.moveTo(pt.x, pt.y)
            } else {
                val prevAngle = spokeAnglesRad[i - 1]
                val midAngle = (prevAngle + angle) / 2.0
                val sagRadius = r * 0.91f
                val ctrl = Offset(
                    x = anchor.x + (cos(midAngle) * sagRadius).toFloat(),
                    y = anchor.y + (sin(midAngle) * sagRadius).toFloat()
                )
                path.quadraticTo(ctrl.x, ctrl.y, pt.x, pt.y)
            }
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.1f)
        )
    }
}

@Composable
fun SpiderMascotAvatar(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape((size.value * 0.24f).dp)
    Image(
        painter = painterResource(id = R.drawable.img_spider_logo),
        contentDescription = "Spyder binary neon blue spider logo",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(width = 1.dp, color = SpyderCyan.copy(alpha = 0.5f), shape = shape)
    )
}
