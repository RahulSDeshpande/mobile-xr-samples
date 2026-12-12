package dev.mise

import android.app.Application
import android.os.SystemClock
import dev.mise.cook.CookSession
import dev.mise.cook.SessionStore
import dev.mise.cook.StepTimer
import dev.mise.glasses.GlassesLink
import dev.mise.timers.TimerNotifications
import dev.mise.timers.TimerService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Holds what the phone screen, the glasses HUD and the timer service share. */
class MiseApplication : Application() {
    val session = CookSession(clockMillis = SystemClock::elapsedRealtime)
    val glasses by lazy { GlassesLink(this) }
    val notifications by lazy { TimerNotifications(this) }

    /** Set by the phone screen, which says aloud when a timer ends. */
    var isPhoneScreenVisible = false

    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        val store = SessionStore(this, System::currentTimeMillis, SystemClock::elapsedRealtime)
        store.load()?.let(session::restore)

        scope.launch {
            // The clock ticks every second; only what would be lost is worth writing.
            session.state.map { it.copy(nowMillis = 0) }.distinctUntilChanged().drop(1).collect {
                store.save(session.state.value)
            }
        }
        scope.launch {
            session.state.map { it.isTimerRunning }.distinctUntilChanged().filter { it }.collect {
                TimerService.start(this@MiseApplication)
            }
        }
        // Before the clock: a timer may have run out while the process was gone.
        scope.launch { announceFinishedTimers() }
        scope.launch { clearOutdatedAlarms() }
        scope.launch { session.runClock() }
    }

    private suspend fun announceFinishedTimers() {
        session.finishedTimers.collect { finished ->
            notifications.announceFinished(
                index = finished.index,
                label = finished.step.timer?.label.orEmpty(),
                silently = isPhoneScreenVisible || glasses.isHudShowing.value,
            )
        }
    }

    /** Takes down the alarm of a timer that was started again, or whose session is over. */
    private suspend fun clearOutdatedAlarms() {
        var done = emptySet<Int>()
        session.state.collect { state ->
            val nowDone = state.timers.filterValues { it == StepTimer.Done }.keys
            (done - nowDone).forEach(notifications::clearFinished)
            done = nowDone
        }
    }
}
