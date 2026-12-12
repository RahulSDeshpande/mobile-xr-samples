package dev.mise

import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.indirect.IndirectPointerEventPrimaryDirectionalMotionAxis
import androidx.compose.ui.test.IndirectPointerInjectionScope
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mise.cook.CookSession
import dev.mise.cook.Recipes
import dev.mise.cook.StepTimer
import dev.mise.glasses.Hud
import dev.mise.glasses.HudActions
import dev.mise.glasses.HudTheme
import dev.mise.voice.VoiceState
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Drives the HUD the way the glasses do: no touch on screen, only taps and swipes on the temple. The
 * size is what the glasses give an app; the panel is 450 x 450 and the system keeps a strip.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w450dp-h394dp-notlong-notround-mdpi")
class HudTest {
    @get:Rule
    val compose = createComposeRule()

    private var now = 0L
    private val session = CookSession { now }
    private val voice = MutableStateFlow<VoiceState>(VoiceState.Off)
    private var speakPresses = 0
    private val pasta = Recipes.first { it.id == "tomato-butter-pasta" }

    private fun showHud() = compose.setContent {
        val state by session.state.collectAsState()
        val voiceState by voice.collectAsState()
        HudTheme { Hud(state, voiceState, actions) }
    }

    private val actions = HudActions(
        pickRecipe = session::start,
        next = session::next,
        back = session::back,
        startTimer = { session.startTimer() },
        pauseTimer = { session.pauseTimer() },
        speak = { speakPresses++ },
        finish = session::end,
    )

    private fun temple(block: IndirectPointerInjectionScope.() -> Unit) {
        compose.onRoot().performMultiModalInput {
            indirectPointer(
                IndirectPointerEventPrimaryDirectionalMotionAxis.X,
                IntSize(1000, 200),
                block,
            )
        }
        compose.waitForIdle()
    }

    private fun tap() = temple { click() }
    private fun swipeForward() = temple { swipeRight(400f, 560f) }

    private fun button(label: String): SemanticsNodeInteraction =
        compose.onNode(hasText(label) and hasClickAction())

    /** Pictures land in mise/build/hud for a person to look at. */
    private fun picture(name: String) {
        val file = File("build/hud/$name.png").apply { parentFile!!.mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `a recipe can be picked with the temple alone`() {
        showHud()
        picture("1-picker")
        button("Tomato butter pasta").assertIsFocused()
        tap()
        assertEquals(pasta, session.state.value.recipe)
    }

    @Test
    fun `swiping reaches every recipe`() {
        showHud()
        swipeForward()
        button("Miso salmon and rice").assertIsFocused()
        swipeForward()
        button("Soft eggs on toast").assertIsFocused()
        tap()
        assertEquals("soft-eggs", session.state.value.recipe?.id)
    }

    @Test
    fun `tapping alone walks through steps and starts timers on the way`() {
        session.start(pasta)
        showHud()
        picture("2-step")
        button("Next").assertIsFocused()
        tap()
        tap()
        assertEquals(2, session.state.value.stepIndex)

        button("Start timer").assertIsFocused()
        picture("3-timer-ready")
        tap()
        assertTrue(session.state.value.timers[2] is StepTimer.Running)
        button("Next").assertIsFocused()
        tap()
        assertEquals(3, session.state.value.stepIndex)
    }

    @Test
    fun `a swipe moves to the next action`() {
        session.start(pasta)
        showHud()
        swipeForward()
        button("Speak").assertIsFocused()
        tap()
        assertEquals(1, speakPresses)
        assertEquals(0, session.state.value.stepIndex)
    }

    @Test
    fun `a timer running elsewhere stays in view`() {
        session.start(pasta)
        session.startTimer(3)
        session.goTo(4)
        session.startTimer(4)
        now = 160_000
        session.tick()
        showHud()
        compose.onNodeWithText("Step 5 of 8 · Tomatoes 7:20").assertExists()
        compose.onNodeWithText("6:20").assertExists()
        picture("4-two-timers")

        now = 540_000
        session.tick()
        compose.waitForIdle()
        compose.onNodeWithText("Time's up").assertExists()
        picture("5-times-up")
    }

    @Test
    fun `a timer that ends elsewhere is not forgotten`() {
        session.start(pasta)
        session.startTimer(2)
        session.goTo(3)
        now = 125_000
        session.tick()
        showHud()
        compose.onNodeWithText("Garlic: time's up").assertExists()
        picture("8-finished-elsewhere")
    }

    @Test
    fun `a finished timer can be started again`() {
        session.start(pasta)
        session.goTo(2)
        session.startTimer()
        now = 125_000
        session.tick()
        showHud()
        button("Next").assertIsFocused()
        swipeForward()
        swipeForward()
        button("Start again").assertIsFocused()
        tap()
        assertTrue(session.state.value.timers[2] is StepTimer.Running)
    }

    @Test
    fun `listening and answers take over the display`() {
        session.start(pasta)
        showHud()
        voice.value = VoiceState.Listening(0.6f)
        compose.waitForIdle()
        compose.onNodeWithText("Listening").assertExists()
        button("Cancel").assertExists()
        picture("6-listening")

        voice.value = VoiceState.Reply("Butter: 50 g.")
        compose.waitForIdle()
        compose.onNodeWithText("Butter: 50 g.").assertExists()
        compose.onNodeWithText(pasta.steps[0].text).assertDoesNotExist()
        picture("7-answer")
    }

    @Test
    fun `the last step ends the session`() {
        session.start(pasta)
        session.goTo(7)
        showHud()
        button("Finish").assertIsFocused()
        tap()
        assertNull(session.state.value.recipe)
    }
}
