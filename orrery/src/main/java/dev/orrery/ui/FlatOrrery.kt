package dev.orrery.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import dev.orrery.R
import dev.orrery.planets.Planet
import dev.orrery.ui.theme.OrreryTheme

/** The 2D app. [onEnterFullSpace] is null on devices that have no Full Space to enter. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlatOrrery(
    planet: Planet,
    onSelectPlanet: (Planet) -> Unit,
    onEnterFullSpace: (() -> Unit)?,
) {
    val isWide = currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    if (onEnterFullSpace != null) {
                        Button(onEnterFullSpace, Modifier.padding(end = 16.dp)) {
                            Text(stringResource(R.string.enter_full_space))
                        }
                    }
                },
            )
        },
    ) { insets ->
        if (isWide) {
            Row(Modifier.padding(insets).fillMaxSize()) {
                PlanetList(planet, onSelectPlanet, Modifier.width(300.dp))
                VerticalDivider()
                Row(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(32.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Portrait(planet, Modifier.weight(1f))
                    PlanetFacts(planet, Modifier.weight(1f))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(insets)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlanetChips(planet, onSelectPlanet)
                Portrait(planet, Modifier.padding(24.dp).size(280.dp))
                PlanetFacts(planet, Modifier.widthIn(max = 560.dp).padding(horizontal = 24.dp))
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PlanetChips(selected: Planet, onSelect: (Planet) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Planet.entries.forEach { planet ->
            FilterChip(
                selected = planet == selected,
                onClick = { onSelect(planet) },
                label = { Text(stringResource(planet.title)) },
            )
        }
    }
}

@Composable
private fun Portrait(planet: Planet, modifier: Modifier = Modifier) {
    Image(painterResource(planet.portrait), contentDescription = null, modifier = modifier)
}

@Preview(widthDp = 412, heightDp = 900)
@Preview(widthDp = 1200, heightDp = 760)
@Composable
private fun FlatOrreryPreview() = OrreryTheme(Color(Planet.Saturn.accent)) {
    FlatOrrery(Planet.Saturn, onSelectPlanet = {}, onEnterFullSpace = {})
}
