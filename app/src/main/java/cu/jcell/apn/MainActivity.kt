package cu.jcell.apn

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.transition.TransitionManager
import cu.jcell.apn.databinding.ActivityMainBinding
import cu.jcell.apn.ui.Anim
import cu.jcell.apn.ui.StatusRingView.Mode
import kotlinx.coroutines.launch

/** Pantalla principal: muestra el estado del APN NAUTA y las acciones posibles. */
class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private val vm: MainViewModel by viewModels()
    private var resumedOnce = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Activation.isActivated(this)) {
            startActivity(Intent(this, ActivationActivity::class.java))
            finish()
            return
        }
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        Anim.staggerIn(b.content)

        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
        b.tvVersion.text = getString(R.string.version_format, version, Platform.NAME)

        b.btnPrimary.setOnClickListener {
            when (vm.state.value.phase) {
                Phase.PRESENT, Phase.SUCCESS -> vm.recheck()
                else -> vm.configure()
            }
        }
        b.btnGuide.setOnClickListener {
            val options = ActivityOptionsCompat.makeCustomAnimation(this, R.anim.slide_in_right, R.anim.fade_out)
            startActivity(Intent(this, GuideActivity::class.java), options.toBundle())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect(::render) }
        }
        vm.start()
    }

    override fun onResume() {
        super.onResume()
        // Al volver de la guía, comprobar si el APN ya existe
        if (resumedOnce && ::b.isInitialized) {
            when (vm.state.value.phase) {
                Phase.NEEDS_GUIDE, Phase.UNREADABLE, Phase.FAILED, Phase.ABSENT -> vm.recheck()
                else -> Unit
            }
        }
        resumedOnce = true
    }

    private fun render(s: UiState) {
        TransitionManager.beginDelayedTransition(b.content)

        val mode: Mode
        val statusRes: Int
        val detail: String
        when (s.phase) {
            Phase.CHECKING -> { mode = Mode.LOADING; statusRes = R.string.status_checking; detail = getString(R.string.detail_checking) }
            Phase.PRESENT -> {
                mode = Mode.OK; statusRes = R.string.status_present
                detail = getString(if (s.preferred == false) R.string.detail_present_nopref else R.string.detail_present_pref)
            }
            Phase.ABSENT -> { mode = Mode.WARN; statusRes = R.string.status_absent; detail = getString(R.string.detail_absent) }
            Phase.CONFIGURING -> { mode = Mode.LOADING; statusRes = R.string.status_configuring; detail = getString(R.string.detail_configuring) }
            Phase.SUCCESS -> { mode = Mode.OK; statusRes = R.string.status_success; detail = getString(R.string.detail_success) }
            Phase.NEEDS_GUIDE -> { mode = Mode.WARN; statusRes = R.string.status_guide; detail = getString(R.string.detail_guide) }
            Phase.UNREADABLE -> { mode = Mode.WARN; statusRes = R.string.status_unreadable; detail = getString(R.string.detail_unreadable, s.detail) }
            Phase.FAILED -> { mode = Mode.ERROR; statusRes = R.string.status_failed; detail = s.detail }
        }
        b.ring.setMode(mode)
        b.ring.contentDescription = getString(statusRes)
        b.tvStatus.setTextColor(
            ContextCompat.getColor(
                this,
                when (mode) {
                    Mode.LOADING -> R.color.cyan
                    Mode.OK -> R.color.ok
                    Mode.WARN -> R.color.warn
                    Mode.ERROR -> R.color.err
                },
            ),
        )
        Anim.fadeText(b.tvStatus, getString(statusRes))
        Anim.fadeText(b.tvDetail, detail)

        // Información de la SIM
        val sim = s.sim
        if (sim == null) {
            b.tvSim.visibility = View.GONE
        } else {
            b.tvSim.visibility = View.VISIBLE
            b.tvSim.text = when {
                !sim.present -> getString(R.string.sim_none)
                !sim.isEtecsa -> getString(R.string.sim_not_etecsa)
                else -> getString(R.string.sim_format, sim.name.ifEmpty { "ETECSA" }, sim.operator)
            }
        }

        // Botones
        val busy = s.phase == Phase.CHECKING || s.phase == Phase.CONFIGURING
        b.btnPrimary.visibility = if (busy) View.GONE else View.VISIBLE
        b.btnPrimary.setText(
            if (s.phase == Phase.PRESENT || s.phase == Phase.SUCCESS) R.string.btn_recheck else R.string.btn_retry,
        )
        b.btnGuide.visibility = when (s.phase) {
            Phase.NEEDS_GUIDE, Phase.UNREADABLE, Phase.FAILED, Phase.ABSENT -> View.VISIBLE
            else -> View.GONE
        }
    }
}
