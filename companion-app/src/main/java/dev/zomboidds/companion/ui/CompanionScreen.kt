package dev.zomboidds.companion.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.zomboidds.companion.ContainerLayout
import dev.zomboidds.companion.CraftMode
import dev.zomboidds.companion.InventoryLayout
import dev.zomboidds.companion.MapPlacement
import dev.zomboidds.companion.StatusMode
import dev.zomboidds.companion.devtools.DevTools
import dev.zomboidds.companion.domain.BridgeInfo
import dev.zomboidds.companion.domain.Building
import dev.zomboidds.companion.domain.CommandResult
import dev.zomboidds.companion.domain.ConnectionStatus
import dev.zomboidds.companion.domain.Crafting
import dev.zomboidds.companion.domain.Devices
import dev.zomboidds.companion.domain.GameControls
import dev.zomboidds.companion.domain.GameEvent
import dev.zomboidds.companion.domain.GameSpeed
import dev.zomboidds.companion.domain.GameState
import dev.zomboidds.companion.domain.GameWindows
import dev.zomboidds.companion.domain.ItemActions
import dev.zomboidds.companion.domain.ItemCommand
import dev.zomboidds.companion.domain.ItemMenuResult
import dev.zomboidds.companion.domain.Mechanics
import dev.zomboidds.companion.domain.CarControls
import dev.zomboidds.companion.domain.Ovens
import dev.zomboidds.companion.domain.PlayerStatus
import dev.zomboidds.companion.domain.PrintMediaReader
import dev.zomboidds.companion.domain.SessionInfo
import dev.zomboidds.companion.domain.StyleKind
import dev.zomboidds.companion.domain.Tailoring
import dev.zomboidds.companion.domain.Vehicle
import dev.zomboidds.companion.domain.orderTabs
import dev.zomboidds.companion.domain.reorderShown
import dev.zomboidds.companion.setup.AppUpdateState
import dev.zomboidds.companion.setup.SetupReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch


