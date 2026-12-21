package dev.zomboidds.companion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.sp
import dev.zomboidds.companion.domain.DetailRow
import dev.zomboidds.companion.domain.EquipSlot
import dev.zomboidds.companion.domain.InventoryItem
import dev.zomboidds.companion.domain.ItemAction
import dev.zomboidds.companion.domain.ItemMenu
import dev.zomboidds.companion.domain.ItemMenuResult
import dev.zomboidds.companion.domain.MenuOption
import dev.zomboidds.companion.domain.MenuPill
import dev.zomboidds.companion.domain.ItemStack

/** Where a tapped item can be moved: your own containers, then the ones around you. */
internal class MoveTargets(
    /** Your inventory, bags and key ring, without the one the item is in. */
    val yours: List<ContainerView>,
    /** Around you, the one open in the bottom half first ([open]). */
    val around: List<ContainerView>,
    val open: ContainerView? = null,
) {
    val isEmpty: Boolean get() = yours.isEmpty() && around.isEmpty()
}

/** Two columns from this width (the Thor, tablets); one on a narrow phone. */
private val TwoColumnWidth = 480.dp

/**
 * The panel for a tapped item, or for several picked together. Left: where it can go, one tap
 * each. Right: what you can do with it: the game's own menu for it (or the app's own buttons until
 * that's there), and for several, the list of them. Each side scrolls on its own, so a busy
 * kitchen and a long menu don't crowd each other.
 */
