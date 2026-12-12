package dev.mise.voice

import dev.mise.cook.CookSession
import dev.mise.cook.Ingredient
import dev.mise.cook.Recipe
import dev.mise.cook.StepTimer

sealed interface VoiceCommand {
    data object Next : VoiceCommand
    data object Back : VoiceCommand
    data object StartTimer : VoiceCommand
    data object PauseTimer : VoiceCommand
    data object Repeat : VoiceCommand
    data class GoToStep(val number: Int) : VoiceCommand
    data class HowMuch(val ingredient: Ingredient?) : VoiceCommand
}

private val NumberWords =
    listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

/** Understands [spoken], or returns null. Questions win over verbs: "how much butter next?" */
fun parseCommand(spoken: String, recipe: Recipe): VoiceCommand? {
    val words = spoken.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    fun heard(vararg options: String) = words.any { it in options }

    if (heard("how") && heard("much", "many")) {
        return VoiceCommand.HowMuch(
            recipe.ingredients.find { ingredient ->
                ingredient.keywords.any { key -> words.any { it in listOf(key, "${key}s", "${key}es") } }
            },
        )
    }
    words.zipWithNext().firstOrNull { it.first == "step" }?.let { (_, word) ->
        val number = word.toIntOrNull() ?: (NumberWords.indexOf(word) + 1)
        if (number in 1..recipe.steps.size) return VoiceCommand.GoToStep(number)
    }
    return when {
        heard("pause", "stop") -> VoiceCommand.PauseTimer
        heard("start", "resume", "timer") -> VoiceCommand.StartTimer
        heard("back", "previous") -> VoiceCommand.Back
        heard("repeat", "again", "read") -> VoiceCommand.Repeat
        heard("next", "continue", "done", "skip") -> VoiceCommand.Next
        else -> null
    }
}

/** Carries out [command]. Returns something to show and say, or null if the HUD already shows it. */
fun CookSession.perform(command: VoiceCommand): String? {
    val state = state.value
    val step = state.step ?: return null
    when (command) {
        VoiceCommand.Next -> next()
        VoiceCommand.Back -> back()
        is VoiceCommand.GoToStep -> goTo(command.number - 1)
        VoiceCommand.Repeat -> return step.text
        is VoiceCommand.HowMuch -> {
            val ingredient = command.ingredient ?: return "That isn't in this recipe."
            return "${ingredient.name}: ${ingredient.amount ?: "to taste"}."
        }

        VoiceCommand.StartTimer -> {
            if (step.timer == null) return "This step has no timer."
            startTimer()
        }

        // The timer you want to stop is often not the one for the step you are reading.
        VoiceCommand.PauseTimer -> {
            val running = state.timers.keys.filter { state.timers[it] is StepTimer.Running }
            when {
                state.stepIndex in running -> pauseTimer()
                running.size == 1 -> {
                    pauseTimer(running.single())
                    return "${state.recipe!!.steps[running.single()].timer!!.label} timer paused."
                }

                running.isEmpty() -> return "No timer is running."
                else -> return "Go to the step whose timer you want to pause."
            }
        }
    }
    return null
}
