package dev.mise.cook

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/** A started step timer. A step whose timer was never started has no entry in [CookState.timers]. */
sealed interface StepTimer {
    /** Holds a deadline, not a countdown, so it stays right if the process is paused for a while. */
    data class Running(val endsAtMillis: Long) : StepTimer
    data class Paused(val remaining: Duration) : StepTimer
    data object Done : StepTimer
}

/**
 * @param justFinished steps whose timer ran out while another step was showing. Kept until the cook
 *   moves on, because a spoken alert is easily missed in a noisy kitchen.
 */
data class CookState(
    val recipe: Recipe? = null,
    val stepIndex: Int = 0,
    val timers: Map<Int, StepTimer> = emptyMap(),
    val justFinished: Set<Int> = emptySet(),
    val nowMillis: Long = 0,
) {
    val step: Step? get() = recipe?.steps?.get(stepIndex)
    val isLastStep: Boolean get() = recipe != null && stepIndex == recipe.steps.lastIndex
    val isTimerRunning: Boolean get() = timers.values.any { it is StepTimer.Running }

    /** Time left on the timer of step [index], or null if that step has none. */
    fun remaining(index: Int): Duration? {
        val spec = recipe?.steps?.getOrNull(index)?.timer ?: return null
        return when (val timer = timers[index]) {
            null -> spec.duration
            is StepTimer.Running -> (timer.endsAtMillis - nowMillis).coerceAtLeast(0).milliseconds
            is StepTimer.Paused -> timer.remaining
            StepTimer.Done -> Duration.ZERO
        }
    }
}

/** The timer of [step], number [index] in its recipe, has run out. */
data class TimerFinished(val index: Int, val step: Step)

/**
 * One cooking session, shared by the phone and the glasses. Both run in this process, so whatever
 * one does shows on the other straight away.
 */
class CookSession(private val clockMillis: () -> Long) {
    private val _state = MutableStateFlow(CookState())
    val state: StateFlow<CookState> = _state.asStateFlow()

    private val _finishedTimers = MutableSharedFlow<TimerFinished>(extraBufferCapacity = 8)
    val finishedTimers: SharedFlow<TimerFinished> = _finishedTimers.asSharedFlow()

    fun start(recipe: Recipe) {
        _state.value = CookState(recipe = recipe, nowMillis = clockMillis())
    }

    /** Picks up a session saved by an earlier process. */
    fun restore(saved: CookState) {
        _state.value = saved
    }

    fun end() {
        _state.value = CookState()
    }

    fun next() = goTo(state.value.stepIndex + 1)

    fun back() = goTo(state.value.stepIndex - 1)

    fun goTo(index: Int) = _state.update {
        val target = index.coerceIn(it.recipe?.steps?.indices ?: return@update it)
        if (target == it.stepIndex) it else it.copy(stepIndex = target, justFinished = emptySet())
    }

    /** Starts, or resumes, the timer of step [index]. Restarts one that has run out. */
    fun startTimer(index: Int = state.value.stepIndex) = _state.update {
        val spec = it.recipe?.steps?.getOrNull(index)?.timer ?: return@update it
        val now = clockMillis()
        val left = when (val timer = it.timers[index]) {
            is StepTimer.Running -> return@update it
            is StepTimer.Paused -> timer.remaining
            null, StepTimer.Done -> spec.duration
        }
        val running = StepTimer.Running(now + left.inWholeMilliseconds)
        it.copy(
            timers = it.timers + (index to running),
            justFinished = it.justFinished - index,
            nowMillis = now,
        )
    }

    fun pauseTimer(index: Int = state.value.stepIndex) = _state.update {
        if (it.timers[index] !is StepTimer.Running) return@update it
        val current = it.copy(nowMillis = clockMillis())
        current.copy(timers = it.timers + (index to StepTimer.Paused(current.remaining(index)!!)))
    }

    /** Moves the clock on and reports timers that have just run out. */
    fun tick() {
        val now = clockMillis()
        val before = _state.value
        val expired = before.timers.filterValues { it is StepTimer.Running && it.endsAtMillis <= now }
        _state.update { state ->
            state.copy(
                nowMillis = now,
                timers = state.timers.mapValues { (index, timer) ->
                    if (timer == expired[index]) StepTimer.Done else timer
                },
                justFinished = state.justFinished + (expired.keys - state.stepIndex),
            )
        }
        expired.keys.sorted().forEach { index ->
            before.recipe?.steps?.get(index)?.let { _finishedTimers.tryEmit(TimerFinished(index, it)) }
        }
    }

    /** Ticks on every displayed second while a timer runs, and sleeps otherwise. */
    suspend fun runClock() {
        while (true) {
            val running = state.first { it.isTimerRunning }.timers.values
                .filterIsInstance<StepTimer.Running>()
            val now = clockMillis()
            delay(running.minOf { ((it.endsAtMillis - now - 1).mod(1000L)) + 1 })
            tick()
        }
    }
}

/** "8:05". Rounds up, so a timer shows 0:01 until it is really over. */
fun Duration.asClock(): String {
    val seconds = (inWholeMilliseconds + 999) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
