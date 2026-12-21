package dev.zomboidds.companion.domain

/**
 * The two small windows of a vehicle's dashboard: air conditioning and heater, and the lightbar's
 * siren and lights. The game opens one at a time ([GameEvent.ShowCarControls]); the card reads it
 * with [carControls] and works it with [setCarControl], each control what the game's window does.
 */
interface CarControls {
    /** The one the game opened, or [CarControlsState.Gone] once the player got out. Never throws. */
    suspend fun carControls(): Fetched<CarControlsState>

    suspend fun setCarControl(control: CarControl): CommandResult

    /** The card closed: the game forgets it. */
    suspend fun closeCarControls()
}

sealed interface CarControl {
    /** The AC's knob, turned to one of its marks. */
    data class Temperature(val value: Int) : CarControl

    /** The AC's Turn on / Turn off. */
    data object Toggle : CarControl

    /** A siren: its place in [CarControlsState.Lightbar.sirens]. */
    data class Siren(val mode: Int) : CarControl

    /** The lights: one of [CarControlsState.Lightbar.lightModes]. */
    data class Lights(val mode: Int) : CarControl
}

sealed interface CarControlsState {
    data object Gone : CarControlsState

    /** [powered]: Turn on works (engine running or key in). [info] says why not, [warning] that a window is open: the game's own lines. */
    data class Climate(
        val on: Boolean,
        val powered: Boolean,
        val temperature: Int,
        val icon: String?,
        val knobArt: String?,
        val dial: Knob,
        val info: String? = null,
        val warning: String? = null,
    ) : CarControlsState

    /** [siren] and [lights] are what's on now (0 = Standby, Off). */
    data class Lightbar(
        val name: String,
        val icon: String?,
        val siren: Int,
        val lights: Int,
        val sirens: List<String>,
        val lightModes: List<Int>,
    ) : CarControlsState
}

/** "STANDBY" as the game's window writes it → "Standby"; a name with small letters stays as it is. */
internal fun calmCase(text: String) =
    if (text.any(Char::isLowerCase)) text else text.lowercase().replaceFirstChar(Char::uppercase)

/** "+15", "0", "-8": a temperature on the AC's dial. */
fun signed(value: Int) = if (value > 0) "+$value" else "$value"
