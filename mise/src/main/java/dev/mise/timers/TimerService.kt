package dev.mise.timers

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.mise.MiseApplication
import dev.mise.cook.CookState
import dev.mise.cook.StepTimer
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * Keeps the process, and the processor, going while a timer runs. The timers themselves live in
 * [dev.mise.cook.CookSession]; this only stops Android from getting in their way.
 *
 * If the process is killed all the same, the system restarts the service, which brings back the
 * application and with it the saved session.
 */
class TimerService : Service() {
    private val app get() = application as MiseApplication
    private val scope = MainScope()
    private var following: Job? = null
    private val wakeLock: PowerManager.WakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mise:timers")
            .apply { setReferenceCounted(false) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Owed to the system within seconds of every start, even if there turns out to be no work.
        show(app.session.state.value)
        if (following == null) {
            following = scope.launch {
                app.session.state.distinctUntilChangedBy { it.timers }.collect(::follow)
            }
        }
        return START_STICKY
    }

    private fun follow(state: CookState) {
        if (!state.isTimerRunning) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        show(state)
        stayAwakeFor(state)
    }

    private fun show(state: CookState) = ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        app.notifications.running(state),
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        },
    )

    /** With the screen off the processor sleeps, and a sleeping processor rings timers late. */
    private fun stayAwakeFor(state: CookState) {
        val longest = state.timers.filterValues { it is StepTimer.Running }.keys
            .maxOf { state.remaining(it)!! }
        wakeLock.acquire((longest + 1.minutes).inWholeMilliseconds)
    }

    override fun onDestroy() {
        scope.cancel()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val TAG = "TimerService"

        fun start(context: Context) = try {
            ContextCompat.startForegroundService(context, Intent(context, TimerService::class.java))
        } catch (e: IllegalStateException) {
            // Not allowed from the background. Timers then run only as long as the process does.
            Log.w(TAG, "Couldn't start", e)
        }
    }
}
