package dev.mise

import dev.mise.cook.CookSession
import dev.mise.cook.Recipes
import dev.mise.cook.StepTimer
import dev.mise.cook.TimerFinished
import dev.mise.cook.asClock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CookSessionTest {
    private val pasta = Recipes.first { it.id == "tomato-butter-pasta" }
    private val garlic = 2
    private val tomatoes = 3

    @Test
    fun `steps stop at both ends`() {
        val session = CookSession { 0 }.apply { start(pasta) }
        session.back()
        assertEquals(0, session.state.value.stepIndex)
        repeat(50) { session.next() }
        assertEquals(pasta.steps.lastIndex, session.state.value.stepIndex)
    }

    @Test
    fun `a paused timer keeps its time`() {
        var now = 0L
        val session = CookSession { now }.apply { start(pasta) }
        session.startTimer(garlic)
        now += 30_000
        session.pauseTimer(garlic)
        now += 600_000
        session.tick()
        assertEquals(90.seconds, session.state.value.remaining(garlic))
        session.startTimer(garlic)
        assertEquals(StepTimer.Running(now + 90_000), session.state.value.timers[garlic])
    }

    @Test
    fun `starting a running timer does not reset it`() {
        var now = 0L
        val session = CookSession { now }.apply { start(pasta) }
        session.startTimer(garlic)
        now += 30_000
        session.startTimer(garlic)
        session.tick()
        assertEquals(90.seconds, session.state.value.remaining(garlic))
    }

    @Test
    fun `timers run on while other steps are shown and each reports once`() = runTest {
        val session = CookSession { currentTime }.apply { start(pasta) }
        val finished = mutableListOf<TimerFinished>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { session.runClock() }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            session.finishedTimers.collect { finished += it }
        }

        session.startTimer(garlic)
        session.startTimer(tomatoes)
        session.goTo(5)
        advanceTimeBy(2.minutes + 1.milliseconds)
        assertEquals(listOf(pasta.steps[garlic]), finished.map { it.step })
        assertEquals(StepTimer.Done, session.state.value.timers[garlic])
        assertEquals(8.minutes, session.state.value.remaining(tomatoes))

        advanceTimeBy(60.minutes)
        assertEquals(listOf(pasta.steps[garlic], pasta.steps[tomatoes]), finished.map { it.step })
    }

    @Test
    fun `a timer that ends out of sight is flagged until the cook moves on`() {
        var now = 0L
        val session = CookSession { now }.apply { start(pasta) }
        session.startTimer(garlic)
        session.goTo(tomatoes)
        now += 120_000
        session.tick()
        assertEquals(setOf(garlic), session.state.value.justFinished)
        session.tick()
        assertEquals(setOf(garlic), session.state.value.justFinished)
        session.next()
        assertEquals(emptySet<Int>(), session.state.value.justFinished)
    }

    @Test
    fun `steps without a timer ignore timer actions`() {
        val session = CookSession { 0 }.apply { start(pasta) }
        session.startTimer()
        session.pauseTimer()
        assertNull(session.state.value.remaining(0))
        assertEquals(emptyMap<Int, StepTimer>(), session.state.value.timers)
    }

    @Test
    fun `clock text rounds up`() {
        assertEquals("2:00", 2.minutes.asClock())
        assertEquals("0:01", 1.milliseconds.asClock())
        assertEquals("0:00", 0.seconds.asClock())
        assertEquals("12:05", 725.seconds.asClock())
    }
}
