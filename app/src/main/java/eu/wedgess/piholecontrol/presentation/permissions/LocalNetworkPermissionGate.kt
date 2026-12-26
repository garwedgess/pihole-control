package eu.wedgess.piholecontrol.presentation.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import eu.wedgess.piholecontrol.R
import eu.wedgess.piholecontrol.presentation.compose.ThemePreview
import eu.wedgess.piholecontrol.presentation.theme.PiHoleControlTheme

/**
 * Shows [content] once the app may reach devices on the local network.
 *
 * From Android 17, connections to the local network silently time out unless the user has granted
 * [Manifest.permission.ACCESS_LOCAL_NETWORK]. [content] is held back until then so that nothing
 * tries to reach a Pi-hole before it can succeed. The user can skip this, as a Pi-hole reached over
 * the internet or a VPN does not need the permission.
 */
@Composable
fun LocalNetworkPermissionGate(
    canAccess: (Context) -> Boolean = Context::canAccessLocalNetwork,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var isGranted by remember { mutableStateOf(canAccess(context)) }
    var isSkipped by rememberSaveable { mutableStateOf(false) }
    var isPermanentlyDenied by rememberSaveable { mutableStateOf(false) }

    // The permission may have been changed in the system settings
    LifecycleResumeEffect(context) {
        isGranted = canAccess(context)
        onPauseOrDispose { }
    }

    if (isGranted || isSkipped) {
        content()
    } else {
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            isGranted = granted
            isPermanentlyDenied = !granted && activity?.canAskForLocalNetworkAgain() == false
        }

        LocalNetworkPermissionContent(
            isPermanentlyDenied = isPermanentlyDenied,
            onAllow = {
                if (isPermanentlyDenied) {
                    context.openAppSettings()
                } else {
                    permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                }
            },
            onSkip = { isSkipped = true }
        )
    }
}

@Composable
private fun LocalNetworkPermissionContent(
    isPermanentlyDenied: Boolean,
    onAllow: () -> Unit,
    onSkip: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .systemBarsPadding()
                .padding(PiHoleControlTheme.dimens.padding.screenContent),
            verticalArrangement = Arrangement.spacedBy(
                PiHoleControlTheme.dimens.padding.itemContent,
                Alignment.CenterVertically
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.local_network_permission_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (isPermanentlyDenied) {
                        R.string.local_network_permission_denied_message
                    } else {
                        R.string.local_network_permission_message
                    }
                ),
                textAlign = TextAlign.Center
            )
            Button(onClick = onAllow) {
                Text(
                    stringResource(
                        if (isPermanentlyDenied) {
                            R.string.local_network_permission_btn_settings
                        } else {
                            R.string.local_network_permission_btn_allow
                        }
                    )
                )
            }
            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.local_network_permission_btn_skip))
            }
        }
    }
}

private fun Context.canAccessLocalNetwork(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_LOCAL_NETWORK
        ) == PackageManager.PERMISSION_GRANTED

private fun Activity.canAskForLocalNetworkAgain(): Boolean =
    shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_LOCAL_NETWORK)

private fun Context.openAppSettings() = startActivity(
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    )
)

@ThemePreview
@Composable
private fun LocalNetworkPermissionContentPreview() {
    PiHoleControlTheme {
        LocalNetworkPermissionContent(isPermanentlyDenied = false, onAllow = {}, onSkip = {})
    }
}
