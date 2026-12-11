package cu.nauta.auto.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Símbolo de infinito (lemniscata) con un destello que lo recorre. Reemplaza al contador en Nauta Plus. */
@Composable
fun InfinityLoop(active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "infinito")
    val progress by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "recorrido",
    )
    val pulse by transition.animateFloat(
        0.55f, 1f,
        infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "brillo",
    )
    Canvas(modifier.width(180.dp).height(84.dp)) {
        val a = size.width / 2f - 8.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val d = 1 + sin(t) * sin(t)
            val x = cx + (a * cos(t) / d).toFloat()
            val y = cy + (a * sin(t) * cos(t) / d * 1.5).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val width = 9.dp.toPx()
        // Trazo base tenue
        drawPath(path, JCyan.copy(alpha = if (active) 0.25f else 0.18f), style = Stroke(width, cap = StrokeCap.Round))
        if (!active) return@Canvas
        // Destello que recorre el símbolo
        val measure = PathMeasure().apply { setPath(path, false) }
        val length = measure.length
        val segment = length * 0.28f
        val start = progress * length
        val bright = Path()
        val end = start + segment
        if (end <= length) {
            measure.getSegment(start, end, bright, true)
        } else {
            measure.getSegment(start, length, bright, true)
            measure.getSegment(0f, end - length, bright, true)
        }
        drawPath(
            bright,
            Brush.linearGradient(listOf(JBlue, JCyan, JPurple), Offset.Zero, Offset(size.width, size.height)),
            alpha = pulse,
            style = Stroke(width, cap = StrokeCap.Round),
        )
    }
}
