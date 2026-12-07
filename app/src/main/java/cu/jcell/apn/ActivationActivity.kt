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

        b.etCode.doAfterTextChanged { b.tilCode.error = null }
        b.etCode.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        b.btnActivate.setOnClickListener { submit() }
    }

    private fun submit() {
        if (Activation.isValid(b.etCode.text?.toString().orEmpty())) {
            Activation.markActivated(this)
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
