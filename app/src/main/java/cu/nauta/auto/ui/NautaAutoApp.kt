package cu.nauta.auto.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cu.nauta.auto.BuildConfig
import cu.nauta.auto.Changelog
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
        containerColor = Color.Transparent,
        contentColor = TextMain,
        bottomBar = { ConnectBar(state, onConnect = vm::connect, onDisconnect = vm::disconnect) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        ) {
            item { Header(state, Modifier.staggerIn(0)) }
            item { ConnectionStatusCard(state, Modifier.staggerIn(1)) }
            item {
                GlassCard(Modifier.staggerIn(2)) {
                    Text("Reconexión automática siempre activa", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "La app vigila la conexión y vuelve a conectar sola. La sesión abierta consume tiempo.",
                        style = MaterialTheme.typography.bodySmall, color = TextDim,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Avisos de voz", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Notificación y voz al perder o recuperar la conexión",
                                style = MaterialTheme.typography.bodySmall, color = TextDim,
                            )
                        }
                        Switch(checked = state.voice, onCheckedChange = vm::setVoice, colors = jSwitchColors())
                    }
                    WarnDropdown(state.warnMinutes, vm::setWarnMinutes)
                    Text(
                        "Avisa con notificación y voz, una sola vez por sesión.",
                        style = MaterialTheme.typography.bodySmall, color = TextDim,
                    )
                    TextButton(
                        onClick = { editing = !editing },
                        colors = ButtonDefaults.textButtonColors(contentColor = JCyan),
                    ) { Text(if (editing) "Ocultar ajustes" else "Ajustes de la cuenta") }
                    AnimatedVisibility(editing) { AccountSettings(state, vm) { editing = false } }
                }
            }
            item { EventLog(state.log, Modifier.staggerIn(3)) }
            item { ChangelogCard(Modifier.staggerIn(4)) }
            item { AboutCard(Modifier.staggerIn(5)) }
        }
    }
}

/** Lista desplegable para elegir cuándo avisar de que queda poco tiempo. */
@Composable
private fun WarnDropdown(minutes: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    fun label(m: Int) = if (m == 0) "Sin aviso" else "$m minutos"
    Box {
        OutlinedTextField(
            value = label(minutes), onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text("Avisar cuando quede poco tiempo") },
            trailingIcon = { Text("▾", color = JCyan, modifier = Modifier.padding(end = 12.dp)) },
            colors = jFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        // capa transparente: un toque en cualquier parte del campo abre la lista
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(0, 5, 10, 15, 30).forEach { m ->
                DropdownMenuItem(
                    text = { Text(label(m), color = if (m == minutes) JCyan else TextMain) },
                    onClick = { onSelect(m); open = false },
                )
            }
        }
    }
}

/** Encabezado: logo de JCell y cuenta guardada. */
@Composable
private fun Header(state: UiState, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.logo_mark),
            contentDescription = "Logo de JCell Taller de Celulares",
            modifier = Modifier.size(72.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("NautaAuto", style = MaterialTheme.typography.headlineMedium, color = TextMain)
                Text(
                    "  v${BuildConfig.VERSION_NAME.substringBefore('-')} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelMedium, color = TextDim,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                state.savedUser.ifEmpty { "Configure su cuenta Nauta" },
                style = MaterialTheme.typography.bodyMedium, color = JCyan,
            )
        }
    }
}

/** Botón principal fijo abajo. */
@Composable
private fun ConnectBar(state: UiState, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val connecting = state.indicator == Indicator.CONNECTING
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, BgDeep)))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GradientButton(
            text = if (connecting) "Conectando…" else "Conectar ahora",
            onClick = onConnect,
            enabled = state.hasCredentials && !connecting,
            loading = connecting,
            iconRes = R.drawable.ic_bolt,
        )
        TextButton(onClick = onDisconnect, colors = ButtonDefaults.textButtonColors(contentColor = JCyan)) {
            Text("Desconectar")
        }
    }
}

