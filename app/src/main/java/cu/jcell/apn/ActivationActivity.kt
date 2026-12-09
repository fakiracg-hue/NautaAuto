package cu.jcell.apn

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import androidx.core.widget.doAfterTextChanged
import cu.jcell.apn.databinding.ActivityActivationBinding
import cu.jcell.apn.ui.Anim

/** Pantalla de bloqueo: sin el código correcto no se pasa a la app. */
class ActivationActivity : AppCompatActivity() {
    private lateinit var b: ActivityActivationBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Activation.isActivated(this)) {
            openMain()
            return
        }
        b = ActivityActivationBinding.inflate(layoutInflater)
        setContentView(b.root)
        Anim.staggerIn(b.content)

        val deviceId = Activation.deviceId(this)
        b.tvDeviceId.text = deviceId
        b.btnCopyId.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("ID", deviceId))
            android.widget.Toast.makeText(this, R.string.activation_id_copied, android.widget.Toast.LENGTH_SHORT).show()
        }
        b.etCode.doAfterTextChanged { b.tilCode.error = null }
        b.etCode.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        b.btnActivate.setOnClickListener { submit() }
    }

    private fun submit() {
        val code = b.etCode.text?.toString().orEmpty()
        if (Activation.isValid(code, Activation.deviceId(this))) {
            Activation.save(this, code)
            openMain()
        } else {
            b.tilCode.error = getString(R.string.activation_wrong)
            Anim.shake(b.tilCode)
        }
    }

    private fun openMain() {
        val options = ActivityOptionsCompat.makeCustomAnimation(this, R.anim.slide_in_right, R.anim.fade_out)
        startActivity(Intent(this, MainActivity::class.java), options.toBundle())
        finish()
    }
}
