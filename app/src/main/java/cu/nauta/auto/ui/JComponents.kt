package cu.nauta.auto.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cu.nauta.auto.Indicator
import cu.nauta.auto.R
import kotlinx.coroutines.delay

/** Entrada escalonada: aparece con fundido y subida suave según su posición. */
fun Modifier.staggerIn(index: Int): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(70L * index)
        progress.animateTo(1f, tween(450, easing = LinearOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 40.dp.toPx()
    }
}

/** Tarjeta translúcida con borde cian, como las de JCell APN. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xCC111833))
            .border(BorderStroke(1.dp, JCyan.copy(alpha = 0.27f)), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Botón principal con degradado azul → morado; se encoge un poco al pulsar. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    iconRes: Int? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "escala")
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.4f }
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(JBlue, JPurple)))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        } else if (iconRes != null) {
            Icon(painterResource(iconRes), contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

/** Botón secundario con contorno cian. */
@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x11FFFFFF))
            .border(BorderStroke(1.dp, JCyan.copy(alpha = 0.53f)), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = JCyan, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun jFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = JCyan, unfocusedBorderColor = TextDim.copy(alpha = 0.5f),
    focusedLabelColor = JCyan, unfocusedLabelColor = TextDim, cursorColor = JCyan,
    focusedTextColor = TextMain, unfocusedTextColor = TextMain,
    errorBorderColor = StateErr, errorLabelColor = StateErr,
)

@Composable
fun jSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White, checkedTrackColor = JPurple,
    uncheckedThumbColor = TextDim, uncheckedTrackColor = Color(0x22FFFFFF),
)

/** Anillo de estado: gira mientras conecta y se cierra con el icono en los demás estados. */
@Composable
fun StatusRing(indicator: Indicator, color: Color, modifier: Modifier = Modifier) {
    val connecting = indicator == Indicator.CONNECTING
    val fill = remember { Animatable(0f) }
    LaunchedEffect(indicator) {
        if (connecting) fill.snapTo(0f) else { fill.snapTo(0f); fill.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
    }
    val spin by rememberInfiniteTransition(label = "giro").animateFloat(
        0f, 360f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "angulo",
    )
    val pulse by rememberInfiniteTransition(label = "pulso").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)), label = "p",
    )
    Box(
        modifier.size(180.dp).drawBehind {
            val w = 10.dp.toPx()
            val inset = w * 1.6f
            val tl = Offset(inset, inset)
            val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
            drawArc(Color.White.copy(alpha = 0.13f), 0f, 360f, false, tl, sz, style = Stroke(w))
            if (connecting) {
                val sweep = Brush.sweepGradient(
                    0f to Color.Transparent, 0.55f to JPurple, 0.75f to JCyan, 1f to Color.Transparent,
                    center = center,
                )
                rotate(spin, center) {
                    drawArc(sweep, 0f, 270f, false, tl, sz, style = Stroke(w * 2.2f, cap = StrokeCap.Round), alpha = 0.25f)
                    drawArc(sweep, 0f, 270f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                }
            } else {
                if (indicator == Indicator.CONNECTED) {
                    // halo que late solo con conexión
                    drawArc(color.copy(alpha = 0.35f * (1f - pulse)), 0f, 360f, false,
                        tl - Offset(w * pulse, w * pulse), Size(sz.width + 2 * w * pulse, sz.height + 2 * w * pulse), style = Stroke(w))
                }
                drawArc(color.copy(alpha = 0.25f), -90f, 360f * fill.value, false, tl, sz, style = Stroke(w * 2.2f, cap = StrokeCap.Round))
                drawArc(color, -90f, 360f * fill.value, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(
                when (indicator) {
                    Indicator.CONNECTED, Indicator.CONNECTING -> R.drawable.ic_wifi
                    Indicator.DISCONNECTED -> R.drawable.ic_wifi_off
                    Indicator.ERROR -> R.drawable.ic_warning
                },
            ),
            contentDescription = null, // el texto de estado ya lo describe
            tint = color,
            modifier = Modifier.size(56.dp),
        )
    }
}

/** Opción seleccionable en forma de pastilla. */
@Composable
fun JChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) Brush.horizontalGradient(listOf(JBlue, JPurple)) else Brush.horizontalGradient(listOf(Color(0x11FFFFFF), Color(0x11FFFFFF))))
            .border(BorderStroke(1.dp, if (selected) Color.Transparent else JCyan.copy(alpha = 0.4f)), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (selected) Color.White else JCyan, style = MaterialTheme.typography.labelMedium) }
}
