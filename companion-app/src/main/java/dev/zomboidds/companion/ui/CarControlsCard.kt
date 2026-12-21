package dev.zomboidds.companion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.zomboidds.companion.domain.CarControl
import dev.zomboidds.companion.domain.CarControls
import dev.zomboidds.companion.domain.CarControlsState
import dev.zomboidds.companion.domain.CommandResult
import dev.zomboidds.companion.domain.Fetched
import dev.zomboidds.companion.domain.signed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * AC/Heater or the lightbar, as a small card over the Vehicle tab. The AC has the game's own dial,
 * like the oven's; siren and lights are buttons, one tap each, as you use them while driving. Reads
 * the vehicle twice a second; closes when the game says it's gone (you got out).
 */
@Composable
internal fun BoxScope.CarControlsCard(car: CarControls, iconUrl: (String) -> String, onClose: () -> Unit) {
    var read by remember { mutableStateOf<Fetched<CarControlsState>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { car.closeCarControls() }
        onClose()
    }
    LaunchedEffect(reload) {
        while (true) {
            val fetched = car.carControls()
            if (fetched is Fetched.Ready && fetched.value == CarControlsState.Gone) {
                onClose()
                return@LaunchedEffect
            }
            if (fetched is Fetched.Ready || read !is Fetched.Ready) read = fetched
            delay(500)
        }
    }
    var message by rememberTransientMessage()
    val act: (CarControl) -> Unit = { control ->
        scope.launch {
            val result = car.setCarControl(control)
            if (result is CommandResult.Failed) message = result.reason
            reload++
        }
    }
    val state = (read as? Fetched.Ready)?.value
    val width = if (state is CarControlsState.Lightbar) 460.dp else 360.dp
    DimmedCard(Modifier.align(Alignment.Center), maxWidth = width, onDismiss = close) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (state) {
                is CarControlsState.Climate -> Climate(state, iconUrl, act, close)
                is CarControlsState.Lightbar -> Lightbar(state, iconUrl, act, close)
                else -> when (val result = read) {
                    is Fetched.Failed -> FailedRow(result.reason, "Close", close)
                    else -> LoadingRow("Reading the vehicle...")
                }
            }
            message?.let { Text(it, color = ErrorText, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun CardHeader(icon: String?, name: String, status: String, iconUrl: (String) -> String, onClose: () -> Unit, button: @Composable () -> Unit = {}) {
    Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GameIcon(icon, iconUrl, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        button()
        TextButton(onClick = onClose) { Text("Close") }
    }
}

@Composable
private fun Climate(c: CarControlsState.Climate, iconUrl: (String) -> String, act: (CarControl) -> Unit, onClose: () -> Unit) {
    var pending by remember { mutableStateOf<Pending?>(null) }
    val temperature = pending?.current(c.temperature) ?: c.temperature
    CardHeader(c.icon, "AC/Heater", if (c.on) "On" else "Off", iconUrl, onClose) {
        // The game's button: greyed without the key in or the engine running (ISVehicleACUI:updateButtons).
        if (c.on) {
            FilledTonalButton(onClick = { act(CarControl.Toggle) }, enabled = c.powered) { Text("Turn off") }
        } else {
            Button(onClick = { act(CarControl.Toggle) }, enabled = c.powered) { Text("Turn on") }
        }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        KnobColumn(c.dial, c.knobArt, c.dial.markFor(temperature), iconUrl, size = 180.dp,
            text = { mark -> AnnotatedString(signed(mark?.value ?: temperature), SpanStyle(fontSize = 22.sp)) },
            onSet = { mark ->
                pending = Pending(mark.value)
                act(CarControl.Temperature(mark.value))
            })
    }
    c.info?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    c.warning?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger) }
}

@Composable
private fun Lightbar(l: CarControlsState.Lightbar, iconUrl: (String) -> String, act: (CarControl) -> Unit, onClose: () -> Unit) {
    var sirenPending by remember { mutableStateOf<Pending?>(null) }
    var lightsPending by remember { mutableStateOf<Pending?>(null) }
    val siren = sirenPending?.current(l.siren) ?: l.siren
    val lights = lightsPending?.current(l.lights) ?: l.lights
    val lightName = { mode: Int -> if (mode == 0) "Off" else "$mode" } // as the game's dial says
    CardHeader(l.icon, l.name, "Siren: ${l.sirens.getOrElse(siren) { "?" }} · Lights: ${lightName(lights)}", iconUrl, onClose)
    ButtonRow("Siren", l.sirens.indices.toList(), siren, { l.sirens[it] }) {
        sirenPending = Pending(it)
        act(CarControl.Siren(it))
    }
    ButtonRow("Lights", l.lightModes, lights, lightName) {
        lightsPending = Pending(it)
        act(CarControl.Lights(it))
    }
}

@Composable
private fun ButtonRow(label: String, modes: List<Int>, selected: Int, name: (Int) -> String, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEach { mode ->
                val on = mode == selected
                Surface(
                    onClick = { onPick(mode) },
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (on) colors.primaryContainer else colors.surfaceContainerHighest,
                    contentColor = if (on) colors.onPrimaryContainer else colors.onSurface,
                    border = if (on) BorderStroke(2.dp, colors.primary) else null,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(name(mode), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
