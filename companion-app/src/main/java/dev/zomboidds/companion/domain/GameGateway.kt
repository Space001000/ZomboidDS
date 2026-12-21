package dev.zomboidds.companion.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * The app's view of the game. The UI only talks to this interface; how the data gets here
 * (WebSocket to the mod, fake data for previews, ...) is an implementation detail.
 */
interface GameGateway : ItemActions, GameControls, Crafting, Building, Tailoring, Devices, Ovens, Mechanics, CarControls, GameWindows, PrintMediaReader {
    val state: StateFlow<GameState>
    val connection: StateFlow<ConnectionStatus>

    /** One-off requests from the game, e.g. "show this container". Not replayed; missed ones are gone. */
    val events: Flow<GameEvent>

    /** Starts connecting (and reconnecting) until [scope] is cancelled. Calling it again is a no-op. */
    fun start(scope: CoroutineScope)

    /** Where to load an item icon from, e.g. for "Item_Axe". */
    fun iconUrl(icon: String): String

    /**
     * Any command by name, with its reply's `data` (for tools that don't need their own model,
     * like the development builds' test kits). Never throws.
     */
    suspend fun command(name: String, args: JsonObject): Fetched<JsonElement?>
}

/** What the app can ask of the game itself. */
interface GameControls {
    /** Presses the game's own speed button. Never throws. */
    suspend fun setSpeed(speed: GameSpeed): CommandResult

    /** Runs a Command deck command ([DeckCommand.id]), like its key binding in the game. Never throws. */
    suspend fun runDeckCommand(id: String): CommandResult

    /** Draws a hotbar slot's item ([HotbarSlot.slot]), like the hotbar's key; the one in hand is put away. */
    suspend fun drawHotbarSlot(slot: Int): CommandResult

    /** Plays an emote of the game's emote wheel ([Emote.id]), as the wheel does. Never throws. */
    suspend fun playEmote(id: String): CommandResult

    /** Puts away what's in a hand ([secondary] or the primary), as the game's Unequip. Never throws. */
    suspend fun putAwayHand(secondary: Boolean): CommandResult

    /** Sets the alarm of the player's watch or clock, as the game's alarm dialog does. */
    suspend fun setAlarm(hour: Int, minute: Int, on: Boolean): CommandResult

    /**
     * Whether the app shows "Here": while on, the game keeps [GameState.here] up to date as the
     * player moves (the game's world menu, what the controller's interact button opens). Call with
     * true every few seconds while shown (it expires), false when hidden. Options run with
     * [ItemActions.selectMenuOption]. Fire and forget.
     */
    fun watchHere(on: Boolean)

    /** The game's treatment menu for a body part ([BodyPartStatus.id]). Never throws. */
    suspend fun bodyPartMenu(partId: String): ItemMenuResult

    /** The haircut or beard menu of the game's Info tab (its Change buttons). Never throws. */
    suspend fun styleMenu(kind: StyleKind): ItemMenuResult
}

sealed interface GameEvent {
    /**
     * The player asked the game for its inventory (e.g. the controller's Loot/Inventory button);
     * the mod kept the game's window closed so the app can show it. [containerId] is the container
     * the game would have opened.
     */
    data class ShowInventory(val containerId: String?) : GameEvent

    /** The player chose Inspect on a garment in the game: the app shows its garment panel. */
    data class ShowGarment(val itemId: Long) : GameEvent

    /** Device Options in the game: the device panel (read it with [Devices.deviceState]). */
    data object ShowDevice : GameEvent

    /** The game opened an oven's or microwave's settings: show it in the oven panel. */
    data object ShowOven : GameEvent

    /** Vehicle Mechanics on a car: show its parts (see [Mechanics]). */
    data object ShowMechanics : GameEvent

    /** AC/Heater or the lightbar on a vehicle's dashboard: show its card (see [CarControls]). */
    data object ShowCarControls : GameEvent

    /** One of the game's yes/no questions: show it as a card (read it with [GameWindows.question]). */
    data class ShowQuestion(val id: Long) : GameEvent

    /** One of the game's info windows (a generator's, a plant's): show it as a card. */
    data object ShowInfo : GameEvent

    /** "Set Alarm" on a clock in the game: the Deck's alarm panel, for that clock. */
    data object ShowAlarm : GameEvent

    /** A newspaper, magazine or flyer was read: show it in the reader. */
    data object ShowPrint : GameEvent
}
