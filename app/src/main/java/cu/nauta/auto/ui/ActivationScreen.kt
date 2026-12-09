package cu.nauta.auto.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cu.nauta.auto.R

/** Pantalla de activación: la app no funciona hasta introducir la clave correcta. */
@Composable
fun ActivationScreen(deviceId: String, error: Boolean, onSubmit: (String) -> Unit) {
    val context = LocalContext.current
    var key by rememberSaveable { mutableStateOf("") }
    // sacudida horizontal cuando la clave es incorrecta
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error) {
            for (x in listOf(-24f, 24f, -16f, 16f, -8f, 8f, 0f)) shake.animateTo(x, tween(60))
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Image(
            painterResource(R.drawable.logo_mark), contentDescription = "JCell",
            modifier = Modifier.size(150.dp).staggerIn(0),
        )
        Text("NautaAuto", style = MaterialTheme.typography.headlineMedium, color = TextMain, modifier = Modifier.staggerIn(1))
        Text("ACTIVACIÓN", style = MaterialTheme.typography.labelLarge, color = JCyan, modifier = Modifier.staggerIn(2))
        Spacer(Modifier.height(24.dp))
        Text(
            "Envíe este ID de dispositivo a JCell para recibir su código de activación.",
            color = TextDim, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(3),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            deviceId, style = MaterialTheme.typography.headlineSmall, color = JCyan,
            modifier = Modifier.staggerIn(3),
        )
        TextButton(
            {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("ID", deviceId))
                android.widget.Toast.makeText(context, "ID copiado", android.widget.Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.staggerIn(3),
        ) { Text("Copiar ID", color = TextDim) }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            key, { key = it },
            label = { Text("Código de activación") },
            singleLine = true,
            isError = error,
            supportingText = { if (error) Text("Código incorrecto para este dispositivo") },
            colors = jFieldColors(),
            modifier = Modifier.fillMaxWidth().staggerIn(4).graphicsShake(shake.value),
        )
        Spacer(Modifier.height(8.dp))
        GradientButton("Activar", { onSubmit(key) }, Modifier.staggerIn(5), enabled = key.isNotBlank())
        Spacer(Modifier.height(48.dp))
        Text(
            "Desarrollada y distribuida por JCell Taller de Telefonía Móvil.\nCreador: Adiel Chirolde García.",
            color = TextDim, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun Modifier.graphicsShake(x: Float): Modifier = this.then(Modifier.offset(x = x.dp))
