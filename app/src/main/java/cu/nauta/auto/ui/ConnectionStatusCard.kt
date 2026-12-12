package cu.nauta.auto.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cu.nauta.auto.Indicator
import cu.nauta.auto.UiState

/** Zona central: anillo animado, estado, detalle y tiempo restante. */
@Composable
fun ConnectionStatusCard(state: UiState, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        when (state.indicator) {
            Indicator.CONNECTED -> StateOk
            Indicator.CONNECTING -> JCyan
            Indicator.ERROR -> StateErr
            Indicator.DISCONNECTED -> StateWarn
        },
        animationSpec = tween(400),
        label = "color",
    )
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusRing(state.indicator, color)
        AnimatedContent(
            targetState = state.indicator,
            transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = 0.9f)) togetherWith fadeOut(tween(150)) },
            label = "estado",
        ) { Text(it.label, style = MaterialTheme.typography.headlineSmall, color = color) }
        if (state.detail.isNotEmpty()) {
            Text(state.detail, textAlign = TextAlign.Center, color = TextDim, style = MaterialTheme.typography.bodyMedium)
        }
        GlassCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.isPlus) {
                    Text("Nauta Plus · tiempo restante", style = MaterialTheme.typography.labelMedium, color = TextDim)
                    Text(state.timeLeft, style = MaterialTheme.typography.headlineSmall, color = JCyan)
                    InfinityLoop(active = state.indicator == Indicator.CONNECTED, modifier = Modifier.padding(top = 6.dp))
                } else {
                    Text("Tiempo restante (última consulta)", style = MaterialTheme.typography.labelMedium, color = TextDim)
                    Text(state.timeLeft, style = MaterialTheme.typography.headlineMedium, color = JCyan)
                }
            }
        }
    }
}
