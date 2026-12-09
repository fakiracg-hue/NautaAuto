package cu.jcell.apn

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityOptionsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
    private var shizukuListener: AutoCloseable? = null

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

        b.btnShizuku.setOnClickListener {
            when (vm.state.value.shizuku) {
                ShizukuManager.State.NOT_INSTALLED -> showShizukuDialog()
                ShizukuManager.State.NOT_RUNNING -> openShizuku()
                ShizukuManager.State.NO_PERMISSION -> vm.requestShizukuPermission()
                ShizukuManager.State.READY -> vm.configureWithShizuku()
                ShizukuManager.State.UNSUPPORTED -> Unit
            }
        }
        shizukuListener = ShizukuManager.register { runOnUiThread { vm.refreshShizuku() } }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect(::render) }
        }
        vm.start()
    }

    override fun onResume() {
        super.onResume()
        if (::b.isInitialized) vm.refreshShizuku()
        // Al volver de la guía, comprobar si el APN ya existe
        if (resumedOnce && ::b.isInitialized) {
            when (vm.state.value.phase) {
                Phase.NEEDS_GUIDE, Phase.UNREADABLE, Phase.FAILED, Phase.ABSENT -> vm.recheck()
                else -> Unit
            }
        }
        resumedOnce = true
    }

    override fun onDestroy() {
        shizukuListener?.close()
        super.onDestroy()
    }

    private fun openShizuku() {
        val intent = packageManager.getLaunchIntentForPackage(ShizukuManager.PACKAGE)
        if (intent != null) startActivity(intent) else showShizukuDialog()
    }

    private fun open(url: String): Boolean = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (e: Exception) {
        false
    }

    private fun showShizukuDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.shizuku_dialog_title)
            .setMessage(R.string.shizuku_dialog_msg)
            .setPositiveButton(R.string.shizuku_play) { _, _ ->
                if (!open(ShizukuManager.MARKET_URL)) open(ShizukuManager.PLAY_URL)
            }
            .setNeutralButton(R.string.shizuku_apk) { _, _ -> open(ShizukuManager.APK_URL) }
            .setNegativeButton(R.string.shizuku_cancel, null)
            .show()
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

        // Tarjeta Shizuku
        val sz = s.shizuku
        b.cardShizuku.visibility = if (sz == ShizukuManager.State.UNSUPPORTED) View.GONE else View.VISIBLE
        val note = if (s.shizukuNote.isNotEmpty()) "\n" + s.shizukuNote else ""
        b.tvShizukuDetail.text = getString(
            when (sz) {
                ShizukuManager.State.UNSUPPORTED -> R.string.shizuku_unsupported
                ShizukuManager.State.NOT_INSTALLED -> R.string.shizuku_not_installed
                ShizukuManager.State.NOT_RUNNING -> R.string.shizuku_not_running
                ShizukuManager.State.NO_PERMISSION -> R.string.shizuku_no_permission
                ShizukuManager.State.READY -> R.string.shizuku_ready
            },
        ) + note
        b.btnShizuku.setText(
            when (sz) {
                ShizukuManager.State.NOT_INSTALLED, ShizukuManager.State.UNSUPPORTED -> R.string.btn_shizuku_install
                ShizukuManager.State.NOT_RUNNING -> R.string.btn_shizuku_open
                ShizukuManager.State.NO_PERMISSION -> R.string.btn_shizuku_grant
                ShizukuManager.State.READY -> R.string.btn_shizuku_auto
            },
        )
        val shizukuBusy = s.phase == Phase.CHECKING || s.phase == Phase.CONFIGURING
        b.btnShizuku.isEnabled = !shizukuBusy
        b.btnShizuku.alpha = if (shizukuBusy) 0.5f else 1f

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
