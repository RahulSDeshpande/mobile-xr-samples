package dev.mise.phone

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.mise.R
import dev.mise.cook.CookSession
import dev.mise.cook.CookState
import dev.mise.cook.Recipe
import dev.mise.cook.Recipes
import dev.mise.cook.StepTimer
import dev.mise.cook.asClock

enum class GlassesStatus { NotConnected, Ready, Showing }

private val Leaf = Color(0xFF1F5B45)
private val LightColors = lightColorScheme(
    primary = Leaf,
    primaryContainer = Color(0xFFD3E8DC),
    onPrimaryContainer = Color(0xFF0B2E21),
    background = Color(0xFFF8FAF7),
    surface = Color(0xFFF8FAF7),
    surfaceContainer = Color(0xFFECF1EC),
    surfaceContainerHighest = Color(0xFFE6ECE7),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF9BD3B8),
    onPrimary = Color(0xFF0B2E21),
    primaryContainer = Leaf,
    onPrimaryContainer = Color(0xFFD3E8DC),
    background = Color(0xFF101512),
    surface = Color(0xFF101512),
    surfaceContainer = Color(0xFF1A211D),
    surfaceContainerHighest = Color(0xFF232B26),
)

@Composable
fun PhoneApp(
    state: CookState,
    session: CookSession,
    glasses: GlassesStatus,
    onShowOnGlasses: () -> Unit,
    onHideFromGlasses: () -> Unit,
) {
    var isBrowsing by rememberSaveable { mutableStateOf(false) }
    // A recipe picked on the glasses opens here too.
    LaunchedEffect(state.recipe?.id) { isBrowsing = false }

    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors) {
        if (state.recipe == null || isBrowsing) {
            RecipeList(
                current = state.recipe,
                onOpen = { if (it == state.recipe) isBrowsing = false else session.start(it) },
            )
        } else {
            BackHandler { isBrowsing = true }
            CookScreen(
                state = state,
                recipe = state.recipe,
                session = session,
                glasses = glasses,
                onShowOnGlasses = onShowOnGlasses,
                onHideFromGlasses = onHideFromGlasses,
                onBrowse = { isBrowsing = true },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipeList(current: Recipe?, onOpen: (Recipe) -> Unit) {
    var replacement by remember { mutableStateOf<Recipe?>(null) }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.recipes)) }) }) { insets ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = insets.calculateTopPadding() + 8.dp,
                bottom = insets.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(Recipes, key = { it.id }) { recipe ->
                val isCurrent = recipe == current
                Card(
                    onClick = {
                        if (current == null || isCurrent) onOpen(recipe) else replacement = recipe
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ),
                ) {
                    Column(Modifier.padding(20.dp), Arrangement.spacedBy(4.dp)) {
                        Text(recipe.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (isCurrent) {
                                stringResource(R.string.cooking_now)
                            } else {
                                stringResource(
                                    R.string.recipe_summary,
                                    recipe.serves,
                                    recipe.totalMinutes,
                                    recipe.steps.size,
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
    replacement?.let { recipe ->
        AlertDialog(
            onDismissRequest = { replacement = null },
            title = { Text(stringResource(R.string.replace_title, recipe.title)) },
            text = { Text(stringResource(R.string.replace_body, current?.title.orEmpty())) },
            confirmButton = {
                TextButton(onClick = {
                    replacement = null
                    onOpen(recipe)
                }) { Text(stringResource(R.string.replace_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { replacement = null }) {
                    Text(stringResource(R.string.replace_dismiss))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CookScreen(
    state: CookState,
    recipe: Recipe,
    session: CookSession,
    glasses: GlassesStatus,
    onShowOnGlasses: () -> Unit,
    onHideFromGlasses: () -> Unit,
    onBrowse: () -> Unit,
) {
    val list = rememberLazyListState()
    // Follow along when the glasses move to another step. Two items come before the steps.
    LaunchedEffect(state.stepIndex) {
        if (state.stepIndex > 0) list.animateScrollToItem(state.stepIndex + 1)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(recipe.title) },
                actions = {
                    TextButton(onBrowse) { Text(stringResource(R.string.recipes)) }
                },
            )
        },
        bottomBar = { GlassesBar(glasses, onShowOnGlasses, onHideFromGlasses) },
    ) { insets ->
        Box(Modifier.padding(insets).fillMaxWidth(), Alignment.TopCenter) {
            LazyColumn(
                state = list,
                modifier = Modifier.widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Ingredients(recipe) }
                item { SectionTitle(stringResource(R.string.steps)) }
                itemsIndexed(recipe.steps) { index, _ ->
                    StepRow(state, index, session)
                }
                item {
                    OutlinedButton(
                        onClick = {
                            session.end()
                            onHideFromGlasses()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    ) { Text(stringResource(R.string.end_cooking)) }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.padding(vertical = 8.dp).semantics { heading() },
)

@Composable
private fun Ingredients(recipe: Recipe) {
    Column {
        SectionTitle(stringResource(R.string.ingredients_for, recipe.serves))
        recipe.ingredients.forEach { ingredient ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(ingredient.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = ingredient.amount ?: stringResource(R.string.to_taste),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StepRow(state: CookState, index: Int, session: CookSession) {
    val step = state.recipe?.steps?.getOrNull(index) ?: return
    val isCurrent = index == state.stepIndex
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { session.goTo(index) },
        modifier = Modifier.fillMaxWidth().semantics { selected = isCurrent },
        shape = MaterialTheme.shapes.large,
        color = if (isCurrent) colors.primaryContainer else colors.surface,
        contentColor = when {
            isCurrent -> colors.onPrimaryContainer
            index < state.stepIndex -> colors.onSurface.copy(alpha = 0.6f)
            else -> colors.onSurface
        },
    ) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                Text(step.text, style = MaterialTheme.typography.bodyLarge)
                val remaining = state.remaining(index)
                if (remaining != null) {
                    val timer = state.timers[index]
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (timer == StepTimer.Done) {
                                stringResource(R.string.times_up)
                            } else {
                                remaining.asClock()
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (timer is StepTimer.Running) {
                            TextButton(onClick = { session.pauseTimer(index) }) {
                                Text(stringResource(R.string.pause_timer))
                            }
                        } else {
                            TextButton(onClick = { session.startTimer(index) }) {
                                Text(
                                    stringResource(
                                        when (timer) {
                                            null -> R.string.start_timer
                                            StepTimer.Done -> R.string.restart_timer
                                            else -> R.string.resume_timer
                                        },
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassesBar(
    glasses: GlassesStatus,
    onShowOnGlasses: () -> Unit,
    onHideFromGlasses: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), Alignment.Center) {
            when (glasses) {
                GlassesStatus.NotConnected -> Text(
                    text = stringResource(R.string.glasses_not_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                GlassesStatus.Ready -> Button(onShowOnGlasses, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.show_on_glasses))
                }

                GlassesStatus.Showing -> OutlinedButton(onHideFromGlasses, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.hide_from_glasses))
                }
            }
        }
    }
}
