package com.example.qingji.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * Warm handmade-paper backdrop: cream gradient, soft terracotta and sage washes,
 * plus a few quiet sun and leaf marks tucked into the page edges.
 */
@Composable
fun Modifier.qingjiPaper(): Modifier {
    val c = colors
    return this.drawBehind {
        val width = size.width
        val height = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(c.canvasTop, c.canvas, c.canvasBottom),
                startY = 0f,
                endY = height
            )
        )

        // Apricot glow in the upper-right corner.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.primary.copy(alpha = if (c.isDark) 0.18f else 0.24f),
                    Color.Transparent
                ),
                center = Offset(width * 1.02f, height * 0.03f),
                radius = width * 0.92f
            )
        )

        // Sun-warmed cream at the left, like light falling on a notebook.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.heroAccent.copy(alpha = if (c.isDark) 0.06f else 0.19f),
                    Color.Transparent
                ),
                center = Offset(-width * 0.05f, height * 0.23f),
                radius = width * 0.80f
            )
        )

        // A wash of sage near the lower-right edge.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    c.income.copy(alpha = if (c.isDark) 0.10f else 0.15f),
                    Color.Transparent
                ),
                center = Offset(width * 1.02f, height * 0.88f),
                radius = width * 0.95f
            )
        )

        // Faint concentric sun rings behind the header.
        val ringCenter = Offset(width * 0.94f, 0f)
        val ringStroke = 1.dp.toPx()
        drawCircle(
            color = c.copper.copy(alpha = 0.15f),
            radius = width * 0.24f,
            center = ringCenter,
            style = Stroke(ringStroke)
        )
        drawCircle(
            color = c.copper.copy(alpha = 0.10f),
            radius = width * 0.33f,
            center = ringCenter,
            style = Stroke(ringStroke)
        )

        // Layered leaf silhouettes in the bottom corners.
        rotate(degrees = -32f, pivot = Offset(width * 0.92f, height * 0.95f)) {
            drawOval(
                color = c.income.copy(alpha = if (c.isDark) 0.08f else 0.12f),
                topLeft = Offset(width * 0.68f, height * 0.88f),
                size = Size(width * 0.52f, height * 0.16f)
            )
            drawOval(
                color = c.primary.copy(alpha = if (c.isDark) 0.06f else 0.08f),
                topLeft = Offset(width * 0.83f, height * 0.99f),
                size = Size(width * 0.45f, height * 0.14f)
            )
        }
        rotate(degrees = 24f, pivot = Offset(0f, height * 0.90f)) {
            drawOval(
                color = c.income.copy(alpha = if (c.isDark) 0.07f else 0.10f),
                topLeft = Offset(-width * 0.18f, height * 0.86f),
                size = Size(width * 0.42f, height * 0.17f)
            )
        }
    }
}
