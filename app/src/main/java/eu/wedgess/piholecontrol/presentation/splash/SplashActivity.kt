package eu.wedgess.piholecontrol.presentation.splash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import eu.wedgess.piholecontrol.presentation.app.view.PiHoleControlApp
import eu.wedgess.piholecontrol.presentation.changes.ConfirmedChanges
import eu.wedgess.piholecontrol.presentation.compose.Compose
import eu.wedgess.piholecontrol.presentation.compose.UIResult
import eu.wedgess.piholecontrol.presentation.connections.initial.InitialConnectionActivity
import eu.wedgess.piholecontrol.presentation.permissions.LocalNetworkPermissionGate
import eu.wedgess.piholecontrol.presentation.settings.model.AppThemePres
import eu.wedgess.piholecontrol.presentation.splash.viewmodel.SplashViewModel
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity : ComponentActivity() {

    private val viewModel: SplashViewModel by viewModels()

    @Inject
    lateinit var confirmedChanges: ConfirmedChanges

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
                                useDynamicColors = it.useDynamicColors,
                                unseenFailures = confirmedChanges.unseenFailures
                            )
                        }
                    }
                    // Once while there is none: not with every recomposition, nor by the screen made after a turn.
                    var hasAsked by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(it.hasConnections) {
                        if (it.hasConnections) {
                            hasAsked = false
                        } else if (!hasAsked) {
                            hasAsked = true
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