@Composable
internal fun BoxScope.ItemPanel(
    stacks: List<ItemStack>,
    iconUrl: (String) -> String,
    /** Null: no game menu for this item. */
    loadMenu: (suspend () -> ItemMenuResult)?,
    /** The app's own buttons, for while the game's menu isn't there. */
    appActions: List<ItemAction>,
    onAction: (ItemAction) -> Unit,
    targets: MoveTargets,
    /** Move there: all of it, or for one stack [count] of its items (null: all). */
    onMoveTo: (target: ContainerView, count: Int?) -> Unit,
    onMenuOption: (menuId: String, optionId: String) -> Unit,
    onClose: () -> Unit,
    /** For picked items: leave one out. */
    onUnpick: ((ItemStack) -> Unit)? = null,
) {
    val item = stacks.first().first
    val key = stacks.map { it.first.id }
    // One stack of several: each target also offers one and half, like the game's Grab one / Grab half.
    val stackSize = stacks.singleOrNull()?.count ?: 0
    // One item: the left column switches between Move to and the game's tooltip lines (Details),
    // which come with its menu.
    val canDetail = stacks.size == 1 && loadMenu != null
    var showDetails by remember(key) { mutableStateOf(false) }
    var loaded by remember(key) { mutableStateOf<ItemMenuResult?>(null) }
    val load = remember(key, loadMenu) {
        loadMenu?.let { menu -> suspend { menu().also { loaded = it } } }
    }
    val hasLeft = !targets.isEmpty || canDetail
    val left: @Composable ColumnScope.() -> Unit = {
        when {
            !canDetail -> MoveColumn(targets, iconUrl, stackSize, onMoveTo)
            targets.isEmpty -> {
                Text("Details", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DetailsList(loaded)
            }
            else -> {
                TwoWaySwitch("Move to", "Details", showDetails) { showDetails = it }
                if (showDetails) DetailsList(loaded) else MoveColumn(targets, iconUrl, stackSize, onMoveTo, label = false)
            }
        }
    }
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = null, indication = null, onClick = onClose),
    )
    Card(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.92f)
        // Taps on the panel stay on the panel.
        .clickable(interactionSource = null, indication = null, onClick = {})) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (stacks.size == 1) Header(stacks.first(), iconUrl, onClose) else GroupHeader(stacks, iconUrl, onClose)
            BoxWithConstraints(Modifier.weight(1f)) {
                if (maxWidth >= TwoColumnWidth) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (hasLeft) {
                            Column(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                left()
                            }
                            VerticalDivider()
                        }
                        Column(Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Actions(item, key, load, appActions, onAction, onMenuOption)
                            onUnpick?.let { PickedList(stacks, iconUrl, it) }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hasLeft) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { left() }
                        HorizontalDivider()
                        Actions(item, key, load, appActions, onAction, onMenuOption)
                        onUnpick?.let { PickedList(stacks, iconUrl, it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(stack: ItemStack, iconUrl: (String) -> String, onClose: () -> Unit) {
    val item = stack.first
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ItemIcon(item, iconUrl, 48.dp)
        Column(Modifier.weight(1f)) {
            Text(itemNameText(item), style = MaterialTheme.typography.titleMedium)
            val details = listOfNotNull(
                equippedLabel(item.equipped),
                item.category,
                item.weight?.let { "weight %.2f".format(it) },
                item.condition?.let { "condition ${(it * 100).toInt()}%" },
                "×${stack.count}".takeIf { stack.count > 1 },
            )
            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            // While it heats: the game's cooking bar. A fluid container: the game's tooltip lines.
            item.cooking?.progress?.let { progress ->
                MeterLine(if (item.cooking.burning) "Burning" else "Cooking", progress, if (item.cooking.burning) Danger else Good, null)
            }
            item.fluid?.let { fluid ->
                val color = fluid.color?.let { (r, g, b) -> Color(r, g, b) } ?: MaterialTheme.colorScheme.primary
                MeterLine(if (fluid.mixture) "Mixture" else fluid.name ?: "Empty", fluid.fraction, color, fluid.amountText())
            }
        }
        TextButton(onClick = onClose) { Text("Close") }
    }
}

/** "Water ▬▬▬── 0.3 / 0.6 L": a label, a meter and an optional value, in the panel's header. */
@Composable
private fun MeterLine(label: String, fraction: Float, color: Color, value: String?) {
    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FillMeter(fraction, color, Modifier.width(120.dp))
        value?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Several items: a few of their icons, how many, and what they weigh together. */
@Composable
private fun GroupHeader(stacks: List<ItemStack>, iconUrl: (String) -> String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            stacks.take(4).forEach { stack -> ItemIcon(stack.first, iconUrl, 36.dp) }
        }
        Column(Modifier.weight(1f)) {
            Text("${stacks.size} items", style = MaterialTheme.typography.titleMedium)
            val weight = stacks.sumOf { stack -> stack.items.sumOf { (it.weight ?: 0f).toDouble() } }
            Text("weight %.2f".format(weight), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onClose) { Text("Close") }
    }
}

/** The picked items, each with a ✕ to leave it out. */
@Composable
private fun ColumnScope.PickedList(stacks: List<ItemStack>, iconUrl: (String) -> String, onUnpick: (ItemStack) -> Unit) {
    HorizontalDivider()
    stacks.forEach { stack ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ItemIcon(stack.first, iconUrl, 28.dp)
            Text(stack.first.name + if (stack.count > 1) " ×${stack.count}" else "", Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            OutlinedButton(onClick = { onUnpick(stack) }, contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(36.dp)) { Text("✕") }
        }
    }
}

/** "Move to": your containers, a divider, then the ones around you (the open one outlined). */
@Composable
private fun ColumnScope.MoveColumn(
    targets: MoveTargets,
    iconUrl: (String) -> String,
    stackSize: Int,
    onMoveTo: (ContainerView, Int?) -> Unit,
    label: Boolean = true,
) {
    if (label) Text("Move to", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    targets.yours.forEach { TargetButton(it, iconUrl, outlined = false, stackSize, onMoveTo) }
    if (targets.yours.isNotEmpty() && targets.around.isNotEmpty()) {
        HorizontalDivider(Modifier.padding(vertical = 2.dp))
    }
    targets.around.forEach { TargetButton(it, iconUrl, outlined = it.id == targets.open?.id, stackSize, onMoveTo) }
}

/** Two halves, the chosen one filled: Move to | Details. */
@Composable
private fun TwoWaySwitch(first: String, second: String, secondOn: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().height(32.dp).clip(shape).border(1.dp, MaterialTheme.colorScheme.outline, shape)) {
        listOf(first to false, second to true).forEachIndexed { index, (text, value) ->
            if (index == 1) VerticalDivider(color = MaterialTheme.colorScheme.outline)
            val on = secondOn == value
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable { onChange(value) },
                contentAlignment = Alignment.Center,
            ) { Text(text, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** The game's tooltip lines for the item, as they come with its menu. */
@Composable
private fun DetailsList(loaded: ItemMenuResult?) {
    when (loaded) {
        null -> LoadingRow("Loading...")
        is ItemMenuResult.Failed -> Text(loaded.reason, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        is ItemMenuResult.Ready -> {
            val rows = loaded.menu.details
            if (rows.isEmpty()) {
                Text("Update the mod from the app's checklist to see the game's details here.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { rows.forEach { DetailLine(it) } }
        }
    }
}

/** The game's red-to-green, in the app's colours. */
internal fun toneColor(tone: Float) = lerp(Danger, Good, tone)

/** "Sharpness ▬▬▬──", "Encumbrance 2.4 (3.0 unequipped)", or a line of text. */
@Composable
private fun DetailLine(row: DetailRow) {
    val tone = row.tone?.let(::toneColor)
    when {
        row.bar != null -> Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(row.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FillMeter(row.bar, tone ?: MaterialTheme.colorScheme.primary, Modifier.width(72.dp))
        }
        row.value != null -> Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The label keeps its words whole; a long value ("2.4 (3.0 unequipped)") wraps instead.
            Text(row.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(row.value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = tone ?: MaterialTheme.colorScheme.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        else -> Text(row.label, Modifier.padding(vertical = 3.dp), style = MaterialTheme.typography.bodySmall,
            color = tone ?: MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * The part amounts a stack of [size] can move besides all of it (the row itself): 1, and half
 * (rounded down, like the game's Grab half) when that's more than 1.
 */
internal fun moveAmounts(size: Int): List<Int> =
    if (size < 2) emptyList() else listOf(1, size / 2).distinct().filter { it in 1 until size }

@Composable
private fun TargetButton(
    target: ContainerView,
    iconUrl: (String) -> String,
    outlined: Boolean,
    stackSize: Int,
    onMoveTo: (ContainerView, Int?) -> Unit,
) {
    Surface(
        onClick = { onMoveTo(target, null) },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (outlined) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth().height(40.dp),
    ) {
        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ContainerIcon(target.container, iconUrl, 24.dp)
            Spacer(Modifier.width(8.dp))
            Text(target.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            // For a stack: one tap moves that many there; the row moves all of it. A 36dp touch area
            // each (not Material's 48) leaves the container's name room to be read.
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                moveAmounts(stackSize).forEach { count ->
                    Surface(
                        onClick = { onMoveTo(target, count) },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.height(26.dp).widthIn(min = 32.dp).semantics { contentDescription = "Move $count to ${target.label}" },
                    ) {
                        Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                            Text("$count", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * What you can do with the item: the game's menu for it (fetched when the panel opens), its main
 * uses as pills on top and the rest below in the game's order. Until it's there, or when the game
 * has none (paused), the app's own buttons.
 */
@Composable
private fun ColumnScope.Actions(
    item: InventoryItem,
    key: Any,
    loadMenu: (suspend () -> ItemMenuResult)?,
    appActions: List<ItemAction>,
    onAction: (ItemAction) -> Unit,
    onMenuOption: (menuId: String, optionId: String) -> Unit,
) {
    if (loadMenu == null) {
        AppActions(item, appActions, onAction)
        return
    }
    LoadingGameMenu(
        key = key, load = loadMenu, onSelect = onMenuOption,
        untilReady = { AppActions(item, appActions, onAction) },
    ) { menu, select ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val (pills, rest) = menu.options.partition { it.pill != null }
            // The game leaves Drop out while a controller is in use (the Thor): then the app's.
            val appDrop = ItemAction.DROP.takeIf { it in appActions && pills.none { p -> p.pill == MenuPill.DROP } }
            Pills(menu, pills, select) {
                if (appDrop != null) OutlinedButton(onClick = { onAction(appDrop) }) { Text(label(appDrop, item)) }
            }
            if (rest.isNotEmpty()) {
                if (pills.isNotEmpty() || appDrop != null) HorizontalDivider()
                GameMenu(menu, select, top = rest)
            }
        }
    }
}

/** The app's own buttons (equip, wear, drop, ...), for when the game's menu isn't there. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppActions(item: InventoryItem, actions: List<ItemAction>, onAction: (ItemAction) -> Unit) {
    if (actions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEach { action ->
            if (action == ItemAction.DROP) {
                OutlinedButton(onClick = { onAction(action) }) { Text(label(action, item)) }
            } else {
                Button(onClick = { onAction(action) }) { Text(label(action, item)) }
            }
        }
    }
}

/**
 * The item's main uses from the game's menu, with the game's names, Drop last ([last] after it).
 * A pill with a submenu (Eat, Apply Bandage, Attach) unfolds the game's choices below the pills.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pills(menu: ItemMenu, pills: List<MenuOption>, onSelect: (optionId: String) -> Unit, last: @Composable () -> Unit) {
    var path by remember(menu.menuId) { mutableStateOf(listOf<MenuOption>()) }
    val (drops, uses) = pills.partition { it.pill == MenuPill.DROP }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        uses.forEach { pill ->
            val open = path.firstOrNull()?.id == pill.id
            Pill(pill, open, outlined = false) {
                when {
                    open -> path = emptyList()
                    pill.children.isNotEmpty() -> path = listOf(pill)
                    else -> onSelect(pill.id)
                }
            }
        }
        drops.forEach { pill -> Pill(pill, open = false, outlined = true) { onSelect(pill.id) } }
        last()
    }
    val choices = path.lastOrNull()?.children ?: return
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (path.size > 1) {
                TextButton(onClick = { path = path.dropLast(1) }) { Text("‹ " + path.joinToString(" › ") { it.name }) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { choice ->
                    Pill(choice, open = false, outlined = true) {
                        if (choice.children.isNotEmpty()) path = path + choice else onSelect(choice.id)
                    }
                }
            }
            // A greyed choice can't be tapped: show the game's reason.
            choices.firstNotNullOfOrNull { choice -> choice.tooltip?.takeIf { !choice.enabled } }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Pill(option: MenuOption, open: Boolean, outlined: Boolean, onClick: () -> Unit) {
    val text = when {
        option.children.isEmpty() -> option.name
        open -> option.name + " ▾"
        else -> option.name + " ›"
    }
    if (outlined) {
        OutlinedButton(onClick = onClick, enabled = option.enabled) { Text(text) }
    } else {
        Button(onClick = onClick, enabled = option.enabled) { Text(text) }
    }
}

private fun label(action: ItemAction, item: InventoryItem) = when (action) {
    ItemAction.EQUIP_PRIMARY -> "Main hand"
    ItemAction.EQUIP_SECONDARY -> "Off hand"
    ItemAction.EQUIP_BOTH -> "Both hands"
    ItemAction.WEAR -> "Wear"
    ItemAction.UNEQUIP -> if (item.equipped == EquipSlot.WORN) "Take off" else "Unequip"
    ItemAction.DROP -> "Drop"
}
