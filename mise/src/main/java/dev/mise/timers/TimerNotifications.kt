package dev.mise.timers

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.mise.R
import dev.mise.cook.CookState
import dev.mise.cook.StepTimer
import dev.mise.phone.MainActivity

/** The countdown while timers run, and an alarm for each one that ends. */
class TimerNotifications(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    private val canNotify: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private val openApp: PendingIntent
        get() = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )

    init {
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat
                    .Builder(RUNNING, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(context.getString(R.string.channel_running))
                    .build(),
                // Sounds as an alarm, so a timer is heard on a phone set to silent.
                NotificationChannelCompat
                    .Builder(FINISHED, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.channel_finished))
                    .setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                    )
                    .setVibrationEnabled(true)
                    .build(),
            ),
        )
    }

    /** Counts down to the next timer by itself, so it only changes when a timer does. */
    fun running(state: CookState): Notification {
        val running = state.timers.filterValues { it is StepTimer.Running }.keys
            .sortedBy { state.remaining(it) }
        val builder = base(RUNNING)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        val next = running.firstOrNull() ?: return builder.build()
        val others = running.drop(1).map { state.label(it) }
        return builder
            .setContentTitle(state.label(next))
            .setContentText(
                if (others.isEmpty()) {
                    state.recipe?.title
                } else {
                    context.getString(R.string.then_timers, others.joinToString())
                },
            )
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(System.currentTimeMillis() + state.remaining(next)!!.inWholeMilliseconds)
            .build()
    }

    /** @param silently when something else, such as the glasses, is already saying so. */
    fun announceFinished(index: Int, label: String, silently: Boolean) {
        if (!canNotify) return
        val notification = base(FINISHED)
            .setContentTitle(context.getString(R.string.timer_finished, label))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setSilent(silently)
            .build()
        try {
            manager.notify(FINISHED, index, notification)
        } catch (_: SecurityException) {
            // Permission withdrawn since the check above.
        }
    }

    fun clearFinished(index: Int) = manager.cancel(FINISHED, index)

    private fun base(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_timer)
        .setColor(context.getColor(R.color.leaf))
        .setContentIntent(openApp)
        // The glasses already show timers in the HUD; don't mirror this on top of it.
        .setLocalOnly(true)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

    private fun CookState.label(index: Int) = recipe!!.steps[index].timer!!.label

    companion object {
        private const val RUNNING = "timers"
        private const val FINISHED = "timer-finished"
    }
}
