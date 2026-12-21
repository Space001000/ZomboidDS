package dev.zomboidds.companion.domain

import kotlin.math.hypot

/**
 * The game's Vehicle Mechanics window: a car's parts with their condition, and per part its details
 * and right-click menu. The game opens one car at a time ([GameEvent.ShowMechanics]); an option of
 * [mechanicsPart]'s menu is run with [ItemActions.selectMenuOption].
 */
interface Mechanics {
    /** The car the game opened, or [CarState.gone] once the player walked away. Never throws. */
    suspend fun mechanicsState(): Fetched<CarState>

    suspend fun mechanicsPart(partId: String): Fetched<PartDetails>

    /** The panel closed: the game closes the hood it opened for it. */
    suspend fun closeMechanics()
}

/**
 * [type] is the game's class of car (Standard, Heavy-Duty, Sports); [condition] the overall one,
 * 0-100; [power] in hp, null without an engine. [picture] is null when the game has none of this car
 * (most cars from mods). [results] counts the finished jobs; [succeeded] is how the last one went.
 */
data class CarState(
    val gone: Boolean = false,
    val name: String = "",
    val type: String? = null,
    val condition: Float = 0f,
    val weight: Int? = null,
    val power: Int? = null,
    val categories: List<PartCategory> = emptyList(),
    val picture: CarPicture? = null,
    val job: CarJob? = null,
    val results: Int = 0,
    val succeeded: Boolean = false,
) {
    fun part(id: String): CarPart? = categories.firstNotNullOfOrNull { c -> c.parts.firstOrNull { it.id == id } }
}

data class PartCategory(val name: String, val parts: List<CarPart>)

/** [condition] 0-100 (0 when [missing]); [left] what's in the battery or the tank, 0-100. */
data class CarPart(val id: String, val name: String, val icon: String?, val condition: Int, val missing: Boolean, val left: Int?)

/** What the player is doing (the window's progress bar), 0-1. */
data class CarJob(val name: String, val progress: Float)

/** The game's picture of the car: the outline, and per part white images to colour by condition. */
data class CarPicture(val base: String, val parts: List<PicturePart>) {
    /**
     * The part a tap at ([x], [y]) in the picture means: the one it's in or, as doors, windows and
     * tires are thin strips, the nearest within [reach]. All in the picture's pixels.
     */
    fun partAt(x: Float, y: Float, reach: Float): String? = parts
        .mapNotNull { part -> part.box?.let { part.id to it.distanceTo(x, y) } }
        .minByOrNull { it.second }?.takeIf { it.second <= reach }?.first
}

data class PicturePart(val id: String, val images: List<String>, val condition: Int, val missing: Boolean, val box: PartBox?)

data class PartBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun distanceTo(x: Float, y: Float): Float =
        hypot(maxOf(left - x, 0f, x - right), maxOf(top - y, 0f, y - bottom))
}

/** A line of the game's text; [tone] from its bad colour (0) to its good one (1), null for plain text. */
data class ToneLine(val text: String, val tone: Float? = null)

/**
 * What the window shows for a part: [details] ("Tire Pressure: 12 / 35"), [info] (its Part Info
 * text) and its [menu]; without one, [reason] says why.
 */
data class PartDetails(
    val id: String,
    val details: List<ToneLine>,
    val info: List<ToneLine>,
    val menu: PartMenu?,
    val reason: String?,
)

data class PartMenu(val menuId: String, val actions: List<PartAction>)

/**
 * Something to do with a part: a button ([choices] empty) or a list to pick from (Install: what
 * you have that fits; Repair: with what). [needs] is what it takes, from the game's tooltip.
 */
data class PartAction(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val needs: List<ToneLine> = emptyList(),
    val choices: List<PartChoice> = emptyList(),
)

/** One thing to pick. [condition] 0-100 for an item with one; [lacking]: you have none of it. */
data class PartChoice(
    val id: String,
    val name: String,
    val icon: String?,
    val condition: Int?,
    val enabled: Boolean,
    val lacking: Boolean,
    val needs: List<ToneLine>,
)

/** A menu option as the game sends it, before [partActions] makes it something to tap. */
data class PartOption(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val icon: String? = null,
    val lines: List<ToneLine> = emptyList(),
    val children: List<PartOption> = emptyList(),
)

private val CONDITION = Regex("""^(.*) \((\d+)%\)$""")

/**
 * The part's menu as buttons and flat lists: Install's submenus (a kind of tire, then each one you
 * have) become one list of choices. What every choice needs is said once, on the action.
 */
fun partActions(options: List<PartOption>): List<PartAction> = options.map { option ->
    if (option.children.isEmpty()) {
        PartAction(option.id, option.name, option.enabled, option.lines)
    } else {
        // (kind, choice): a kind you have none of is a choice of its own, greyed.
        val leaves = option.children.flatMap { kind -> kind.children.ifEmpty { listOf(kind) }.map { kind to it } }
        // "Tire - Regular 1/1" only repeats what the row already is.
        fun own(kind: PartOption, line: ToneLine) = line.text.startsWith(kind.name)
        val lines = leaves.map { (kind, leaf) -> leaf.lines.filterNot { own(kind, it) } }
        val shared = lines.first().filter { line -> lines.all { line in it } }
        val choices = leaves.mapIndexed { i, (kind, leaf) ->
            val named = CONDITION.matchEntire(leaf.name)
            PartChoice(
                id = leaf.id,
                name = named?.groupValues?.get(1) ?: leaf.name,
                icon = leaf.icon ?: kind.icon,
                condition = named?.groupValues?.get(2)?.toInt(),
                enabled = leaf.enabled,
                lacking = !leaf.enabled && leaf.lines.any { own(kind, it) && it.tone == 0f },
                needs = lines[i] - shared.toSet(),
            )
        }
        PartAction(option.id, option.name, option.enabled, shared, choices.sortedByDescending { it.enabled })
    }
}
