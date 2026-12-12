package dev.orrery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.orrery.Backdrop
import dev.orrery.OrreryState
import dev.orrery.OrreryViewModel
import dev.orrery.R
import dev.orrery.planets.Planet
import dev.orrery.ui.theme.OrreryTheme

/** Size, spin and comparison for the floating planet. */
@Composable
fun ModelControls(
    state: OrreryState,
    onScaleChange: (Float) -> Unit,
    onSpinningChange: (Boolean) -> Unit,
    onCompareChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val size = stringResource(R.string.size)
            Text(size, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(20.dp))
            Slider(
                value = state.scale,
                onValueChange = onScaleChange,
                valueRange = OrreryViewModel.SCALE_RANGE,
                modifier = Modifier.weight(1f).semantics { contentDescription = size },
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LabelledSwitch(stringResource(R.string.spin), state.isSpinning, onSpinningChange)
            LabelledSwitch(
                label = stringResource(R.string.compare_with_earth),
                checked = state.isComparing,
                onCheckedChange = onCompareChange,
                enabled = state.canCompare,
            )
        }
    }
}

@Composable
private fun LabelledSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 56.dp)
            .toggleable(checked, enabled, Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
        )
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Orbiter content: what surrounds the user, and the way back to a flat window. */
@Composable
fun SpaceToolbar(
    backdrop: Backdrop,
    canChangeBackdrop: Boolean,
    backdropFailed: Boolean,
    onBackdropChange: (Backdrop) -> Unit,
    onExitFullSpace: () -> Unit,
) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (backdropFailed) {
                Text(
                    text = stringResource(R.string.backdrop_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (canChangeBackdrop) {
                Backdrop.entries.forEach { option ->
                    FilterChip(
                        selected = option == backdrop,
                        onClick = { onBackdropChange(option) },
                        label = {
                            Text(
                                text = stringResource(option.label),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            TextButton(onClick = onExitFullSpace, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.exit_full_space))
            }
        }
    }
}

private val Backdrop.label: Int
    get() = when (this) {
        Backdrop.Room -> R.string.backdrop_room
        Backdrop.Stars -> R.string.backdrop_stars
        Backdrop.System -> R.string.backdrop_system
    }

@Preview(widthDp = 480, heightDp = 136)
@Composable
private fun ModelControlsPreview() = OrreryTheme(Color(Planet.Saturn.accent)) {
    Surface { ModelControls(OrreryState(Planet.Saturn, compareWithEarth = true), {}, {}, {}) }
}
