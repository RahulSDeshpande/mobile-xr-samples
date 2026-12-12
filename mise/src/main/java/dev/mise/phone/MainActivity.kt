package dev.mise.phone

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.mise.MiseApplication
import dev.mise.R
import dev.mise.timers.TimerService
import dev.mise.voice.AndroidVoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as MiseApplication
    private lateinit var voice: AndroidVoice

    // Voice on the glasses records with the phone's permission, so ask before handing over. The HUD
    // opens either way: without the microphone everything but voice still works.
    private val askForMicrophone =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            app.glasses.showHud(from = this)
        }

    // Asked when the first timer starts, which is when the reason is obvious. Refusing is fine:
    // timers still run and are still spoken, but not while the phone is in a pocket.
    private val askForNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
            // The countdown was posted before it was allowed to show, so post it again.
            if (isAllowed && app.session.state.value.isTimerRunning) TimerService.start(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        voice = AndroidVoice(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.session.finishedTimers.collect {
                    // The HUD says it when it is up.
                    if (!app.glasses.isHudShowing.value) voice.say(getString(R.string.timer_finished, it.step.timer?.label))
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    app.session.state.first { it.isTimerRunning }
                    askForNotificationsOnce()
                }
            }
        }
        setContent {
            val state by app.session.state.collectAsStateWithLifecycle()
            val isConnected by app.glasses.isConnected.collectAsStateWithLifecycle(false)
            val isHudShowing by app.glasses.isHudShowing.collectAsStateWithLifecycle()
            PhoneApp(
                state = state,
                session = app.session,
                glasses = when {
                    isHudShowing -> GlassesStatus.Showing
                    isConnected -> GlassesStatus.Ready
                    else -> GlassesStatus.NotConnected
                },
                onShowOnGlasses = { askForMicrophone.launch(Manifest.permission.RECORD_AUDIO) },
                onHideFromGlasses = app.glasses::hideHud,
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun askForNotificationsOnce() {
        val preferences = getPreferences(MODE_PRIVATE)
        if (preferences.getBoolean(ASKED_FOR_NOTIFICATIONS, false)) return
        preferences.edit { putBoolean(ASKED_FOR_NOTIFICATIONS, true) }
        askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onStart() {
        super.onStart()
        app.isPhoneScreenVisible = true
    }

    override fun onStop() {
        app.isPhoneScreenVisible = false
        super.onStop()
    }

    override fun onDestroy() {
        voice.close()
        super.onDestroy()
    }

    private companion object {
        const val ASKED_FOR_NOTIFICATIONS = "askedForNotifications"
    }
}
