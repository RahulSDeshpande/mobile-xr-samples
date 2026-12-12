package dev.mise.cook

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * @param amount null for things used to taste.
 * @param keywords what a cook may call it out loud, singular.
 */
data class Ingredient(val name: String, val amount: String?, val keywords: List<String>)

/** [label] tells timers apart once several are running. */
data class TimerSpec(val label: String, val duration: Duration)

/** [text] has to be read in a glance while holding a knife, so it stays under about 90 characters. */
data class Step(val text: String, val timer: TimerSpec? = null)

data class Recipe(
    val id: String,
    val title: String,
    val serves: Int,
    val totalMinutes: Int,
    val ingredients: List<Ingredient>,
    val steps: List<Step>,
)

val Recipes = listOf(
    Recipe(
        id = "tomato-butter-pasta",
        title = "Tomato butter pasta",
        serves = 2,
        totalMinutes = 25,
        ingredients = listOf(
            Ingredient("Spaghetti", "200 g", listOf("spaghetti", "pasta")),
            Ingredient("Butter", "50 g", listOf("butter")),
            Ingredient("Cherry tomatoes", "400 g", listOf("tomato")),
            Ingredient("Garlic", "3 cloves", listOf("garlic", "clove")),
            Ingredient("Parmesan", "30 g", listOf("parmesan", "cheese")),
            Ingredient("Salt", null, listOf("salt")),
        ),
        steps = listOf(
            Step("Bring a large pot of salted water to the boil."),
            Step("Halve the tomatoes. Slice the garlic."),
            Step("Melt half the butter. Soften the garlic over a low heat.", TimerSpec("Garlic", 2.minutes)),
            Step("Add the tomatoes and a pinch of salt. Let them burst.", TimerSpec("Tomatoes", 10.minutes)),
            Step("Boil the spaghetti until just firm.", TimerSpec("Pasta", 9.minutes)),
            Step("Save a mug of pasta water, then drain."),
            Step("Toss the pasta, sauce and remaining butter. Loosen with pasta water."),
            Step("Grate over the parmesan and serve."),
        ),
    ),
    Recipe(
        id = "miso-salmon",
        title = "Miso salmon and rice",
        serves = 2,
        totalMinutes = 30,
        ingredients = listOf(
            Ingredient("Salmon fillets", "2", listOf("salmon", "fillet", "fish")),
            Ingredient("White miso", "2 tablespoons", listOf("miso")),
            Ingredient("Honey", "1 tablespoon", listOf("honey")),
            Ingredient("Soy sauce", "1 tablespoon", listOf("soy")),
            Ingredient("Short-grain rice", "150 g", listOf("rice")),
            Ingredient("Cucumber", "half", listOf("cucumber")),
        ),
        steps = listOf(
            Step("Heat the grill to high. Line a tray with foil."),
            Step("Rinse the rice until the water runs clear."),
            Step("Simmer the rice, covered, with 200 ml water.", TimerSpec("Rice", 12.minutes)),
            Step("Stir the miso, honey and soy together. Brush over the salmon."),
            Step("Grill the salmon until the edges char.", TimerSpec("Salmon", 8.minutes)),
            Step("Take the rice off the heat. Rest it with the lid on.", TimerSpec("Resting rice", 5.minutes)),
            Step("Slice the cucumber. Serve the salmon over the rice."),
        ),
    ),
    Recipe(
        id = "soft-eggs",
        title = "Soft eggs on toast",
        serves = 1,
        totalMinutes = 10,
        ingredients = listOf(
            Ingredient("Eggs", "2", listOf("egg")),
            Ingredient("Sourdough", "2 slices", listOf("sourdough", "bread", "toast", "slice")),
            Ingredient("Butter", "10 g", listOf("butter")),
            Ingredient("Chilli flakes", null, listOf("chilli", "flake")),
        ),
        steps = listOf(
            Step("Bring a small pan of water to a rolling boil."),
            Step("Lower in the eggs straight from the fridge.", TimerSpec("Eggs", 7.minutes)),
            Step("Toast the bread and butter it."),
            Step("Cool the eggs in cold water.", TimerSpec("Cooling", 1.minutes)),
            Step("Peel, tear over the toast, finish with chilli flakes."),
        ),
    ),
)
