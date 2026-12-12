package dev.mise

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.mise.cook.CookSession
import dev.mise.cook.CookState
import dev.mise.cook.Recipes
import dev.mise.cook.SessionStore
import dev.mise.cook.StepTimer
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionStoreTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private var wall = 1_000_000_000L
    private var clock = 5_000_000L
    private val store = SessionStore(context, { wall }, { clock })
    private val pasta = Recipes.first { it.id == "tomato-butter-pasta" }

    /** Saves a session with one timer running, one paused and one over. */
    private fun saveBusySession() {
        val session = CookSession { clock }.apply { start(pasta) }
        session.startTimer(2)
        pass(2.minutes.inWholeMilliseconds)
        session.tick()
        session.startTimer(3)
        session.startTimer(4)
        pass(60_000)
        session.pauseTimer(4)
        session.goTo(5)
        store.save(session.state.value)
    }

    private fun pass(millis: Long) {
        wall += millis
        clock += millis
    }

    @Test
    fun `everything comes back, less the time that passed`() {
        saveBusySession()
        pass(30_000)
        val state = store.load()!!
        assertEquals(pasta, state.recipe)
        assertEquals(5, state.stepIndex)
        assertEquals(StepTimer.Done, state.timers[2])
        assertEquals(8.minutes + 30.seconds, state.remaining(3))
        assertEquals(StepTimer.Paused(8.minutes), state.timers[4])
    }

    @Test
    fun `a restart of the phone does not upset running timers`() {
        saveBusySession()
        wall += 30_000
        clock = 12_000
        assertEquals(8.minutes + 30.seconds, store.load()!!.remaining(3))
    }

    @Test
    fun `a timer that ran out meanwhile is reported on the first tick`() {
        saveBusySession()
        pass(20.minutes.inWholeMilliseconds)
        val session = CookSession { clock }.apply { restore(store.load()!!) }
        assertEquals(true, session.state.value.isTimerRunning)
        session.tick()
        assertEquals(StepTimer.Done, session.state.value.timers[3])
        assertEquals(setOf(3), session.state.value.justFinished)
    }

    @Test
    fun `an ended session is forgotten`() {
        saveBusySession()
        store.save(CookState())
        assertNull(store.load())
    }

    @Test
    fun `a session from yesterday is not brought back`() {
        saveBusySession()
        wall += 24L * 60 * 60 * 1000
        assertNull(store.load())
    }
}
