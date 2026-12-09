package cu.jcell.generador

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cu.jcell.generador.ui.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        setContent { NautaTheme { Root(store) } }
    }
}

private fun copy(context: Context, label: String, text: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
}

@Composable
private fun Root(store: Store) {
    var secret by remember { mutableStateOf(store.secret) }
    var changing by remember { mutableStateOf(false) }
    if (secret.isBlank() || changing) {
        SecretScreen(
            first = secret.isBlank(),
            onSave = { store.secret = it; secret = it; changing = false },
            onCancel = { changing = false },
        )
    } else {
        GeneratorScreen(store, secret, onChangeSecret = { changing = true })
    }
}

@Composable
private fun SecretScreen(first: Boolean, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Image(painterResource(R.drawable.logo_mark), null, Modifier.size(130.dp).staggerIn(0))
        Text("JCell Generador", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.staggerIn(1))
        Text("CLAVE MAESTRA", style = MaterialTheme.typography.labelLarge, color = JCyan, modifier = Modifier.staggerIn(2))
        Spacer(Modifier.height(20.dp))
        Text(
            "Escriba la clave maestra (el mismo valor del secreto ACTIVATION_SECRET de GitHub). " +
                "Se guarda cifrada en este teléfono y no viaja dentro de la app.",
            color = TextDim, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(3),
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            text, { text = it }, label = { Text("Clave maestra") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), colors = jFieldColors(),
            modifier = Modifier.fillMaxWidth().staggerIn(4),
        )
        Spacer(Modifier.height(12.dp))
        GradientButton("Guardar", { onSave(text.trim()) }, Modifier.staggerIn(5), enabled = text.isNotBlank())
        if (!first) {
            Spacer(Modifier.height(8.dp))
            OutlineButton("Cancelar", onCancel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GeneratorScreen(store: Store, secret: String, onChangeSecret: () -> Unit) {
    val context = LocalContext.current
    var app by remember { mutableStateOf(TargetApp.NAUTAAUTO) }
    var id by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var code by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(store.history) }
    val idOk = CodeGenerator.isValidId(id)
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.logo_mark), null, Modifier.size(90.dp).staggerIn(0))
        Text("JCell Generador", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.staggerIn(1))
        Text("CÓDIGOS DE ACTIVACIÓN", style = MaterialTheme.typography.labelLarge, color = JCyan, modifier = Modifier.staggerIn(2))
        Spacer(Modifier.height(20.dp))

        Row(Modifier.fillMaxWidth().staggerIn(3), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TargetApp.values().forEach { t ->
                FilterChip(
                    selected = app == t, onClick = { app = t; code = null },
                    label = { Text(t.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = JBlue, selectedLabelColor = TextMain, labelColor = TextDim,
                    ),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            client, { client = it }, label = { Text("Cliente (opcional)") }, singleLine = true,
            colors = jFieldColors(), modifier = Modifier.fillMaxWidth().staggerIn(4),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            id, { id = it; code = null }, label = { Text("ID de dispositivo del cliente") }, singleLine = true,
            isError = id.isNotBlank() && !idOk,
            supportingText = { if (id.isNotBlank() && !idOk) Text("Debe tener 8 caracteres (formato XXXX-XXXX)") },
            colors = jFieldColors(), modifier = Modifier.fillMaxWidth().staggerIn(5),
        )
        Spacer(Modifier.height(8.dp))
        GradientButton("Generar código", {
            val c = CodeGenerator.generate(secret, app, id)
            code = c
            val e = Entry(client.trim(), app.label, CodeGenerator.formatId(id), c, System.currentTimeMillis())
            history = (listOf(e) + history).take(100).also { store.history = it }
        }, Modifier.staggerIn(6), enabled = idOk)

        code?.let { c ->
            Spacer(Modifier.height(20.dp))
            GlassCard {
                Text("Código para ${app.label}", color = TextDim, style = MaterialTheme.typography.bodySmall)
                Text(c, style = MaterialTheme.typography.headlineMedium, color = JCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlineButton("Copiar", { copy(context, "Código", c) }, Modifier.weight(1f))
                    OutlineButton("Compartir", {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "Su código de activación de ${app.label}: $c")
                        context.startActivity(Intent.createChooser(send, "Enviar código"))
                    }, Modifier.weight(1f))
                }
            }
        }

        if (history.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text("Historial", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            history.forEach { e ->
                Spacer(Modifier.height(8.dp))
                GlassCard {
                    Text("${e.app} · ${e.client.ifBlank { "sin nombre" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("${e.deviceId}  →  ${e.code}", color = JCyan)
                    Text(fmt.format(Date(e.time)), color = TextDim, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton({ copy(context, "Código", e.code) }) { Text("Copiar", color = TextDim) }
                        TextButton({ history = history - e; store.history = history }) { Text("Borrar", color = StateErr) }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onChangeSecret) { Text("Cambiar clave maestra", color = TextDim) }
        Text(
            "Desarrollada y distribuida por JCell Taller de Telefonía Móvil.\nCreador: Adiel Chirolde García.",
            color = TextDim, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
        )
    }
}
