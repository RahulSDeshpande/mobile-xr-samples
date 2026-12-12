package dev.mise.voice

import dev.mise.cook.CookSession
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** [level] is how loud the speaker is, 0 to 1. */
sealed interface VoiceState {
    data object Off : VoiceState
    data class Listening(val level: Float = 0f) : VoiceState
    data class Reply(val text: String) : VoiceState
}

sealed interface Heard {
    data class Words(val text: String) : Heard
    data object Nothing : Heard
    data object NotAllowed : Heard

    /** The phone can do this, but is still downloading what it needs. */
    data object NotReady : Heard
    data object Unavailable : Heard
}

/** Speech to text. Cancelling [listen] must release the microphone. */
interface Ears : AutoCloseable {
    suspend fun listen(onLevel: (Float) -> Unit): Heard
}

/** Text to speech. */
interface Voice : AutoCloseable {
    fun say(text: String)
}

/** One push-to-talk exchange at a time: listen, do it, answer if there is something to answer. */
class VoiceAssistant(
    private val session: CookSession,
    private val ears: Ears,
    private val voice: Voice,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Off)
    val state: StateFlow<VoiceState> = _state.asStateFlow()
    private var exchange: Job? = null

    /** Starts listening, or stops if already listening. */
    fun toggle() {
        val wasListening = _state.value is VoiceState.Listening
        exchange?.cancel()
        _state.value = VoiceState.Off
        if (wasListening) return

        exchange = scope.launch {
            _state.value = VoiceState.Listening()
            val heard = withTimeoutOrNull(LISTEN_AT_MOST) {
                ears.listen { _state.value = VoiceState.Listening(it) }
            } ?: Heard.Nothing
            reply(
                when (heard) {
                    is Heard.Words -> respondTo(heard.text)
                    Heard.Nothing -> "I didn't catch that."
                    Heard.NotAllowed -> "Allow the microphone for Mise on your phone."
                    Heard.NotReady -> "Your phone is getting voice ready. Try again in a minute."
                    Heard.Unavailable -> "Speech recognition isn't available on this phone."
                },
            )
        }
    }

    /** Says and briefly shows [text], cutting off anything else going on. */
    fun announce(text: String) {
        exchange?.cancel()
        exchange = scope.launch { reply(text) }
    }

    private fun respondTo(spoken: String): String? {
        val recipe = session.state.value.recipe ?: return null
        val command = parseCommand(spoken, recipe) ?: return "I heard \"$spoken\". Try \"next\"."
        return session.perform(command)
    }

    private suspend fun reply(text: String?) {
        if (text != null) {
            voice.say(text)
            _state.value = VoiceState.Reply(text)
            delay(REPLY_VISIBLE)
        }
        _state.value = VoiceState.Off
    }

    private companion object {
        val REPLY_VISIBLE = 5.seconds

        /** Recognisers wait for a pause, which never comes next to an extractor fan. */
        val LISTEN_AT_MOST = 10.seconds
    }
}
