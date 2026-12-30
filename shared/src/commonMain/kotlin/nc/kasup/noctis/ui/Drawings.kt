package nc.kasup.noctis.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** La lune telle qu'elle était cette nuit-là. [phase] : 0 nouvelle, 0,5 pleine. */
@Composable
fun Moon(phase: Double, southern: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) { if (southern) rotate(180f) { moon(phase) } else moon(phase) }
}

private fun DrawScope.moon(phase: Double) {
    val r = size.minDimension / 2
    val c = center
    drawCircle(Night.Raised, r, c)
    val disc = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
    // Le terminateur est une demi-ellipse, dont la largeur suit la phase.
    val half = r * abs(cos(2 * PI * phase)).toFloat()
    val ellipse = Rect(c.x - half, c.y - r, c.x + half, c.y + r)
    val waxing = phase < 0.5
    val gibbous = phase in 0.25..0.75
    val lit = Path().apply {
        arcTo(disc, -90f, if (waxing) 180f else -180f, true)
        arcTo(ellipse, 90f, if (waxing == gibbous) 180f else -180f, false)
        close()
    }
    drawPath(lit, Night.Moon)
}

/** Une silhouette allongée dont la partie [step] (voir BODY_STEPS) s'éclaire. */
@Composable
fun BodyFigure(step: Int, modifier: Modifier = Modifier) {
    @Composable fun lit(vararg steps: Int): Color {
        val color by animateColorAsState(if (step == 7 || step in steps) Night.Lamp else Night.Raised, tween(900))
        return color
    }
    val feet = lit(0); val legs = lit(1); val hips = lit(2); val belly = lit(3)
    val arms = lit(4); val shoulders = lit(5); val head = lit(6)
    Canvas(modifier) {
        val u = size.height / 100f
        val x = size.width / 2
        fun line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, w: Float) =
            drawLine(color, Offset(x + x1 * u, y1 * u), Offset(x + x2 * u, y2 * u), w * u, StrokeCap.Round)
        for (s in listOf(-1f, 1f)) {
            line(arms, s * 14.5f, 29f, s * 18.5f, 53f, 5f)
            line(legs, s * 5.2f, 60f, s * 6f, 86f, 7.6f)
            line(feet, s * 6.4f, 94.5f, s * 10f, 95.5f, 5.4f)
        }
        line(shoulders, 0f, 19f, 0f, 24f, 5f)
        line(shoulders, -8.6f, 26f, 8.6f, 26f, 7.4f)
        fun block(color: Color, w: Float, top: Float, h: Float) =
            drawRoundRect(color, Offset(x - w / 2 * u, top * u), Size(w * u, h * u), CornerRadius(4.5f * u))
        block(belly, 19f, 31.5f, 13f)
        block(hips, 19f, 46f, 9f)
        drawOval(head, Offset(x - 6.2f * u, 1.5f * u), Size(12.4f * u, 15f * u))
    }
}
