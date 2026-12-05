package cu.nauta.auto.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cu.nauta.auto.Indicator
import cu.nauta.auto.R
import cu.nauta.auto.UiState

/** Tarjeta central: icono animado, estado, detalle y tiempo restante. */
@Composable
fun ConnectionStatusCard(state: UiState, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        when (state.indicator) {
            Indicator.CONNECTED -> MaterialTheme.colorScheme.secondary
            Indicator.CONNECTING -> MaterialTheme.colorScheme.tertiary
            Indicator.ERROR -> MaterialTheme.colorScheme.error
            Indicator.DISCONNECTED -> MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(400),
        label = "color",
    )
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusIcon(state.indicator, color)
            AnimatedContent(
                targetState = state.indicator,
                transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = 0.9f)) togetherWith fadeOut(tween(150)) },
                label = "estado",
            ) { Text(it.label, style = MaterialTheme.typography.headlineSmall, color = color) }
            if (state.detail.isNotEmpty()) {
                Text(state.detail, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Tiempo restante (última consulta)", style = MaterialTheme.typography.labelMedium)
                    Text(state.timeLeft, style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
    }
}

@Composable
private fun StatusIcon(indicator: Indicator, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        // Halo que late solo cuando hay conexión; la animación no existe en los demás estados
        if (indicator == Indicator.CONNECTED) Halo(color)
        Box(Modifier.size(96.dp).background(color.copy(alpha = 0.14f), CircleShape))
        if (indicator == Indicator.CONNECTING) {
            CircularProgressIndicator(Modifier.size(112.dp), color = color, strokeWidth = 5.dp)
        }
        AnimatedContent(targetState = indicator, label = "icono") { target ->
            Icon(
                painterResource(
                    when (target) {
                        Indicator.CONNECTED, Indicator.CONNECTING -> R.drawable.ic_wifi
                        Indicator.DISCONNECTED -> R.drawable.ic_wifi_off
                        Indicator.ERROR -> R.drawable.ic_warning
                    },
                ),
                contentDescription = null, // el texto de estado ya lo describe
                tint = color,
                modifier = Modifier.size(52.dp),
            )
        }
    }
}

@Composable
private fun Halo(color: androidx.compose.ui.graphics.Color) {
    val progress by rememberInfiniteTransition(label = "halo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)),
        label = "pulso",
    )
    Box(
        Modifier
            .size(96.dp)
            .graphicsLayer {
                scaleX = 1f + 0.35f * progress
                scaleY = scaleX
                alpha = 1f - progress
            }
            .background(color.copy(alpha = 0.3f), CircleShape),
    )
}