@Composable
fun CompanionScreen(
    state: GameState,
    connection: ConnectionStatus,
    setup: SetupReport,
    update: AppUpdateState,
    setupActions: SetupActions,
    iconUrl: (String) -> String,
    actions: ItemActions,
    controls: GameControls,
    inventoryDisplay: InventoryDisplay,
    onInventoryDisplayChange: (InventoryDisplay) -> Unit,
    events: Flow<GameEvent>,
    crafting: Crafting? = null,
    building: Building? = null,
    tailoring: Tailoring? = null,
    devices: Devices? = null,
    ovens: Ovens? = null,
    mechanics: Mechanics? = null,
    carControls: CarControls? = null,
    windows: GameWindows? = null,
    reader: PrintMediaReader? = null,
    /** The development builds' tools (test kits); empty in a release build. */
    devTools: DevTools? = null,
    /** What the Craft tab shows (its ▾ menu), and how to change it. */
    craftMode: CraftMode = CraftMode.CRAFT,
    onCraftModeChange: (CraftMode) -> Unit = {},
    /** What the Status tab shows (its ▾ menu), and how to change it. */
    statusMode: StatusMode = StatusMode.STATUS,
    onStatusModeChange: (StatusMode) -> Unit = {},
    /** The Command deck's buttons (deck command ids, in order), and how to change them. */
    deckCommands: List<String> = emptyList(),
    onDeckCommandsChange: (List<String>) -> Unit = {},
    /** Deck commands pinned to the end of the tab bar (ids, in order), and how to change them. */
    pinnedCommands: List<String> = emptyList(),
    onPinnedCommandsChange: (List<String>) -> Unit = {},
    emoteSettings: EmoteSettings = EmoteSettings(),
    map: MapDisplay? = null,
    tabSettings: TabSettings = TabSettings(),
    /** "What's new" opens by itself (a new install or an update); [onWhatsNewSeen] when it's closed. */
    whatsNewDue: Boolean = false,
    onWhatsNewSeen: () -> Unit = {},
    /** Which screen the app is on (the checklist's "Bottom screen" step). */
    screenPlace: ScreenPlace = ScreenPlace.SINGLE,
) {
    var whatsNewOpen by rememberSaveable { mutableStateOf(false) }
    ZomboidTheme {
        Surface(Modifier.fillMaxSize()) {
            // Keep clear of system bars on ordinary phones (the Thor's bottom screen has none).
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val inGame = connection == ConnectionStatus.Connected && state.session?.inGame == true
                if (inGame) CompositionLocalProvider(LocalItemSizes provides inventoryDisplay.size.sizes()) {
                    InGame(state, iconUrl, actions, controls, inventoryDisplay, onInventoryDisplayChange, events, crafting,
                        building, tailoring, devices, ovens, mechanics, carControls, windows, reader, devTools, craftMode, onCraftModeChange, statusMode, onStatusModeChange, deckCommands, onDeckCommandsChange,
                        pinnedCommands, onPinnedCommandsChange, emoteSettings, map, tabSettings)
                } else {
                    // Outside a game is when setup matters: show what's left to do.
                    var licences by remember { mutableStateOf(false) }
                    val setupScroll = rememberScrollState()
                    val scope = rememberCoroutineScope()
                    Column(
                        Modifier.padding(24.dp).verticalScroll(setupScroll),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        StatusHeader(state, connection)
                        SetupChecklist(setup, update, gameStep(connection), setupActions, screenPlace,
                            gameRunning = connection == ConnectionStatus.Connected)
                        AboutCard(openUrl = setupActions::openUrl, onLicences = { licences = true }, onWhatsNew = { whatsNewOpen = true })
                    }
                    if (setupScroll.canScrollForward) {
                        // Lined up with the header's title: the page's 24dp margin, centred on its 36dp line.
                        ScrollToEndButton(Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 24.dp)) {
                            scope.launch { setupScroll.animateScrollTo(setupScroll.maxValue) }
                        }
                    }
                    if (licences) LicencesPanel(onClose = { licences = false })
                }
                if (whatsNewDue || whatsNewOpen) {
                    WhatsNewScreen(onClose = {
                        whatsNewOpen = false
                        onWhatsNewSeen()
                    })
                }
            }
        }
    }
}

/**
 * The player's tab order (tab ids, empty for the default), the tab that was open last (where the
 * app opens), and how to change them.
 */
class TabSettings(
    val order: List<String> = emptyList(),
    val onOrderChange: (List<String>) -> Unit = {},
    val lastTab: String? = null,
    val onTabChosen: (String) -> Unit = {},
)

/**
 * At most five, so each stays big enough to hit (the bottom screen is small); Map is a sixth only
 * when the player moves the map onto its own tab. While driving, Here is titled Vehicle: the
 * dashboard, with Here's actions (the car's among them) below it. This is the default order;
 * holding a tab opens the card to change it.
 */
private enum class Tab(val title: String) { INVENTORY("Inventory"), HERE("Here"), DECK("Deck"), STATUS("Status"), CRAFT("Craft"), MAP("Map") }

