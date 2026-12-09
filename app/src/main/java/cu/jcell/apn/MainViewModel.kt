package cu.jcell.apn

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { CHECKING, PRESENT, ABSENT, UNREADABLE, CONFIGURING, SUCCESS, NEEDS_GUIDE, FAILED }

data class UiState(
    val phase: Phase = Phase.CHECKING,
    val detail: String = "",
    val sim: SimInfo? = null,
    val root: Boolean? = null,
    val preferred: Boolean? = null,
    val shizuku: ShizukuManager.State = ShizukuManager.State.NOT_INSTALLED,
    val shizukuNote: String = "",
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val _state = MutableStateFlow(UiState())
    val state = _state.asStateFlow()
    private var started = false

    /** Al abrir: verifica y, si falta el APN, intenta crearlo. */
    fun start() {
        if (started) return
        started = true
        refreshShizuku()
        viewModelScope.launch {
            check()
            if (_state.value.phase == Phase.ABSENT) configure()
        }
    }

    // ---- Shizuku ----

    fun refreshShizuku() {
        _state.update { it.copy(shizuku = ShizukuManager.state(app), shizukuNote = "") }
    }

    fun requestShizukuPermission() {
        if (!ShizukuManager.requestPermission()) {
            _state.update {
                it.copy(shizukuNote = "Autoriza a JCell APN desde la app Shizuku › Aplicaciones autorizadas.")
            }
        }
    }

    /** "Creación Automática": inserta el APN con los permisos de Shizuku, sin root y sin teclear nada. */
    fun configureWithShizuku() {
        viewModelScope.launch {
            if (ShizukuManager.state(app) != ShizukuManager.State.READY) {
                refreshShizuku()
                return@launch
            }
            _state.update { it.copy(phase = Phase.CONFIGURING, detail = "", shizukuNote = "") }
            when (val outcome = ApnInstaller.install { ShizukuManager.exec(app, it) }) {
                is ApnInstaller.Outcome.Failed -> _state.update {
                    it.copy(phase = Phase.FAILED, detail = outcome.reason + ". Usa la configuración manual.")
                }
                is ApnInstaller.Outcome.Done -> {
                    delay(500)
                    val result = ShizukuManager.exec(app, ApnConfig.QUERY_COMMAND)
                    val verified = result != null && ApnParser.parse(result.out).isNotEmpty()
                    _state.update {
                        if (verified) it.copy(phase = Phase.SUCCESS)
                        else it.copy(phase = Phase.FAILED, detail = "El comando terminó pero el APN no aparece. Usa la configuración manual.")
                    }
                }
            }
        }
    }

    fun recheck() {
        viewModelScope.launch { check() }
    }

    private suspend fun check() {
        _state.update { it.copy(phase = Phase.CHECKING, detail = "") }
        delay(700) // deja ver la animación de comprobación
        val sim = Platform.simInfo(app)
        when (val result = ApnReader.read(app)) {
            is ReadResult.Ok -> {
                val found = result.entries.firstOrNull()
                _state.update {
                    it.copy(
                        phase = if (found != null) Phase.PRESENT else Phase.ABSENT,
                        sim = sim,
                        preferred = found?.let { e -> e.id == result.preferredId },
                        detail = "",
                    )
                }
            }
            is ReadResult.Unreadable -> {
                // La app no puede leer los APN; con Shizuku se consulta con la identidad de shell
                val viaShizuku = if (ShizukuManager.state(app) == ShizukuManager.State.READY) {
                    ShizukuManager.exec(app, ApnConfig.QUERY_COMMAND)?.takeIf { ApnParser.isQueryOk(it.out) }
                } else null
                if (viaShizuku != null) {
                    val found = ApnParser.parse(viaShizuku.out).isNotEmpty()
                    _state.update {
                        it.copy(phase = if (found) Phase.PRESENT else Phase.ABSENT, sim = sim, preferred = null, detail = "")
                    }
                } else {
                    _state.update { it.copy(phase = Phase.UNREADABLE, sim = sim, detail = result.reason) }
                }
            }
        }
    }

    /** Crea el APN: con root si hay; si no, pasa al asistente guiado. */
    fun configure() {
        viewModelScope.launch {
            _state.update { it.copy(phase = Phase.CONFIGURING, detail = "") }
            val root = RootShell.isAvailable()
            _state.update { it.copy(root = root) }
            if (!root) {
                _state.update { it.copy(phase = Phase.NEEDS_GUIDE) }
                return@launch
            }
            when (val outcome = RootInstaller.install()) {
                is ApnInstaller.Outcome.Failed -> _state.update { it.copy(phase = Phase.FAILED, detail = outcome.reason) }
                is ApnInstaller.Outcome.Done -> {
                    delay(500)
                    val verified = (ApnReader.read(app) as? ReadResult.Ok)?.entries?.isNotEmpty() == true
                    _state.update {
                        if (verified) it.copy(phase = Phase.SUCCESS)
                        else it.copy(phase = Phase.FAILED, detail = "El comando terminó pero el APN no aparece en la lista")
                    }
                }
            }
        }
    }
}
