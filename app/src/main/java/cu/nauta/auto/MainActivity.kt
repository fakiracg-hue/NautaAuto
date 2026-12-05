package cu.nauta.auto

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Surface(Modifier.fillMaxSize()) { NautaScreen(viewModel) } }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}

@Composable
fun NautaScreen(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(!state.hasCredentials) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    state.candidatePin?.let { pin ->
        AlertDialog(
            onDismissRequest = { vm.answerPin(false) },
            title = { Text("¿Confiar en este certificado?") },
            text = { Text("Compare esta huella SHA-256 con la que muestra su navegador en el portal:\n\n$pin") },
            confirmButton = { TextButton(onClick = { vm.answerPin(true) }) { Text("Confiar") } },
            dismissButton = { TextButton(onClick = { vm.answerPin(false) }) { Text("Cancelar") } },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Nauta Auto", style = MaterialTheme.typography.headlineMedium) }
        item { StatusCard(state) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = vm::connect,
                    enabled = state.hasCredentials && state.indicator != Indicator.CONNECTING,
                ) { Text("Conectar ahora") }
                OutlinedButton(onClick = vm::disconnect) { Text("Desconectar") }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Conectar automáticamente", Modifier.weight(1f))
                Switch(checked = state.autoLogin, onCheckedChange = vm::setAutoLogin)
            }
        }
        item {
            TextButton(onClick = { editing = !editing }) {
                Text(if (editing) "Ocultar ajustes" else "Ajustes de la cuenta")
            }
        }
        if (editing) item { Settings(state, vm) { editing = false } }
        item { Text("Registro de eventos", style = MaterialTheme.typography.titleMedium) }
        items(state.log) { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun StatusCard(state: UiState) {
    val color = when (state.indicator) {
        Indicator.CONNECTED -> Color(0xFF2E7D32)
        Indicator.CONNECTING -> Color(0xFFEF6C00)
        Indicator.ERROR -> MaterialTheme.colorScheme.error
        Indicator.DISCONNECTED -> MaterialTheme.colorScheme.outline
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("● ${state.indicator.label}", color = color, style = MaterialTheme.typography.titleLarge)
            if (state.detail.isNotEmpty()) Text(state.detail)
            OutlinedTextField(
                value = state.timeLeft,
                onValueChange = {},
                readOnly = true,
                label = { Text("Tiempo restante (última consulta)") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Settings(state: UiState, vm: MainViewModel, onSaved: () -> Unit) {
    var user by rememberSaveable { mutableStateOf(state.savedUser) }
    // remember (no saveable): la contraseña no se escribe en el estado guardado
    var password by remember { mutableStateOf("") }
    var keep by rememberSaveable { mutableStateOf(true) }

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
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(keep, { keep = it })
            Text("Guardar credenciales cifradas")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                vm.save(user, password, keep)
                if (password.isNotEmpty()) { password = ""; onSaved() }
            }) { Text("Guardar") }
            TextButton(onClick = { vm.forget(); user = ""; password = "" }) { Text("Borrar") }
        }
        Text(
            "Certificado fijado: " + (state.pin?.let { it.take(16) + "…" } ?: "ninguno (solo los del sistema)"),
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = { vm.fetchPin() }) { Text("Leer certificado del portal") }
    }
}
