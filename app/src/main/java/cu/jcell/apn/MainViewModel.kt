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
        viewModelScope.launch {
            check()
            if (_state.value.phase == Phase.ABSENT) configure()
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
            is ReadResult.Unreadable -> _state.update { it.copy(phase = Phase.UNREADABLE, sim = sim, detail = result.reason) }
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
                is RootInstaller.Outcome.Failed -> _state.update { it.copy(phase = Phase.FAILED, detail = outcome.reason) }
                is RootInstaller.Outcome.Done -> {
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
