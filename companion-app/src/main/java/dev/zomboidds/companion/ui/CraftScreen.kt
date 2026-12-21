package dev.zomboidds.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.zomboidds.companion.domain.CommandResult
import dev.zomboidds.companion.domain.Crafting
import dev.zomboidds.companion.domain.Fetched
import dev.zomboidds.companion.domain.RecipeDetails
import dev.zomboidds.companion.domain.missing
import dev.zomboidds.companion.domain.RecipeList
import dev.zomboidds.companion.domain.RecipeSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The game's crafting window on the bottom screen: its recipes as a grid (by default only what you
 * can make now), filtered by category; tap one for what it needs and makes, and Craft.
 * [changes]: anything that changes what's in reach (inventory, containers); the list follows it.
 */
@Composable
fun CraftScreen(crafting: Crafting, iconUrl: (String) -> String, changes: Any?, filter: RecipeFilterState) {
    var list by remember { mutableStateOf<Fetched<RecipeList>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(changes, reload) {
        if (list != null) delay(500) // several changes in a row (a craft, a transfer): ask once
        list = crafting.recipes()
    }
    val show = filter.show
    val search = filter.search
    var searching by rememberSaveable { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(4_000)
            message = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        when (val result = list) {
            null -> LoadingRow("Loading the game's recipes...")
            is Fetched.Failed -> FailedRow(result.reason, "Retry") { reload++ }
            is Fetched.Ready -> {
                val recipes = result.value.recipes
                // A category that has no recipes now has no chip to turn off either.
                val category = filter.category?.takeIf { id -> result.value.categories.any { it.id == id } }
                val hasUnlocked = recipes.any { it.unlocked != null }
                val matching = recipes.filter { (category == null || it.category == category) && matchesSearch(it.name, search) }
                val shown = when (show) {
                    RecipeShow.CAN_MAKE -> matching.filter { it.canCraft }
                    RecipeShow.UNLOCKED -> matching.filter { it.unlocked != false }
                    RecipeShow.ALL -> matching
                }
                Column(verticalArrangement = Arrangement.spacedBy(PaneSpacing)) {
                    if (searching) {
                        SearchBar(search, onClose = { filter.search = ""; searching = false })
                    } else {
                        RecipeFilters("Can make", filter, hasUnlocked, result.value.categories, category, onSearch = { searching = true })
                    }
                    Text(
                        when (show) {
                            RecipeShow.CAN_MAKE -> "You can make ${shown.size} of ${matching.size}"
                            RecipeShow.UNLOCKED -> "You have the skills for ${shown.size} of ${matching.size}"
                            RecipeShow.ALL -> "${shown.size} recipes"
                        },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    message?.let { Text(it, color = ErrorText, style = MaterialTheme.typography.bodySmall) }
                    if (shown.isEmpty()) {
                        Text(
                            if (show == RecipeShow.CAN_MAKE) "Nothing you can make with what's in reach. Turn off \"Can make\" to see the rest."
                            else if (show == RecipeShow.UNLOCKED) "Nothing here you have the skills for. Turn off \"Unlocked\" to see the rest."
                            else if (search.isNotBlank()) "No recipe called \"${search.trim()}\" here."
                            else "No recipes here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = TileMinWidth),
                        // Room to scroll the last rows out from under the search keyboard.
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = if (searching) SearchKeyboardHeight else 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(Gap),
                        verticalArrangement = Arrangement.spacedBy(Gap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(shown, key = { it.id }) { recipe ->
                            RecipeTile(recipe, iconUrl, selected = recipe.id == selectedId, onClick = { selectedId = recipe.id })
                        }
                    }
                }
            }
        }
        if (searching && selectedId == null) {
            SearchKeyboard(search, { filter.search = it }, onDone = { searching = false })
        }
        selectedId?.let { id ->
            RecipePanel(
                crafting, id, iconUrl, changes,
                onCrafted = { failure ->
                    if (failure == null) selectedId = null else message = failure
                },
                onCanCraft = { can ->
                    // It changed while the list stood still (you walked up to a table): ask for the list again.
                    val listed = (list as? Fetched.Ready)?.value?.recipes?.firstOrNull { it.id == id }
                    if (listed != null && listed.canCraft != can) reload++
                },
                onClose = { selectedId = null },
            )
        }
    }
}

/** A recipe like an inventory tile; dimmed when something is missing. */
@Composable
private fun RecipeTile(recipe: RecipeSummary, iconUrl: (String) -> String, selected: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, border = selectedBorder(selected), modifier = Modifier.height(TileHeight)) {
        Column(
            Modifier.fillMaxSize().padding(3.dp).alpha(if (recipe.canCraft) 1f else 0.4f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(TileIcon + 2.dp), contentAlignment = Alignment.Center) {
                GameIcon(recipe.icon, iconUrl, TileIcon)
            }
            Text(recipe.name, style = TileNameStyle, textAlign = TextAlign.Center, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What a recipe needs and makes, and Craft (several at once with − / +). */
@Composable
private fun BoxScope.RecipePanel(
    crafting: Crafting,
    id: String,
    iconUrl: (String) -> String,
    changes: Any?,
    onCrafted: (failure: String?) -> Unit,
    onCanCraft: (Boolean) -> Unit,
    onClose: () -> Unit,
) = BottomPanel(onDismiss = onClose) {
    // Fetched again when what's in reach changes, so the ✓ / ✗ stay true.
    // While a surface or light is missing, every 2 s too: walking to a table changes nothing in reach.
    val details by produceState<Fetched<RecipeDetails>?>(null, id, changes) {
        value = crafting.recipe(id)
        while ((value as? Fetched.Ready)?.value?.blockers.orEmpty().isNotEmpty()) {
            delay(2_000)
            value = crafting.recipe(id)
        }
    }
    val scope = rememberCoroutineScope()
    when (val result = details) {
        null -> LoadingRow("Loading the recipe...")
        is Fetched.Failed -> FailedRow(result.reason, "Close", onClose)
        is Fetched.Ready -> {
            val recipe = result.value
            var count by remember(recipe.id) { mutableIntStateOf(1) }
            val canCraft = recipe.canCraft && recipe.blockers.isEmpty()
            LaunchedEffect(recipe.canCraft) { onCanCraft(recipe.canCraft) }
            RecipeHeader(recipe.icon, recipe.name, recipe, iconUrl, onClose)
            HorizontalDivider()
            RecipeInputs("Ingredients", recipe, iconUrl)
            if (recipe.outputs.isNotEmpty()) {
                RecipeSection("Makes")
                recipe.outputs.forEach { output ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameIcon(output.icon, iconUrl, 26.dp)
                        Text(output.name + amountSuffix(output.amount, output.unit), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            val missing = recipe.missing
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canCraft && recipe.max > 1) {
                    OutlinedButton(onClick = { count = (count - 1).coerceAtLeast(1) }, enabled = count > 1) { Text("−") }
                    Text("$count", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { count = (count + 1).coerceAtMost(recipe.max) }, enabled = count < recipe.max) { Text("+") }
                }
                Button(
                    enabled = canCraft && recipe.max > 0,
                    onClick = {
                        scope.launch {
                            val craft = crafting.craft(recipe.id, count)
                            onCrafted((craft as? CommandResult.Failed)?.let { "${recipe.name}: ${it.reason}" })
                        }
                    },
                ) { Text(if (count > 1) "Craft $count" else "Craft") }
                when {
                    missing.isNotEmpty() -> Text("Missing: " + missing.joinToString(", "), color = Danger,
                        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    recipe.max > 1 -> Text("up to ${recipe.max}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun amountSuffix(amount: Float, unit: String?) = when {
    unit != null -> " ${number(amount)}$unit"
    amount > 1f -> " ×${number(amount)}"
    else -> ""
}
