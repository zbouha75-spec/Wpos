package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.SuperetteAiService
import com.example.data.SuperetteRepository
import com.example.firebase.configureAppCheck
import com.example.ui.SuperetteAppShell
import com.example.ui.theme.SuperetteTheme
import com.example.viewmodel.SuperetteViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase AI operations
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display
        enableEdgeToEdge()

        // STEP 3: Render Compose UI directly without sign-in gating and with RTL Arabic direction
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                SuperetteTheme {
                    val viewModel: SuperetteViewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                SuperetteViewModel(
                                    repository = SuperetteRepository(app),
                                    aiService = SuperetteAiService(),
                                )
                            }
                        },
                    )
                    SuperetteAppShell(viewModel = viewModel)
                }
            }
        }
    }
}
