package cu.nauta.auto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cu.nauta.auto.ui.ActivationScreen
import cu.nauta.auto.ui.NautaAutoApp
import cu.nauta.auto.ui.NautaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NautaTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                if (state.activated) NautaAutoApp(viewModel)
                else ActivationScreen(state.deviceId, state.activationError, viewModel::activate)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}
