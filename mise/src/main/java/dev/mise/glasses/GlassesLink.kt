package dev.mise.glasses

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.xr.projected.ProjectedContext
import androidx.xr.projected.experimental.ExperimentalProjectedApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/** The phone's view of the glasses: are they there, is the HUD up, show it, take it down. */
@OptIn(ExperimentalProjectedApi::class)
class GlassesLink(private val context: Context) {
    private var hud: Activity? = null

    private val _isHudShowing = MutableStateFlow(false)
    val isHudShowing: StateFlow<Boolean> = _isHudShowing.asStateFlow()

    /** Always false below API 36, which cannot project. */
    val isConnected: Flow<Boolean> =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) {
            flowOf(false)
        } else {
            ProjectedContext.isProjectedDeviceConnected(context, Dispatchers.Main)
                .catch {
                    Log.w(TAG, "Couldn't watch for glasses", it)
                    emit(false)
                }
                .distinctUntilChanged()
        }

    /** Opens the HUD on the glasses. Returns false if they went away in the meantime. */
    fun showHud(from: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        return try {
            from.startActivity(
                Intent(from, HudActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ProjectedContext.createProjectedActivityOptions(from).toBundle(),
            )
            true
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Couldn't open the HUD", e)
            false
        }
    }

    fun hideHud() {
        hud?.finish()
    }

    internal fun onHudCreated(activity: Activity) {
        hud = activity
        _isHudShowing.value = true
    }

    internal fun onHudDestroyed(activity: Activity) {
        // A replacement may already have registered itself.
        if (hud !== activity) return
        hud = null
        _isHudShowing.value = false
    }

    private companion object {
        const val TAG = "GlassesLink"
    }
}
