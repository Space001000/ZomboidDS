package dev.zomboidds.companion.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.zomboidds.companion.domain.CarJob
import dev.zomboidds.companion.domain.CarPart
import dev.zomboidds.companion.domain.CarPicture
import dev.zomboidds.companion.domain.CarState
import dev.zomboidds.companion.domain.CommandResult
import dev.zomboidds.companion.domain.Fetched
import dev.zomboidds.companion.domain.GameSpeed
import dev.zomboidds.companion.domain.ItemActions
import dev.zomboidds.companion.domain.Mechanics
import dev.zomboidds.companion.domain.PartAction
import dev.zomboidds.companion.domain.PartCategory
import dev.zomboidds.companion.domain.PartChoice
import dev.zomboidds.companion.domain.PartDetails
import dev.zomboidds.companion.domain.TimeState
import dev.zomboidds.companion.domain.ToneLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The game's car pictures are all 263 x 600, with the drawing in this part of it.
private const val PIC_WIDTH = 263
private const val PIC_HEIGHT = 600
private const val ART_LEFT = 7
private const val ART_TOP = 45
private const val ART_WIDTH = 253
private const val ART_HEIGHT = 513

/** The picture's scale in dp per pixel, unless the panel has less height (or it would crowd the list). */
private const val MAX_SCALE = 0.723f

/** How far from a part a tap still picks it, in the picture's pixels. */
private const val TAP_REACH = 30f

/** How long Success or Failure stays. */
private const val RESULT_MS = 3_000L

/** How often to ask while another tab is shown: within the 5 s after which the game takes it as closed. */
private const val HIDDEN_MS = 1_500L

/**
 * The game's Vehicle Mechanics window: the car's picture on the left, its parts coloured by
 * condition, and beside it the list of all parts, or the chosen one with its details and what you
 * can do with it. Tap a part in the list or on the car. A car the game has no picture of gets the
 * list in two columns. Closes when the game says it's gone (more than 6 tiles away).
 *
 * It lives on the Here tab: on another tab it isn't [visible], but it stays open in the game (it
 * keeps asking, or the game would take it as closed) and comes back on the same part.
 */
