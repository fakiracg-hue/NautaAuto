package cu.nauta.auto.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cu.nauta.auto.Indicator
import cu.nauta.auto.MainViewModel
import cu.nauta.auto.R
import cu.nauta.auto.UiState

@Composable
fun NautaAutoApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(!state.hasCredentials) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        bottomBar = { ConnectBar(state, onConnect = vm::connect, onDisconnect = vm::disconnect) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item { Header(state) }
            item { ConnectionStatusCard(state, Modifier.padding(horizontal = 16.dp)) }
            item {
                SectionCard {
                    Text(
                        "Reconexión automática siempre activa",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "La app vigila la conexión y vuelve a conectar sola. La sesión abierta consume tiempo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Avisos de voz", style = MaterialTheme.typography.titleMedium)
                            Text("Notificación y voz al perder o recuperar la conexión", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = state.voice, onCheckedChange = vm::setVoice)
                    }
                    TextButton(onClick = { editing = !editing }) {
                        Text(if (editing) "Ocultar ajustes" else "Ajustes de la cuenta")
                    }
                    AnimatedVisibility(editing) { AccountSettings(state, vm) { editing = false } }
                }
            }
            item { EventLog(state.log) }
            item { AboutCard() }
        }
    }
}

/** Encabezado con degradado y el logo de JCell sobre una insignia blanca. */
@Composable
private fun Header(state: UiState) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(Color(0xFF2563EB), BrandPurple)),
                RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp),
            )
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.size(72.dp)) {
                Image(
                    painterResource(R.drawable.logo_mark),
                    contentDescription = "Logo de JCell Taller de Celulares",
                    modifier = Modifier.padding(6.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("NautaAuto", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    state.savedUser.ifEmpty { "Configure su cuenta Nauta" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Botón principal fijo abajo, con elevación y escala animadas al pulsar. */
@Composable
private fun ConnectBar(state: UiState, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val elevation by animateDpAsState(if (pressed) 2.dp else 8.dp, label = "elevacion")
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "escala")
    val connecting = state.indicator == Indicator.CONNECTING

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val enabled = state.hasCredentials && !connecting
        Button(
            onClick = onConnect,
            enabled = enabled,
            interactionSource = interaction,
            shape = RoundedCornerShape(20.dp),
            elevation = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    shadowElevation = if (enabled) elevation.toPx() else 0f
                    shape = RoundedCornerShape(20.dp)
                },
        ) {
            if (connecting) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(painterResource(R.drawable.ic_bolt), contentDescription = null)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (connecting) "Conectando…" else "Conectar ahora")
        }
        TextButton(onClick = onDisconnect) { Text("Desconectar (pausa de 10 min)") }
    }
}

@Composable
private fun AccountSettings(state: UiState, vm: MainViewModel, onSaved: () -> Unit) {
    var user by rememberSaveable { mutableStateOf(state.savedUser) }
    // remember (no saveable): la contraseña no se escribe en el estado guardado
    var password by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            user, { user = it },
            label = { Text("Usuario Nauta") },
            placeholder = { Text("usuario@nauta.com.cu") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            password, { password = it },
            label = { Text("Contraseña") },
            supportingText = {
                if (state.hasCredentials) Text("Ya hay una guardada; déjela en blanco para conservarla")
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                vm.save(user, password)
                if (password.isNotEmpty() || state.hasCredentials) { password = ""; onSaved() }
            }) { Text("Guardar") }
            TextButton(onClick = { vm.forget(); user = ""; password = "" }) { Text("Borrar") }
        }
        Text(
            "Certificado del portal: " + (state.pin?.let { "obtenido automáticamente (${it.take(16)}…)" }
                ?: "se obtiene solo al ver el portal"),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun EventLog(log: List<String>) {
    SectionCard {
        Text("Registro de eventos", style = MaterialTheme.typography.titleMedium)
        if (log.isEmpty()) Text("Sin eventos todavía", style = MaterialTheme.typography.bodySmall)
        log.take(30).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Créditos de la aplicación. */
@Composable
private fun AboutCard() {
    SectionCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.logo_full),
                contentDescription = "JCell Taller de Celulares",
                modifier = Modifier.size(140.dp),
            )
            Text(
                "Aplicación desarrollada y distribuida por JCell Taller de Telefonía Móvil",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                "Creador: Adiel Chirolde García",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}
