package cu.jcell.apn

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import cu.jcell.apn.databinding.ActivityGuideBinding
import cu.jcell.apn.databinding.ItemParamBinding
import cu.jcell.apn.ui.Anim

/** Asistente manual: abre los ajustes de APN y permite copiar cada valor. */
class GuideActivity : AppCompatActivity() {
    private lateinit var b: ActivityGuideBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityGuideBinding.inflate(layoutInflater)
        setContentView(b.root)

        for (p in ApnConfig.params) {
            val row = ItemParamBinding.inflate(layoutInflater, b.llParams, false)
            row.tvLabel.text = p.label
            row.tvValue.text = p.value
            row.tvValue.alpha = if (p.copiable) 1f else 0.55f
            if (p.copiable) row.btnCopy.setOnClickListener { copy(p) } else row.btnCopy.visibility = View.GONE
            b.llParams.addView(row.root)
        }
        b.btnOpen.setOnClickListener { openApnSettings() }
        b.btnBack.setOnClickListener { finish() }
        Anim.staggerIn(b.content)
    }

    private fun copy(p: ApnParam) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(p.label, p.value))
        Toast.makeText(this, getString(R.string.copied, p.value), Toast.LENGTH_SHORT).show()
    }

    /** Intenta la pantalla de APN; si el fabricante no la expone, abre ajustes de red o los generales. */
    private fun openApnSettings() {
        val attempts = listOf(
            Intent(Settings.ACTION_APN_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in attempts) {
            try {
                startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                // probar la siguiente
            } catch (e: SecurityException) {
                // probar la siguiente
            }
        }
    }
}
