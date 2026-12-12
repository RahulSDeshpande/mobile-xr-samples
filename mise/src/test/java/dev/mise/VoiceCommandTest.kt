package dev.mise

import dev.mise.cook.CookSession
import dev.mise.cook.Recipes
import dev.mise.cook.StepTimer
import dev.mise.voice.VoiceCommand
import dev.mise.voice.parseCommand
import dev.mise.voice.perform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandTest {
    private val pasta = Recipes.first { it.id == "tomato-butter-pasta" }
    private fun parse(text: String) = parseCommand(text, pasta)
    private fun ask(text: String, session: CookSession) = session.perform(parse(text)!!)

    @Test
    fun `everyday phrasing is understood`() {
        assertEquals(VoiceCommand.Next, parse("Next"))
        assertEquals(VoiceCommand.Next, parse("okay, I'm done"))
        assertEquals(VoiceCommand.Back, parse("go back a step"))
        assertEquals(VoiceCommand.StartTimer, parse("Start the timer, please"))
        assertEquals(VoiceCommand.PauseTimer, parse("stop the timer"))
        assertEquals(VoiceCommand.Repeat, parse("read that again"))
        assertEquals(VoiceCommand.GoToStep(3), parse("go to step three"))
        assertEquals(VoiceCommand.GoToStep(5), parse("Step 5"))
        assertNull(parse("what a lovely evening"))
    }

    @Test
    fun `a step that does not exist is not jumped to`() {
        assertNull(parse("step 40"))
    }

    @Test
    fun `quantities are looked up whatever the plural`() {
        val session = CookSession { 0 }.apply { start(pasta) }
        assertEquals("Butter: 50 g.", ask("how much butter do I need next", session))
        assertEquals("Cherry tomatoes: 400 g.", ask("How many tomatoes?", session))
        assertEquals("Salt: to taste.", ask("how much salt", session))
        assertEquals("That isn't in this recipe.", ask("how much saffron", session))
    }

    @Test
    fun `stop finds the one timer that is running elsewhere`() {
        val session = CookSession { 0 }.apply { start(pasta) }
        session.startTimer(2)
        session.goTo(4)
        assertEquals("Garlic timer paused.", ask("stop the timer", session))
        assertTrue(session.state.value.timers[2] is StepTimer.Paused)
        assertEquals("No timer is running.", ask("stop the timer", session))
    }
}
