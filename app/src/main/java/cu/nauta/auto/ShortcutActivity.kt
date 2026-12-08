package cu.nauta.auto

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/** Sin pantalla: ejecuta el atajo del icono (Conectar o Desconectar) y se cierra. */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent?.action
        QuickActions.run(this, action)
        val text = when (action) {
            QuickActions.ACTION_CONNECT -> "Conectando…"
            QuickActions.ACTION_DISCONNECT -> "Desconectando…"
            else -> null
        }
        if (text != null) Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
        finish()
    }
}