@Composable
private fun InGame(
    state: GameState,
    iconUrl: (String) -> String,
    actions: ItemActions,
    controls: GameControls,
    inventoryDisplay: InventoryDisplay,
    onInventoryDisplayChange: (InventoryDisplay) -> Unit,
    events: Flow<GameEvent>,
    crafting: Crafting?,
    building: Building?,
    tailoring: Tailoring?,
    devices: Devices?,
    ovens: Ovens?,
    mechanics: Mechanics?,
    carControls: CarControls?,
    windows: GameWindows?,
    reader: PrintMediaReader?,
    devTools: DevTools?,
    craftMode: CraftMode,
    onCraftModeChange: (CraftMode) -> Unit,
    statusMode: StatusMode,
    onStatusModeChange: (StatusMode) -> Unit,
    deckCommands: List<String>,
    onDeckCommandsChange: (List<String>) -> Unit,
    pinnedCommands: List<String>,
    onPinnedCommandsChange: (List<String>) -> Unit,
    emoteSettings: EmoteSettings,
    loadedMap: MapDisplay?,
    tabSettings: TabSettings,
) {
    // The map only where the save allows it (or the player asked for it in the game's mod options).
    val map = loadedMap?.takeIf { state.mapPosition?.shown == true }
    val driving = state.vehicle as? Vehicle.Driving
    var editingDeck by rememberSaveable { mutableStateOf(false) }
    // Craft only with a mod that can craft.
    val canCraft = crafting != null && "craft" in state.session?.capabilities.orEmpty()
    // The Craft tab's modes: Build and Tailor only with a mod that can do them.
    val capabilities = state.session?.capabilities.orEmpty()
    val craftModes = CraftMode.entries.filter {
        when (it) {
            CraftMode.CRAFT -> true
            CraftMode.BUILD -> building != null && "build" in capabilities
            CraftMode.TAILOR -> tailoring != null && "tailor" in capabilities
        }
    }
    val mode = craftMode.takeIf { it in craftModes } ?: CraftMode.CRAFT
    // The Status tab's modes: Info and Skills only with a mod that reports them.
    val statusModes = StatusMode.entries.filter {
        when (it) {
            StatusMode.STATUS -> true
            StatusMode.INFO -> "character" in capabilities
            StatusMode.SKILLS -> "skills" in capabilities
        }
    }
    val status = statusMode.takeIf { it in statusModes } ?: StatusMode.STATUS
    val mapTab = map?.placement == MapPlacement.OWN_TAB
    val order = orderTabs(Tab.entries, tabSettings.order) { it.name }
    val tabs = order.filter { (it != Tab.CRAFT || canCraft) && (it != Tab.MAP || mapTab) }
    // Opens on the tab the player last chose (not one the game switched to, like Inventory for Y).
    var tab by rememberSaveable { mutableStateOf(Tab.entries.firstOrNull { it.name == tabSettings.lastTab } ?: Tab.INVENTORY) }
    val choose: (Tab) -> Unit = {
        tab = it
        tabSettings.onTabChosen(it.name)
    }
    var arranging by rememberSaveable { mutableStateOf(false) }
    val craftFilter = rememberSaveable(saver = RecipeFilterState.Saver) { RecipeFilterState() }
    val buildFilter = rememberSaveable(saver = RecipeFilterState.Saver) { RecipeFilterState() }
    // Moving the map takes you along: to its tab, or back to Here where it now sits.
    val onPlacementChange: (MapPlacement) -> Unit = { placement ->
        map?.onPlacementChange(placement)
        if (placement == MapPlacement.OWN_TAB) choose(Tab.MAP) else if (tab == Tab.MAP) choose(Tab.HERE)
    }

    // Getting in switches to the dashboard (Here, titled Vehicle); getting out stays there, now with the car's card.
    val inVehicle = driving != null
    LaunchedEffect(inVehicle) {
        if (inVehicle) tab = Tab.HERE
    }
    val shown = if (tab in tabs) tab else Tab.INVENTORY

    // The game's Loot/Inventory button: show that container here instead of on the top screen.
    var showRequest by remember { mutableStateOf<ShowRequest?>(null) }
    val scope = rememberCoroutineScope()
    val unpause: () -> Unit = { scope.launch { controls.setSpeed(GameSpeed.PLAY) } }
    // Inspect on a garment in the game: its garment panel here, over whatever tab is open.
    var garmentShown by remember { mutableStateOf<Long?>(null) }
    // Device Options in the game: the device panel, over whatever tab is open.
    var deviceShown by remember { mutableStateOf(false) }
    // An oven's Settings in the game: the oven panel, over whatever tab is open.
    var ovenShown by remember { mutableStateOf(false) }
    // AC/Heater or the lightbar in the game: its card, over whatever tab is open.
    var carControlsShown by remember { mutableStateOf(false) }
    var carControlsOpened by remember { mutableIntStateOf(0) } // each time: one can replace the other
    // Vehicle Mechanics in the game: the car's parts, on Here, next to the car's own card.
    var mechanicsShown by remember { mutableStateOf(false) }
    var mechanicsOpened by remember { mutableIntStateOf(0) } // each time, so another car starts afresh
    // The game's yes/no questions, oldest first, and its info windows: cards over any tab.
    val questions = remember { mutableStateListOf<Long>() }
    var infoShown by remember { mutableStateOf(false) }
    // A newspaper or flyer just read: the reader, over any tab.
    var printShown by remember { mutableStateOf(false) }
    var printRead by remember { mutableIntStateOf(0) } // each read, so a second one replaces the first
    // The pins in the tab bar (as far as this game offers them), their panels, and the pin card.
    val pins = state.deck?.commandsFor(pinnedCommands).orEmpty()
    val pinRunner = rememberDeckRunner(controls)
    var pinning by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is GameEvent.ShowInventory -> {
                    tab = Tab.INVENTORY
                    showRequest = ShowRequest(event.containerId)
                }
                is GameEvent.ShowGarment -> garmentShown = event.itemId
                GameEvent.ShowDevice -> deviceShown = true
                GameEvent.ShowOven -> ovenShown = true
                GameEvent.ShowCarControls -> {
                    carControlsOpened++
                    carControlsShown = true
                }
                GameEvent.ShowMechanics -> {
                    mechanicsOpened++
                    mechanicsShown = true
                    tab = Tab.HERE
                }
                is GameEvent.ShowQuestion -> if (event.id !in questions) questions.add(event.id)
                GameEvent.ShowInfo -> infoShown = true
                // Over any tab, like a pinned command's panel.
                GameEvent.ShowAlarm -> pinRunner.panel = "alarm"
                GameEvent.ShowPrint -> {
                    printRead++
                    printShown = true
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TabBar(
                tabs, shown, iconUrl,
                title = {
                    when {
                        it == Tab.HERE && driving != null -> "Vehicle"
                        it == Tab.CRAFT -> mode.title
                        it == Tab.STATUS -> status.title
                        else -> it.title
                    }
                },
                onSelect = choose,
                onArrange = { arranging = true },
                pins = {
                    state.deck?.let { deck ->
                        TabPins(pins, deck, pinRunner.panel, iconUrl,
                            onTap = { if (pinRunner.panel == it.id) pinRunner.panel = null else pinRunner.start(it.id) },
                            onHold = { pinRunner.panel = null; pinning = it.id })
                    }
                },
                menus = mapOf(
                    Tab.CRAFT to TabMenu(craftModes.map { TabMenuEntry(it.name, it.title, it.icon) }, mode.name) { id ->
                        onCraftModeChange(CraftMode.valueOf(id))
                        choose(Tab.CRAFT)
                    },
                    Tab.STATUS to TabMenu(statusModes.map { TabMenuEntry(it.name, it.title, statusIcon(it, state)) }, status.name) { id ->
                        onStatusModeChange(StatusMode.valueOf(id))
                        choose(Tab.STATUS)
                    },
                ),
            )
            Box(Modifier.fillMaxSize().padding(10.dp)) {
                when (shown) {
                    Tab.HERE -> WithMap(map, state, onPlacementChange, iconUrl) {
                        if (driving != null) {
                            VehicleTab(driving, state.here, controls, actions, iconUrl)
                        } else {
                            HereScreen(state.here, controls, actions, iconUrl)
                        }
                    }
                    Tab.MAP -> map?.let { PlayerMiniMap(it, state, onPlacementChange, iconUrl, Modifier.fillMaxSize()) }
                    Tab.INVENTORY -> InventoryScreen(state.inventory, state.containers, iconUrl, actions, inventoryDisplay, onInventoryDisplayChange,
                        show = showRequest, onShowHandled = { showRequest = null })
                    Tab.DECK -> if (editingDeck && state.deck != null) {
                        DeckEditor(state.deck.commands, deckCommands, iconUrl, onChange = onDeckCommandsChange,
                            onDone = { editingDeck = false })
                    } else {
                        CommandDeckScreen(state.time, state.deck, deckCommands, controls, iconUrl, onEdit = { editingDeck = true },
                            onHold = { pinning = it.id }, emoteSettings = emoteSettings,
                            extra = { devTools?.DeckSection(capabilities) })
                    }
                    Tab.STATUS -> when (status) {
                        StatusMode.INFO -> state.character?.let { InfoScreen(it, controls, actions, iconUrl, state.time, onUnpause = unpause) }
                            ?: Waiting()
                        StatusMode.SKILLS -> state.skills?.let { SkillsScreen(it, iconUrl) } ?: Waiting()
                        StatusMode.STATUS -> StatusScreen(state, controls, actions, iconUrl, windows)
                    }
                    Tab.CRAFT -> when {
                        mode == CraftMode.BUILD && building != null ->
                            BuildScreen(building, iconUrl, changes = state.inventory to state.containers, placing = state.placing,
                                filter = buildFilter)
                        mode == CraftMode.TAILOR && tailoring != null ->
                            TailorScreen(tailoring, actions, iconUrl, changes = state.inventory to state.containers,
                                time = state.time, onUnpause = unpause)
                        else -> crafting?.let { CraftScreen(it, iconUrl, changes = state.inventory to state.containers, filter = craftFilter) }
                    }
                }
                val shownGarment = garmentShown
                if (shownGarment != null && tailoring != null) {
                    GarmentPanel(tailoring, actions, shownGarment, iconUrl, changes = state.inventory to state.containers,
                        time = state.time, onUnpause = unpause, onClose = { garmentShown = null })
                }
                if (deviceShown && devices != null) {
                    DevicePanel(devices, iconUrl, onClose = { deviceShown = false })
                }
                if (ovenShown && ovens != null) {
                    OvenPanel(ovens, state.containers, iconUrl,
                        onShowInside = { id ->
                            ovenShown = false
                            scope.launch { ovens.closeOven() }
                            tab = Tab.INVENTORY
                            showRequest = ShowRequest(id)
                        },
                        onClose = { ovenShown = false })
                }
                if (mechanicsShown && mechanics != null) {
                    key(mechanicsOpened) {
                        MechanicsPanel(mechanics, actions, iconUrl, changes = state.inventory to state.containers,
                            time = state.time, visible = shown == Tab.HERE,
                            onSpeed = { scope.launch { controls.setSpeed(it) } }, onClose = { mechanicsShown = false })
                    }
                }
                if (carControlsShown && carControls != null) {
                    key(carControlsOpened) { CarControlsCard(carControls, iconUrl, onClose = { carControlsShown = false }) }
                }
                if (printShown && reader != null) {
                    key(printRead) { PrintPanel(reader, iconUrl, onClose = { printShown = false }) }
                }
                if (infoShown && windows != null) {
                    InfoCardView(windows, iconUrl, onClose = { infoShown = false })
                }
                // A question waits for its answer, over everything else.
                questions.firstOrNull()?.let { id ->
                    if (windows != null) key(id) { QuestionCard(windows, id, onDone = { questions.remove(id) }) }
                }
                DeckCommandPanel(pinRunner, state.deck, iconUrl, emoteSettings)
                PinFailure(pinRunner.failure, onGone = { pinRunner.failure = null })
            }
        }
        if (arranging) {
            TabOrderCard(
                tabs.map {
                    when (it) {
                        Tab.HERE -> TabChoice(it.name, it.title, hint = "Vehicle while driving")
                        Tab.CRAFT -> TabChoice(it.name, it.title, hint = craftModes.takeIf { m -> m.size > 1 }?.joinToString(" · ") { m -> m.title })
                        Tab.STATUS -> TabChoice(it.name, it.title, hint = statusModes.takeIf { m -> m.size > 1 }?.joinToString(" · ") { m -> m.title })
                        Tab.MAP -> TabChoice(it.name, it.title, icon = "Sidebar/128/Map_Off_128")
                        else -> TabChoice(it.name, it.title)
                    }
                },
                iconUrl,
                onMove = { from, to ->
                    val moved = tabs.toMutableList().apply { add(to, removeAt(from)) }
                    tabSettings.onOrderChange(reorderShown(order, moved).map { it.name })
                },
                onReset = { tabSettings.onOrderChange(emptyList()) },
                onClose = { arranging = false },
            )
        }
        val pinned = pinning?.let { id -> state.deck?.commands?.firstOrNull { it.id == id } }
        if (pinned != null) {
            PinCard(pinned, pins, iconUrl, onChange = onPinnedCommandsChange, onClose = { pinning = null })
        }
    }
}

