package dev.mise.cook

import android.content.Context
import androidx.core.content.edit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/**
 * Remembers the session across process death.
 *
 * Deadlines are written in wall time, because the clock the session runs on restarts with the phone.
 *
 * @param wallMillis the time of day.
 * @param clockMillis the clock the [CookSession] runs on.
 */
class SessionStore(
    context: Context,
    private val wallMillis: () -> Long,
    private val clockMillis: () -> Long,
) {
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    fun save(state: CookState) = preferences.edit {
        clear()
        val recipe = state.recipe ?: return@edit
        val toWall = wallMillis() - clockMillis()
        putString(RECIPE, recipe.id)
        putInt(STEP, state.stepIndex)
        putLong(SAVED_AT, wallMillis())
        putStringSet(FINISHED, state.justFinished.map(Int::toString).toSet())
        state.timers.forEach { (index, timer) ->
            putString(
                TIMER + index,
                when (timer) {
                    is StepTimer.Running -> "running ${timer.endsAtMillis + toWall}"
                    is StepTimer.Paused -> "paused ${timer.remaining.inWholeMilliseconds}"
                    StepTimer.Done -> "done"
                },
            )
        }
    }

    /** The saved session, or null if there is none, it is stale, or its recipe has changed shape. */
    fun load(): CookState? {
        val recipe = Recipes.find { it.id == preferences.getString(RECIPE, null) } ?: return null
        if ((wallMillis() - preferences.getLong(SAVED_AT, 0)).milliseconds > STALE_AFTER) return null
        val toClock = clockMillis() - wallMillis()
        val timers = recipe.steps.indices.mapNotNull { index ->
            val parts = preferences.getString(TIMER + index, null)?.split(' ') ?: return@mapNotNull null
            if (recipe.steps[index].timer == null) return@mapNotNull null
            val timer = when (parts[0]) {
                "running" -> StepTimer.Running(parts[1].toLong() + toClock)
                "paused" -> StepTimer.Paused(parts[1].toLong().milliseconds)
                else -> StepTimer.Done
            }
            index to timer
        }.toMap()
        return CookState(
            recipe = recipe,
            stepIndex = preferences.getInt(STEP, 0).coerceIn(recipe.steps.indices),
            timers = timers,
            justFinished = preferences.getStringSet(FINISHED, null).orEmpty()
                .mapNotNull(String::toIntOrNull).filter(timers::containsKey).toSet(),
            nowMillis = clockMillis(),
        )
    }

    private companion object {
        const val RECIPE = "recipe"
        const val STEP = "step"
        const val SAVED_AT = "savedAt"
        const val FINISHED = "finished"
        const val TIMER = "timer."

        /** Nobody wants yesterday's dinner back. */
        val STALE_AFTER: Duration = 6.hours
    }
}
