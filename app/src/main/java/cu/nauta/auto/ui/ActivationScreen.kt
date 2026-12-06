package cu.nauta.auto.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Pantalla de activación: la app no funciona hasta introducir la clave correcta. */
@Composable
fun ActivationScreen(error: Boolean, onSubmit: (String) -> Unit) {
    var key by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("NautaAuto", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Introduzca la clave de activación", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            key, { key = it },
            label = { Text("Clave de activación") },
            singleLine = true,
            isError = error,
            supportingText = { if (error) Text("Clave incorrecta") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onSubmit(key) }, enabled = key.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text("Activar")
        }
    }
}