@Composable
internal fun BoxScope.MechanicsPanel(
    mechanics: Mechanics,
    actions: ItemActions,
    iconUrl: (String) -> String,
    /** Anything that changes what the player has at hand (inventory, containers). */
    changes: Any?,
    time: TimeState?,
    visible: Boolean,
    onSpeed: (GameSpeed) -> Unit,
    onClose: () -> Unit,
) {
    var car by remember { mutableStateOf<Fetched<CarState>?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { mechanics.closeMechanics() }
        onClose()
    }
    LaunchedEffect(reload, visible) {
        while (true) {
            val fetched = mechanics.mechanicsState()
            if (fetched is Fetched.Ready && fetched.value.gone) {
                onClose()
                return@LaunchedEffect
            }
            if (fetched is Fetched.Ready || car !is Fetched.Ready) car = fetched
            delay(if (!visible) HIDDEN_MS else if ((fetched as? Fetched.Ready)?.value?.job != null) 250 else 500)
        }
    }
    var message by rememberTransientMessage()
    val list = rememberLazyListState()
    if (!visible) return

    SheetPanel(onDismiss = close) {
        when (val result = car) {
            null -> LoadingRow("Looking at the vehicle...")
            is Fetched.Failed -> FailedRow(result.reason, "Close", close)
            is Fetched.Ready -> {
                val c = result.value
                var noPicture by remember(c.picture?.base) { mutableStateOf(c.picture == null) }
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (c.picture != null && !noPicture) {
                        CarView(c.picture, selected, iconUrl, onTap = { selected = it }, onMissing = { noPicture = true })
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        JobBar(c)
                        // To wait it out, as while exercising.
                        if (c.job != null && time?.speed != null && time.canChange) SpeedSteps(time.speed, onSpeed)
                        message?.let { Text(it, color = ErrorText, style = MaterialTheme.typography.bodySmall) }
                        val part = selected?.let(c::part)
                        if (part == null) {
                            CarHeader(c, close)
                            PartsList(c.categories, columns = if (noPicture) 2 else 1, list, iconUrl) { selected = it }
                        } else {
                            key(part.id) {
                                PartView(
                                    part, c, iconUrl, changes to reload, time, onUnpause = { onSpeed(GameSpeed.PLAY) },
                                    load = { mechanics.mechanicsPart(part.id) },
                                    onBack = { selected = null },
                                    onSelect = { menuId, optionId ->
                                        scope.launch {
                                            val chosen = actions.selectMenuOption(menuId, optionId)
                                            if (chosen is CommandResult.Failed) message = chosen.reason
                                            reload++
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 0-100 as the game colours it, from bad to good. */
private fun conditionColor(condition: Int) = toneColor(condition / 100f)

/**
 * The game's picture of the car, front up: each part in its condition's colour (one that's missing
 * or almost gone blinks, as in the game's window), the chosen one framed.
 */
@Composable
private fun CarView(picture: CarPicture, selected: String?, iconUrl: (String) -> String, onTap: (String) -> Unit, onMissing: () -> Unit) {
    val blink = rememberInfiniteTransition(label = "blink").animateFloat(
        0.9f, 0.1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "blink",
    )
    val shown by rememberUpdatedState(picture)
    val tap by rememberUpdatedState(onTap)
    BoxWithConstraints(Modifier.fillMaxHeight()) {
        val scale = minOf(MAX_SCALE, maxHeight.value / ART_HEIGHT)
        Box(
            Modifier.size((ART_WIDTH * scale).dp, (ART_HEIGHT * scale).dp).clipToBounds().pointerInput(scale) {
                detectTapGestures { at ->
                    val perPixel = scale * density
                    shown.partAt(at.x / perPixel + ART_LEFT, at.y / perPixel + ART_TOP, TAP_REACH)?.let(tap)
                }
            },
        ) {
            Box(
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset((-ART_LEFT * scale).dp, (-ART_TOP * scale).dp)
                    .size((PIC_WIDTH * scale).dp, (PIC_HEIGHT * scale).dp),
            ) {
                AsyncImage(iconUrl(picture.base), contentDescription = null, contentScale = ContentScale.FillBounds,
                    onError = { onMissing() }, modifier = Modifier.fillMaxSize())
                picture.parts.forEach { part ->
                    val blinking = part.missing || part.condition < 10
                    // No box to frame (the headlights): the part itself turns white.
                    val color = if (part.id == selected && part.box == null) Color.White else conditionColor(part.condition)
                    part.images.forEach { image -> PartImage(iconUrl(image), color, if (blinking) blink else null) }
                }
                picture.parts.firstOrNull { it.id == selected }?.box?.let { box ->
                    val margin = 4
                    Box(
                        Modifier.offset(((box.left - margin) * scale).dp, ((box.top - margin) * scale).dp)
                            .size(((box.right - box.left + 2 * margin) * scale).dp, ((box.bottom - box.top + 2 * margin) * scale).dp)
                            .border(2.dp, Color.White, RoundedCornerShape(5.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun PartImage(url: String, color: Color, blink: State<Float>?) {
    AsyncImage(url, contentDescription = null, contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(color, BlendMode.SrcIn),
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = blink?.value ?: 0.9f })
}

/** The window's bar: the job with its progress, then for a moment how it went. */
@Composable
private fun JobBar(car: CarState) {
    val seen = remember { mutableIntStateOf(car.results) }
    var flash by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(car.results) {
        if (car.results != seen.intValue) {
            seen.intValue = car.results
            flash = car.succeeded
            delay(RESULT_MS)
            flash = null
        }
    }
    val job = car.job ?: flash?.let { CarJob(if (it) "Success" else "Failure", 1f) } ?: return
    val color = if (car.job != null) MaterialTheme.colorScheme.primary else if (flash == true) Good else Danger
    Box(
        Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth(job.progress.coerceIn(0f, 1f)).fillMaxHeight().background(color.copy(alpha = 0.45f)))
        Text(job.name, Modifier.align(Alignment.Center).padding(horizontal = 8.dp), style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CarHeader(car: CarState, onClose: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(car.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(car.type, car.weight?.let { "Weight $it" }, car.power?.let { "$it hp" }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Overall condition", style = MaterialTheme.typography.bodySmall, color = muted)
                val condition = car.condition.toInt()
                Text("$condition%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = conditionColor(condition))
            }
        }
        TextButton(onClick = onClose) { Text("Close") }
    }
}

@Composable
private fun PartsList(categories: List<PartCategory>, columns: Int, state: LazyListState, iconUrl: (String) -> String, onSelect: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        categories.forEach { category ->
            item {
                Text(category.name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            items(category.parts.chunked(columns)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { part -> PartRow(part, iconUrl, Modifier.weight(1f)) { onSelect(part.id) } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PartRow(part: CarPart, iconUrl: (String) -> String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(42.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GameIcon(part.icon, iconUrl, 24.dp) // without one its space stays, so the names line up
        Text(part.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        part.left?.let { Text("$it% left", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        ConditionText(part)
    }
}

@Composable
private fun ConditionText(part: CarPart) {
    Text(
        if (part.missing) "Missing" else "${part.condition}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
        color = if (part.missing) Danger else conditionColor(part.condition), maxLines = 1,
    )
}

/**
 * One part: its details, then each thing to do with it, with what that needs beside it (the game
 * says it when you point at the option). Asked again when the part, a job or what's at hand changes.
 */
@Composable
private fun PartView(
    part: CarPart,
    car: CarState,
    iconUrl: (String) -> String,
    changes: Any?,
    time: TimeState?,
    onUnpause: () -> Unit,
    load: suspend () -> Fetched<PartDetails>,
    onBack: () -> Unit,
    onSelect: (menuId: String, optionId: String) -> Unit,
) {
    val paused = time?.speed == GameSpeed.PAUSED
    var details by remember { mutableStateOf<Fetched<PartDetails>?>(null) }
    LaunchedEffect(part, car.job == null, car.results, changes, paused) {
        if (details != null) delay(150) // several changes in a row (a job ends, its item moves): ask once
        val fetched = load()
        if (fetched is Fetched.Ready || details !is Fetched.Ready) details = fetched
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        part.icon?.let { GameIcon(it, iconUrl, 36.dp) }
        Column(Modifier.weight(1f)) {
            Text(part.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!part.missing) Text("Condition", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ConditionText(part)
            }
        }
        TextButton(onClick = onBack) { Text("Back") }
    }
    HorizontalDivider()
    when (val result = details) {
        null -> LoadingRow("Looking at it...")
        is Fetched.Failed -> FailedRow(result.reason, "Back", onBack)
        is Fetched.Ready -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val d = result.value
            Column { d.details.forEach { DetailText(it) } }
            if (d.details.isNotEmpty()) HorizontalDivider()
            val menu = d.menu
            when {
                paused -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (time.gameMenuOpen) "Close the game's menu, then unpause to work on it" else "Unpause to work on it",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (time.canChange && !time.gameMenuOpen) TextButton(onClick = onUnpause) { Text("Unpause") }
                }
                menu == null -> Text(d.reason ?: "Nothing to do here", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> menu.actions.forEach { action ->
                    if (action.choices.isEmpty()) {
                        ActionRow(action) { onSelect(menu.menuId, action.id) }
                    } else {
                        ChoiceList(action, iconUrl) { onSelect(menu.menuId, it) }
                    }
                }
            }
            if (d.info.isNotEmpty()) {
                Text(d.info.joinToString(" ") { it.text }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "Tire Pressure   12 / 35", or a line that isn't a value as it is. */
@Composable
private fun DetailText(line: ToneLine) {
    val at = line.text.indexOf(": ")
    val color = line.tone?.let(::toneColor) ?: MaterialTheme.colorScheme.onSurface
    Row(Modifier.heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (at > 0) {
            Text(line.text.substring(0, at), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line.text.substring(at + 2), style = MaterialTheme.typography.bodySmall, color = color)
        } else {
            Text(line.text, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
private fun ActionRow(action: PartAction, onClick: () -> Unit) {
    Row(Modifier.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onClick, enabled = action.enabled) { Text(action.name) }
        Needs(action.needs, Modifier.weight(1f))
    }
}

/** Install or Repair: what it needs and the chances, then each thing you could use; those you have first. */
@Composable
private fun ChoiceList(action: PartAction, iconUrl: (String) -> String, onSelect: (optionId: String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(action.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Needs(action.needs, Modifier.padding(bottom = 2.dp))
        action.choices.forEach { ChoiceRow(it, iconUrl) { onSelect(it.id) } }
    }
}

@Composable
private fun ChoiceRow(choice: PartChoice, iconUrl: (String) -> String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 42.dp).alpha(if (choice.enabled) 1f else 0.5f).clip(RoundedCornerShape(8.dp))
            .background(if (choice.enabled) colors.primaryContainer else colors.surfaceContainerHighest)
            .clickable(enabled = choice.enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choice.icon?.let { GameIcon(it, iconUrl, 24.dp) }
        Column(Modifier.weight(1f)) {
            Text(choice.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Needs(choice.needs)
        }
        choice.condition?.let {
            Text("$it%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = conditionColor(it))
        }
        if (choice.lacking) Text("None in reach", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

private val COUNT = Regex("""^(.*) (\d+)/(\d+)$""")

/** What an action takes, as the game's tooltip says it: have it (✓) or not (✗), skill, chances. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Needs(lines: List<ToneLine>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            val count = COUNT.matchEntire(line.text)
            // One of something: the mark says it all. More, or a skill level: the numbers stay.
            val text = count?.takeIf { it.groupValues[3] == "1" && !it.groupValues[1].contains(':') }?.groupValues?.get(1) ?: line.text
            val (mark, color) = when (line.tone) {
                null -> "" to MaterialTheme.colorScheme.onSurfaceVariant
                0f -> (if (count != null) "✗ " else "") to Danger
                1f -> (if (count != null) "✓ " else "") to Good
                else -> "" to if (count != null) Caution else toneColor(line.tone)
            }
            Text(mark + text, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}
