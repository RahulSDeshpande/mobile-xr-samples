package dev.orrery.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.orrery.R
import dev.orrery.planets.Planet
import dev.orrery.ui.theme.OrreryTheme
import java.text.NumberFormat

@Composable
fun PlanetList(selected: Planet, onSelect: (Planet) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.selectableGroup(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.planets),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(16.dp).semantics { heading() },
            )
        }
        items(Planet.entries) { planet ->
            PlanetRow(planet, isSelected = planet == selected, onClick = { onSelect(planet) })
        }
    }
}

@Composable
private fun PlanetRow(planet: Planet, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick),
        color = if (isSelected) colors.primaryContainer else Color.Transparent,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(painterResource(planet.portrait), null, Modifier.size(44.dp))
            Text(stringResource(planet.title), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun PlanetFacts(planet: Planet, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = stringResource(planet.title),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        Text(stringResource(planet.summary), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(20.dp))
        planet.facts().forEach { (label, value) ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 13.dp)
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Planet.facts(): List<Pair<Int, String>> {
    val number = NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0]).apply {
        maximumFractionDigits = 1
    }
    val rotation = if (rotationHours < 100) {
        stringResource(R.string.value_hours, number.format(rotationHours))
    } else {
        stringResource(R.string.value_days, number.format(rotationHours / 24))
    }
    return listOf(
        R.string.fact_diameter to stringResource(R.string.value_diameter, number.format(diameterKm)),
        R.string.fact_distance to
            stringResource(R.string.value_distance, number.format(distanceMillionKm)),
        R.string.fact_rotation to
            if (rotatesBackwards) stringResource(R.string.value_retrograde, rotation) else rotation,
        R.string.fact_year to if (yearDays < 1_000) {
            stringResource(R.string.value_days, number.format(yearDays))
        } else {
            stringResource(R.string.value_years, number.format(yearDays / 365.25))
        },
        R.string.fact_tilt to stringResource(R.string.value_tilt, number.format(axialTiltDegrees)),
        R.string.fact_gravity to stringResource(R.string.value_gravity, number.format(gravity)),
    )
}

@Preview(widthDp = 380, heightDp = 680)
@Composable
private fun PlanetFactsPreview() = OrreryTheme(Color(Planet.Venus.accent)) {
    Surface { PlanetFacts(Planet.Venus, Modifier.padding(32.dp)) }
}
