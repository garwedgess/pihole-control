package eu.wedgess.piholecontrol.presentation.splash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import eu.wedgess.piholecontrol.presentation.app.view.PiHoleControlApp
import eu.wedgess.piholecontrol.presentation.compose.Compose
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.connections.initial.InitialConnectionActivity
import eu.wedgess.piholecontrol.presentation.permissions.LocalNetworkPermissionGate
import eu.wedgess.piholecontrol.presentation.settings.model.AppThemePres
import eu.wedgess.piholecontrol.presentation.splash.viewmodel.SplashViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

@AndroidEntryPoint
class SplashActivity : ComponentActivity() {

    private val viewModel: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Has to come before the activity is created, so that the system's splash screen is taken over.
        installSplashScreen().setKeepOnScreenCondition { viewModel.splashInfo.value is UIResult.Loading }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiResult by viewModel.splashInfo.collectAsStateWithLifecycle()

            uiResult.Compose(
                onLoaded = {
                    val isDarkTheme = when (it.theme) {
                        AppThemePres.Dark -> true
                        AppThemePres.Light -> false
                        else -> isSystemInDarkTheme()
                    }
                    PiHoleControlTheme(
                        darkTheme = isDarkTheme,
                        dynamicColor = it.useDynamicColors
                    ) {
                        LocalNetworkPermissionGate {
                            PiHoleControlApp(
                                isDarkTheme = isDarkTheme,
                                useDynamicColors = it.useDynamicColors
                            )
                        }
                    }
                    // Once, and not with every recomposition.
                    LaunchedEffect(it.hasConnections) {
                        if (!it.hasConnections) {
                            startActivity(
                                InitialConnectionActivity.getIntent(
                                    isDarkTheme = isDarkTheme,
                                    useDynamicColors = it.useDynamicColors,
                                    activity = this@SplashActivity
                                )
                            )
                        }
                    }
                }
            )
        }
    }
}
