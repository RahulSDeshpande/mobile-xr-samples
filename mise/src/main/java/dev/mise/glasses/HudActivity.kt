package dev.mise.glasses

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.xr.projected.ProjectedContext
import androidx.xr.projected.experimental.ExperimentalProjectedApi
import dev.mise.MiseApplication
import dev.mise.R
import dev.mise.voice.AndroidEars
import dev.mise.voice.AndroidVoice
import dev.mise.voice.VoiceAssistant
import kotlinx.coroutines.launch

/** Runs in the phone's process and draws on the glasses. */
class HudActivity : ComponentActivity() {
    private val app get() = application as MiseApplication
    private lateinit var ears: AndroidEars
    private lateinit var voice: AndroidVoice

    @OptIn(ExperimentalProjectedApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val phoneContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ProjectedContext.createHostDeviceContext(this)
        } else {
            this
        }
        ears = AndroidEars(phoneContext)
        voice = AndroidVoice(this)
        val assistant = VoiceAssistant(app.session, ears, voice, lifecycleScope)

        app.glasses.onHudCreated(this)
        lifecycleScope.launch {
            app.session.finishedTimers.collect {
                assistant.announce(getString(R.string.timer_finished, it.step.timer?.label))
            }
        }

        setContent {
            val state by app.session.state.collectAsStateWithLifecycle()
            val voiceState by assistant.state.collectAsStateWithLifecycle()
            HudTheme {
                Hud(
                    state = state,
                    voice = voiceState,
                    actions = HudActions(
                        pickRecipe = app.session::start,
                        next = app.session::next,
                        back = app.session::back,
                        startTimer = { app.session.startTimer() },
                        pauseTimer = { app.session.pauseTimer() },
                        speak = assistant::toggle,
                        finish = {
                            app.session.end()
                            finish()
                        },
                    ),
                )
            }
        }
    }

    override fun onDestroy() {
        app.glasses.onHudDestroyed(this)
        ears.close()
        voice.close()
        super.onDestroy()
    }
}