@Composable
private fun AccountSettings(state: UiState, vm: MainViewModel, onSaved: () -> Unit) {
    var user by rememberSaveable { mutableStateOf(state.savedUser) }
    // remember (no saveable): la contraseña no se escribe en el estado guardado
    var password by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.accounts.isNotEmpty()) {
            Text("Cuentas guardadas", style = MaterialTheme.typography.titleMedium)
            state.accounts.forEach { name ->
                val active = name == state.savedUser
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name, Modifier.weight(1f), maxLines = 1,
                        color = if (active) JCyan else TextMain, style = MaterialTheme.typography.bodyMedium,
                    )
                    if (active) Text("En uso", color = StateOk, style = MaterialTheme.typography.bodySmall)
                    else TextButton(
                        onClick = { vm.selectAccount(name) },
                        colors = ButtonDefaults.textButtonColors(contentColor = JCyan),
                    ) { Text("Usar") }
                    TextButton(
                        onClick = { vm.removeAccount(name) },
                        colors = ButtonDefaults.textButtonColors(contentColor = StateErr),
                    ) { Text("Quitar") }
                }
            }
            Text(
                "Si una cuenta se queda sin tiempo o saldo, la app pasa sola a la siguiente.",
                style = MaterialTheme.typography.bodySmall, color = TextDim,
            )
        }
        Text(
            if (state.accounts.isEmpty()) "Cuenta Nauta" else "Agregar o actualizar una cuenta",
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            user, { user = it },
            label = { Text("Usuario Nauta") },
            placeholder = { Text("usuario@nauta.com.cu o usuario@nautaplus") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            colors = jFieldColors(),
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
            colors = jFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(170.dp)) {
                GradientButton("Guardar cuenta", {
                    vm.save(user, password)
                    if (password.isNotEmpty() || state.hasCredentials) { password = ""; onSaved() }
                })
            }
            TextButton(
                onClick = { vm.forget(); user = ""; password = "" },
                colors = ButtonDefaults.textButtonColors(contentColor = StateErr),
            ) { Text("Borrar todas") }
        }
        Text(
            "Certificado del portal: " + (state.pin?.let { "obtenido automáticamente (${it.take(16)}…)" }
                ?: "se obtiene solo al ver el portal"),
            style = MaterialTheme.typography.bodySmall, color = TextDim,
        )
    }
}

@Composable
private fun EventLog(log: List<String>, modifier: Modifier = Modifier) {
    // Contraído de forma predeterminada
    var expanded by rememberSaveable { mutableStateOf(false) }
    GlassCard(modifier) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Registro de eventos (${log.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(if (expanded) "▴" else "▾", color = JCyan)
        }
        AnimatedVisibility(expanded) {
            Column {
                if (log.isEmpty()) Text("Sin eventos todavía", style = MaterialTheme.typography.bodySmall, color = TextDim)
                log.take(30).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = TextDim) }
            }
        }
    }
}

/** Historial de cambios por versión; contraído de forma predeterminada. */
@Composable
private fun ChangelogCard(modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    GlassCard(modifier) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Historial de cambios", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(if (expanded) "▴" else "▾", color = JCyan)
        }
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Changelog.releases.forEach { release ->
                    Column {
                        Text("Versión ${release.version}", style = MaterialTheme.typography.titleSmall, color = JCyan)
                        release.changes.forEach {
                            Text("•  $it", style = MaterialTheme.typography.bodySmall, color = TextDim)
                        }
                    }
                }
            }
        }
    }
}

/** Créditos de la aplicación. */
@Composable
private fun AboutCard(modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.logo_full),
                contentDescription = "JCell Taller de Celulares",
                modifier = Modifier.size(140.dp),
            )
            Text(
                "Desarrollada y distribuida por JCell Taller de Telefonía Móvil.",
                style = MaterialTheme.typography.bodyMedium, color = TextDim, textAlign = TextAlign.Center,
            )
            Text(
                "Creador: Adiel Chirolde García.",
                style = MaterialTheme.typography.titleMedium, color = TextMain, textAlign = TextAlign.Center,
            )
            Text(
                "Versión ${BuildConfig.VERSION_NAME.substringBefore('-')} · compilación ${BuildConfig.VERSION_CODE}",
                style = MaterialTheme.typography.bodySmall, color = JCyan, textAlign = TextAlign.Center,
            )
        }
    }
}
