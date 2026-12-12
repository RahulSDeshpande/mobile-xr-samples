package dev.mise

import dev.mise.cook.CookSession
import dev.mise.cook.Recipes
import dev.mise.voice.Ears
import dev.mise.voice.Heard
import dev.mise.voice.Voice
import dev.mise.voice.VoiceAssistant
import dev.mise.voice.VoiceState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceAssistantTest {
    private class FakeEars : Ears {
        var heard = CompletableDeferred<Heard>()
        var isOpen = false
        override suspend fun listen(onLevel: (Float) -> Unit): Heard {
            isOpen = true
            try {
                return heard.await()
            } finally {
                isOpen = false
            }
        }
        override fun close() = Unit
    }

    private class FakeVoice : Voice {
        val said = mutableListOf<String>()
        override fun say(text: String) { said += text }
        override fun close() = Unit
    }

    private val ears = FakeEars()
    private val voice = FakeVoice()
    private val session = CookSession { 0 }.apply { start(Recipes[0]) }

    @Test
    fun `a command is carried out without chatter`() = runTest {
        val assistant = VoiceAssistant(session, ears, voice, this)
        assistant.toggle()
        runCurrent()
        assertTrue(assistant.state.value is VoiceState.Listening)
        ears.heard.complete(Heard.Words("next"))
        advanceUntilIdle()
        assertEquals(1, session.state.value.stepIndex)
        assertEquals(emptyList<String>(), voice.said)
        assertEquals(VoiceState.Off, assistant.state.value)
    }

    @Test
    fun `an answer is spoken and shown, then clears`() = runTest {
        val assistant = VoiceAssistant(session, ears, voice, this)
        assistant.toggle()
        ears.heard.complete(Heard.Words("how much butter"))
        runCurrent()
        assertEquals(VoiceState.Reply("Butter: 50 g."), assistant.state.value)
        assertEquals(listOf("Butter: 50 g."), voice.said)
        advanceUntilIdle()
        assertEquals(VoiceState.Off, assistant.state.value)
    }

    @Test
    fun `pressing again cancels and releases the microphone`() = runTest {
        val assistant = VoiceAssistant(session, ears, voice, this)
        assistant.toggle()
        runCurrent()
        assertTrue(ears.isOpen)
        assistant.toggle()
        runCurrent()
        assertEquals(false, ears.isOpen)
        assertEquals(VoiceState.Off, assistant.state.value)
    }

    @Test
    fun `listening gives up and releases the microphone`() = runTest {
        val assistant = VoiceAssistant(session, ears, voice, this)
        assistant.toggle()
        advanceTimeBy(11.seconds)
        assertEquals(false, ears.isOpen)
        assertEquals(listOf("I didn't catch that."), voice.said)
        advanceUntilIdle()
    }

    @Test
    fun `a timer going off interrupts listening`() = runTest {
        val assistant = VoiceAssistant(session, ears, voice, this)
        assistant.toggle()
        runCurrent()
        assistant.announce("Pasta: time's up.")
        runCurrent()
        assertEquals(false, ears.isOpen)
        assertEquals(listOf("Pasta: time's up."), voice.said)
        advanceUntilIdle()
    }
}
