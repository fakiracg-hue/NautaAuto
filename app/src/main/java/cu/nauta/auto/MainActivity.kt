package cu.nauta.auto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import cu.nauta.auto.ui.NautaAutoApp
import cu.nauta.auto.ui.NautaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NautaTheme { NautaAutoApp(viewModel) } }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}
