package dev.mise.glasses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.xr.glimmer.Button
import androidx.xr.glimmer.ButtonGroup
import androidx.xr.glimmer.Card
import androidx.xr.glimmer.GlimmerTheme
import androidx.xr.glimmer.LinearProgressIndicator
import androidx.xr.glimmer.ListItem
import androidx.xr.glimmer.Text
import androidx.xr.glimmer.TitleChip
import androidx.xr.glimmer.TitleChipDefaults
import androidx.xr.glimmer.VoiceInputIndicator
import androidx.xr.glimmer.list.GlimmerLazyColumn
import androidx.xr.glimmer.rememberButtonGroupState
import dev.mise.R
import dev.mise.cook.CookState
import dev.mise.cook.Recipe
import dev.mise.cook.Recipes
import dev.mise.cook.StepTimer
import dev.mise.cook.asClock
import dev.mise.voice.VoiceState

class HudActions(
    val pickRecipe: (Recipe) -> Unit,
    val next: () -> Unit,
    val back: () -> Unit,
    val startTimer: () -> Unit,
    val pauseTimer: () -> Unit,
    val speak: () -> Unit,
    val finish: () -> Unit,
)

@Composable
fun HudTheme(content: @Composable () -> Unit) = GlimmerTheme(content = content)

/** Content sits low so the middle of the view, where the knife is, stays clear. */
@Composable
fun Hud(state: CookState, voice: VoiceState, actions: HudActions) {
    Box(
        modifier = Modifier.fillMaxSize().background(GlimmerTheme.colors.background),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (state.recipe == null) {
            RecipePicker(actions.pickRecipe)
        } else {
            CookingHud(state, voice, actions)
        }
    }
}

@Composable
private fun RecipePicker(onPick: (Recipe) -> Unit) {
    GlimmerLazyColumn(
        title = { TitleChip { Text(stringResource(R.string.pick_recipe)) } },
        modifier = Modifier.padding(horizontal = 24.dp).focusOnAppearing(),
    ) {
        items(Recipes.size) { index ->
            val recipe = Recipes[index]
            ListItem(
                onClick = { onPick(recipe) },
                supportingLabel = { Text(stringResource(R.string.minutes, recipe.totalMinutes)) },
            ) {
                Text(recipe.title)
            }
        }
    }
}

@Composable
private fun CookingHud(state: CookState, voice: VoiceState, actions: HudActions) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitleChipDefaults.associatedContentSpacing),
    ) {
        StatusChip(state, voice)
        StepCard(state, voice, Modifier.padding(horizontal = 24.dp))
        StepActions(state, voice, actions)
    }
}

/** Where you are, plus the most urgent timer of some other step: one that is over, or else next. */
@Composable
private fun StatusChip(state: CookState, voice: VoiceState) {
    if (voice is VoiceState.Listening) {
        TitleChip(leadingIcon = { VoiceInputIndicator(level = { voice.level }) }) {
            Text(stringResource(R.string.listening))
        }
        return
    }
    val position =
        stringResource(R.string.step_of, state.stepIndex + 1, state.recipe!!.steps.size)
    val finished = state.justFinished.minOrNull()
    val elsewhere = finished ?: state.timers
        .filter { (index, timer) -> index != state.stepIndex && timer is StepTimer.Running }
        .keys.minByOrNull { state.remaining(it)!! }
    TitleChip {
        if (elsewhere == null) {
            Text(position)
        } else {
            val label = state.recipe.steps[elsewhere].timer!!.label
            Text(
                text = if (finished != null) {
                    stringResource(R.string.timer_finished, label)
                } else {
                    stringResource(
                        R.string.step_and_timer,
                        position,
                        label,
                        state.remaining(elsewhere)!!.asClock(),
                    )
                },
                color = if (finished != null) GlimmerTheme.colors.positive else Color.Unspecified,
            )
        }
    }
}

/** Not focusable: there is nothing to do here but read. Actions are in the row below. */
@Composable
private fun StepCard(state: CookState, voice: VoiceState, modifier: Modifier = Modifier) {
    val remaining = state.remaining(state.stepIndex)
    val timer = state.timers[state.stepIndex]
    val isReply = voice is VoiceState.Reply
    Card(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        focusable = false,
        title = if (remaining == null || isReply) {
            null
        } else {
            {
                Text(
                    text = if (timer == StepTimer.Done) {
                        stringResource(R.string.times_up)
                    } else {
                        remaining.asClock()
                    },
                    color = when (timer) {
                        StepTimer.Done -> GlimmerTheme.colors.positive
                        is StepTimer.Running -> GlimmerTheme.colors.primary
                        else -> GlimmerTheme.colors.secondary
                    },
                )
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (voice is VoiceState.Reply) voice.text else state.step!!.text)
            if (timer is StepTimer.Running && !isReply) {
                val total = state.step!!.timer!!.duration
                LinearProgressIndicator(
                    progress = { 1f - (remaining!! / total).toFloat() },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                )
            }
        }
    }
}

/**
 * The likely next action comes first and holds focus, so following a recipe is mostly a matter of
 * tapping the temple. Swiping reaches the rest.
 */
@Composable
private fun StepActions(state: CookState, voice: VoiceState, actions: HudActions) {
    val timer = state.timers[state.stepIndex]
    val canStart = state.step?.timer != null && (timer == null || timer is StepTimer.Paused)
    val isListening = voice is VoiceState.Listening

    // A new row, focused on its first action, whenever that first action changes.
    key(state.stepIndex, canStart) {
        ButtonGroup(Modifier.focusOnAppearing(), rememberButtonGroupState()) {
            if (canStart) {
                val label = if (timer == null) R.string.start_timer else R.string.resume_timer
                HudButton(stringResource(label), actions.startTimer)
            }
            if (state.isLastStep) {
                HudButton(stringResource(R.string.finish), actions.finish)
            } else {
                HudButton(stringResource(R.string.next), actions.next)
            }
            HudButton(
                stringResource(if (isListening) R.string.cancel else R.string.speak),
                actions.speak,
            )
            when (timer) {
                is StepTimer.Running ->
                    HudButton(stringResource(R.string.pause_timer), actions.pauseTimer)

                StepTimer.Done ->
                    HudButton(stringResource(R.string.restart_timer), actions.startTimer)

                else -> Unit // Already first in the row.
            }
            if (state.stepIndex > 0) HudButton(stringResource(R.string.back), actions.back)
        }
    }
}

@Composable
private fun HudButton(label: String, onClick: () -> Unit) =
    Button(onClick = onClick) { Text(label) }

/**
 * Without focus the touchpad does nothing, so whatever appears has to claim it. A fresh window is in
 * touch mode even on glasses, and there Compose refuses to focus buttons: the wearer's first tap
 * would be spent on leaving touch mode. So leave it here.
 */
@Composable
private fun Modifier.focusOnAppearing(): Modifier {
    val focus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current
    LaunchedEffect(focus) {
        inputMode.requestInputMode(InputMode.Keyboard)
        focus.requestFocus()
    }
    return focusRequester(focus)
}

private val NoActions = HudActions({}, {}, {}, {}, {}, {}, {})

@Preview(widthDp = 450, heightDp = 394, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HudPreview() = HudTheme {
    Hud(
        state = CookState(
            recipe = Recipes[0],
            stepIndex = 4,
            timers = mapOf(3 to StepTimer.Running(95_000), 4 to StepTimer.Running(380_000)),
        ),
        voice = VoiceState.Off,
        actions = NoActions,
    )
}
