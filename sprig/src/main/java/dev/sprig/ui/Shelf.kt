package dev.sprig.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.sprig.R
import dev.sprig.garden.Garden
import dev.sprig.garden.Plant
import dev.sprig.garden.Species
import dev.sprig.garden.Surface
import java.util.UUID

/** Plants to pick from, then the ones already standing in the room, newest first. */
@Composable
fun Shelf(
    garden: Garden,
    isHere: (Plant) -> Boolean,
    onPick: (Species) -> Unit,
    onWater: (Plant) -> Unit,
    onRemove: (Plant) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Title(R.string.pick_a_plant)
        Species.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { SpeciesCard(it, onClick = { onPick(it) }, Modifier.weight(1f)) }
            }
        }

        Title(R.string.your_plants, Modifier.padding(top = 12.dp))
        Text(
            stringResource(if (garden.plants.isEmpty()) R.string.none_yet else R.string.pinch_to_water),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        garden.plants.asReversed().forEachIndexed { index, plant ->
            if (index > 0) HorizontalDivider()
            PlantRow(plant, isHere(plant), onWater = { onWater(plant) }, onRemove = { onRemove(plant) })
        }
    }
}

@Composable
private fun Title(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
    )
}

@Composable
private fun SpeciesCard(species: Species, onClick: () -> Unit, modifier: Modifier) {
    Card(onClick, modifier) {
        Column(Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(species.portrait), contentDescription = null, Modifier.size(92.dp))
            Text(stringResource(species.title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    when (species.surface) {
                        Surface.Table -> R.string.for_table
                        Surface.Floor -> R.string.for_floor
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlantRow(plant: Plant, isHere: Boolean, onWater: () -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(plant.species.portrait), contentDescription = null, Modifier.size(56.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(stringResource(plant.species.title), style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    !isHere -> stringResource(R.string.not_here)
                    plant.isFullyGrown -> stringResource(R.string.fully_grown)
                    else -> stringResource(R.string.growth, plant.size, Plant.MAX_SIZE)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isHere && !plant.isFullyGrown) {
            TextButton(onWater) { Text(stringResource(R.string.water)) }
        }
        TextButton(onRemove) { Text(stringResource(R.string.remove)) }
    }
}

/** Replaces the shelf while the user carries a plant to its spot. */
@Composable
fun Carrying(
    species: Species,
    isSurfaceFound: Boolean,
    lastTryFailed: Boolean,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(species.portrait), contentDescription = null, Modifier.size(220.dp))
        Text(stringResource(species.title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(
                when (species.surface) {
                    Surface.Table -> if (isSurfaceFound) R.string.place_on_table else R.string.no_table_yet
                    Surface.Floor -> if (isSurfaceFound) R.string.place_on_floor else R.string.no_floor_yet
                },
            ),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (lastTryFailed) {
            Text(
                stringResource(R.string.place_failed),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.error,
            )
        }
        OutlinedButton(onCancel) { Text(stringResource(R.string.cancel)) }
    }
}

/** One message and, when there is something to do about it, one button. */
@Composable
fun Notice(@StringRes text: Int, @StringRes button: Int? = null, onClick: () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(Species.Monstera.portrait),
            contentDescription = null,
            Modifier.size(220.dp),
        )
        Text(stringResource(text), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        if (button != null) Button(onClick) { Text(stringResource(button)) }
    }
}

@Preview(widthDp = 440, heightDp = 860)
@Composable
private fun ShelfPreview() {
    val plants = listOf(
        Plant(UUID(0, 1), Species.Monstera, size = 3),
        Plant(UUID(0, 2), Species.Cactus, size = Plant.MAX_SIZE),
        Plant(UUID(0, 3), Species.Echeveria),
    )
    SprigTheme {
        androidx.compose.material3.Surface {
            Shelf(Garden(plants), isHere = { it != plants.last() }, onPick = {}, onWater = {}, onRemove = {})
        }
    }
}
