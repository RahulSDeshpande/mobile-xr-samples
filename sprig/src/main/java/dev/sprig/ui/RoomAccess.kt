package dev.sprig.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

private const val PERMISSION = "android.permission.SCENE_UNDERSTANDING_COARSE"

/**
 * Whether the user lets the app sense the room.
 *
 * @property needsSettings the system won't ask again, so [ask] opens the app's settings instead.
 */
class RoomAccess(val isGranted: Boolean, val needsSettings: Boolean, val ask: () -> Unit)

@Composable
fun rememberRoomAccess(): RoomAccess {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun check() = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    var isGranted by remember { mutableStateOf(check()) }
    var needsSettings by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        isGranted = granted
        needsSettings = !granted && activity?.shouldShowRequestPermissionRationale(PERMISSION) == false
    }
    // The user may be back from the settings.
    LifecycleResumeEffect(Unit) {
        isGranted = check()
        onPauseOrDispose {}
    }

    return RoomAccess(isGranted, needsSettings) {
        if (needsSettings) {
            val app = Uri.fromParts("package", context.packageName, null)
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
        } else {
            launcher.launch(PERMISSION)
        }
    }
}