/**
 * The app's main navigation. Material's tab row gives every tab the same width, which squeezed
 * "Inventory" onto two lines once the Map tab was added. Here the text tabs share the width and
 * Map is a narrow tab with the game's own sidebar map icon. Looks like Material's primary tabs.
 * A tab with a [menus] entry of more than one mode (Craft, Status) is named after the mode and has a
 * ▾: tapping the arrow, or the tab while it's open, shows the modes. Holding any tab opens the tab order ([onArrange]).
 * Pinned Deck commands ([pins]) take their width from the text tabs.
 */
@Composable
private fun TabBar(
    tabs: List<Tab>,
    selected: Tab,
    iconUrl: (String) -> String,
    title: (Tab) -> String,
    onSelect: (Tab) -> Unit,
    onArrange: () -> Unit = {},
    menus: Map<Tab, TabMenu> = emptyMap(),
    /** After the tabs: the pinned Deck commands. */
    pins: @Composable () -> Unit = {},
) {
    val color = MaterialTheme.colorScheme.primary
    Column {
        Row(Modifier.fillMaxWidth().height(48.dp)) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                val menu = menus[tab]?.takeIf { it.entries.size > 1 }
                val withMenu = menu != null
                var menuOpen by remember { mutableStateOf(false) }
                var labelWidth by remember { mutableIntStateOf(0) }
                val width = if (tab == Tab.MAP) Modifier.width(64.dp) else Modifier.weight(1f)
                Box(
                    width.fillMaxHeight()
                        .semantics { this.selected = isSelected }
                        .combinedClickable(role = Role.Tab, onLongClick = onArrange, onClick = {
                            if (withMenu && isSelected) menuOpen = true else onSelect(tab)
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    val measured = Modifier.onSizeChanged { labelWidth = it.width }
                    if (tab == Tab.MAP) {
                        val icon = if (isSelected) "Sidebar/128/Map_On_128" else "Sidebar/128/Map_Off_128"
                        AsyncImage(iconUrl(icon), tab.title, measured.size(30.dp))
                    } else if (withMenu) {
                        Row(measured.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                            Text(title(tab), color = color, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            // The arrow opens the menu from any tab.
                            Box(
                                Modifier.fillMaxHeight().width(22.dp).clickable { menuOpen = true },
                                contentAlignment = Alignment.Center,
                            ) { Chevron(color) }
                        }
                    } else {
                        Text(title(tab), measured, color = color, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                    if (isSelected) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).width(with(LocalDensity.current) { labelWidth.toDp() }).height(3.dp)
                                .background(color, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                        )
                    }
                    if (menu != null) {
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, properties = NoFocusMenu) {
                            menu.entries.forEach { entry ->
                                DropdownMenuItem(
                                    text = { Text(entry.title) },
                                    leadingIcon = { AsyncImage(entry.icon?.let(iconUrl), null, Modifier.size(32.dp, 24.dp)) },
                                    trailingIcon = if (entry.id == menu.selected) {
                                        { Text("✓", color = color) }
                                    } else null,
                                    onClick = {
                                        menuOpen = false
                                        menu.onPick(entry.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            pins()
        }
        HorizontalDivider()
    }
}

/** A tab's ▾ menu: its modes, the one shown, and what picking one does. */
private class TabMenu(val entries: List<TabMenuEntry>, val selected: String, val onPick: (String) -> Unit)

private class TabMenuEntry(val id: String, val title: String, val icon: String?)

/**
 * Status: the heart the game's sidebar opens its character window with. Info: the character's own
 * profession icon, like the game's Info tab (Unemployed has none: the heart again). Skills: a
 * skill book.
 */
private fun statusIcon(mode: StatusMode, state: GameState): String = when (mode) {
    StatusMode.STATUS -> "Sidebar/64/Heart_On_64"
    StatusMode.INFO -> state.character?.professionIcon ?: "Sidebar/64/Heart_On_64"
    StatusMode.SKILLS -> "Item_Book8"
}

/** The game's sidebar icon for each mode: its crafting window's and its build window's; thread for Tailor. */
private val CraftMode.icon: String
    get() = when (this) {
        CraftMode.CRAFT -> "Sidebar/64/Carpentry_On_64"
        CraftMode.BUILD -> "Sidebar/64/Build_On_64"
        CraftMode.TAILOR -> "Item_Thread" // the game has no sidebar icon for tailoring
    }

/** A small ▾. */
@Composable
internal fun Chevron(color: Color) {
    Canvas(Modifier.size(10.dp, 6.dp)) {
        val stroke = 1.7.dp.toPx()
        val path = Path().apply {
            moveTo(stroke / 2, stroke / 2)
            lineTo(size.width / 2, size.height - stroke / 2)
            lineTo(size.width - stroke / 2, stroke / 2)
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A round ▾ in the corner: straight down to the end of a long page (the About card below the checklist). */
@Composable
private fun ScrollToEndButton(modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp,
        modifier = modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.scale(1.8f)) { Chevron(MaterialTheme.colorScheme.primary) }
        }
    }
}

/** [content] with the map beside it, when the map sits on this tab. */
@Composable
private fun WithMap(
    map: MapDisplay?,
    state: GameState,
    onPlacementChange: (MapPlacement) -> Unit,
    iconUrl: (String) -> String,
    content: @Composable () -> Unit,
) {
    if (map == null || map.placement == MapPlacement.OWN_TAB) return content()
    @Composable fun MapBeside() =
        PlayerMiniMap(map, state, onPlacementChange, iconUrl, Modifier.width(250.dp).fillMaxHeight())
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (map.placement == MapPlacement.LEFT_OF_HERE) MapBeside()
        Box(Modifier.weight(1f)) { content() }
        if (map.placement == MapPlacement.RIGHT_OF_HERE) MapBeside()
    }
}

private fun gameStep(connection: ConnectionStatus) =
    if (connection == ConnectionStatus.Connected) {
        "Load a save with ZomboidDS enabled. Each save has its own mod list: for a save made " +
            "before installing ZomboidDS, enable it under Load → select the save → Mods."
    } else {
        "Start Project Zomboid in Zomdroid. This screen switches to your character once you're in a game."
    }

@Composable
private fun StatusHeader(state: GameState, connection: ConnectionStatus) {
    val (title, detail) = when {
        connection is ConnectionStatus.Waiting -> "Waiting for the game" to "Not running yet, or the mod isn't active."
        connection is ConnectionStatus.Connecting -> "Connecting..." to ""
        state.session?.inGame == true -> "In game" to "Project Zomboid ${state.session.gameVersion ?: ""}"
        else -> "Connected" to "The game is at the main menu."
    }
    Column {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (detail.isNotEmpty()) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun PlayerCard(player: PlayerStatus, showHealth: Boolean = true) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showHealth) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Health", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (player.bleeding) {
                    Text("BLEEDING", color = Danger, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                }
                Text(player.health?.let { "%.0f".format(it) } ?: "?", style = MaterialTheme.typography.headlineSmall)
            }
            if (showHealth) Meter(player.health?.div(100f), if ((player.health ?: 100f) < 50f) Danger else Good)
            Stat("Hunger", player.hunger)
            Stat("Thirst", player.thirst)
            Stat("Fatigue", player.fatigue)
            Stat("Endurance", player.endurance)
        }
    }
}

@Composable
private fun Stat(label: String, value: Float?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium)
        Meter(value, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
    }
}

@Composable
private fun Meter(fraction: Float?, color: Color, modifier: Modifier = Modifier.fillMaxWidth()) {
    LinearProgressIndicator(
        progress = { (fraction ?: 0f).coerceIn(0f, 1f) },
        modifier = modifier.height(8.dp),
        color = color,
        drawStopIndicator = {},
        gapSize = 0.dp,
    )
}

@Preview(widthDp = 540, heightDp = 620)
@Composable
private fun InGamePreview() {
    CompanionScreen(
        state = GameState(
            bridge = BridgeInfo(1, "0.1.0", "b42"),
            session = SessionInfo(inGame = true, gameVersion = "42.20"),
            player = PlayerStatus(health = 72f, bleeding = true, hunger = 0.3f, thirst = 0.5f, fatigue = 0.1f, endurance = 0.9f),
        ),
        connection = ConnectionStatus.Connected,
        setup = SetupReport(zomdroidInstalled = true, hasAccess = true, bundledModVersion = "0.1.0"),
        update = AppUpdateState.UpToDate("1.0.0"),
        setupActions = object : SetupActions {
            override fun grantAccess() {}
            override fun selectInstance(name: String) {}
            override fun getZombieBuddy() {}
            override fun openZomdroid() {}
            override fun installMod() {}
            override fun enableForNewGames() {}
            override fun checkForUpdate() {}
            override fun downloadUpdate(release: dev.zomboidds.companion.setup.AppRelease) {}
            override fun installUpdate(file: java.io.File) {}
            override fun openUrl(url: String) {}
            override fun moveToOtherScreen() {}
        },
        iconUrl = { it },
        actions = object : ItemActions {
            override suspend fun perform(command: ItemCommand) = CommandResult.Ok
            override suspend fun itemMenu(itemIds: List<Long>) = ItemMenuResult.Failed("preview")
            override suspend fun selectMenuOption(menuId: String, optionId: String) = CommandResult.Ok
            override suspend fun transfer(itemId: Long, toContainer: String) = CommandResult.Ok
            override suspend fun transferAll(fromContainer: String, toContainer: String) = CommandResult.Ok
            override suspend fun selectContainer(containerId: String) = CommandResult.Ok
        },
        controls = object : GameControls {
            override suspend fun setSpeed(speed: GameSpeed) = CommandResult.Ok
            override suspend fun runDeckCommand(id: String) = CommandResult.Ok
            override suspend fun drawHotbarSlot(slot: Int) = CommandResult.Ok
            override suspend fun putAwayHand(secondary: Boolean) = CommandResult.Ok
            override suspend fun playEmote(id: String) = CommandResult.Ok
            override suspend fun setAlarm(hour: Int, minute: Int, on: Boolean) = CommandResult.Ok
            override fun watchHere(on: Boolean) {}
            override suspend fun bodyPartMenu(partId: String) = ItemMenuResult.Failed("preview")
            override suspend fun styleMenu(kind: StyleKind) = ItemMenuResult.Failed("preview")
        },
        inventoryDisplay = InventoryDisplay(InventoryLayout.GRID, ContainerLayout.SPLIT),
        onInventoryDisplayChange = {},
        events = emptyFlow(),
    )
}
