# ZomboidDS: design

How ZomboidDS works, and why it's built this way. For players: [USER_GUIDE.md](USER_GUIDE.md). For
building and testing: [README.md](../README.md). The wire format: [PROTOCOL.md](../protocol/PROTOCOL.md).

## Goal

Nintendo DS-style play on the AYN Thor: Project Zomboid (through [Zomdroid](https://github.com/udarmolota/zomdroid))
fills the top screen, a native app on the bottom touchscreen shows and acts on what the game's side
panels would otherwise cover.

On a 6" screen the game's sidebar panels (inventory, loot, health, crafting) cover most of the game
view, so looting and treating wounds happen blind. ZomboidDS moves them to the bottom screen and
leaves the top screen to the game. Zomdroid renders the whole game into one surface, so the game's
windows can't be moved to the other display: each panel is rebuilt in the app from game data.

## Principles

1. **The game's own logic, not a copy.** Wherever the game decides something (which containers are
   in reach, what an item's menu offers, what a wound needs, what can be crafted), ZomboidDS asks
   the game's own code and mirrors the answer. Rules, translations, skills and other mods' changes
   come along for free, and nothing drifts when the game updates.
2. **Don't duplicate the controller.** The gamepad's radial menus already cover many actions (map,
   crafting window, ...). The bottom screen is for panels that would cover the game view,
   glanceable information, and gaps the controller has.
3. **The game's look.** The app uses the game's own icons, moodles and body silhouette, read from
   the player's installation.
4. **An average Thor owner can install it.** No adb, no manual file copying: the app's setup
   checklist does every step it can and explains the rest.
5. **Never break the game.** If ZombieBuddy, the bridge or the app is missing, the game runs as
   usual, and every engine call is guarded so one renamed method degrades one field, not the mod.
6. **Ship no game files.** Icons are read at runtime from the player's own copy of the game.

## Architecture

```
┌──────────────────────── TOP SCREEN: Zomdroid process ────────────────────────┐
│  Project Zomboid (JVM)                                                       │
│   ├─ ZombieBuddy (installed by the player through Zomdroid)                  │
│   └─ ZomboidDS mod                                                           │
│       ├─ Java jar (loaded by ZombieBuddy)                                    │
│       │    bridge core: WebSocket + HTTP on 127.0.0.1:7786, state hub,       │
│       │                 command inbox, icon service                          │
│       │    game adapter (B42): Lua API, icon sources                         │
│       └─ Lua                                                                 │
│            core (common/): emitter, command router, adapter registry         │
│            adapter (42/):  every call into the game API                      │
└──────────────────────────────────────────────────────────────────────────────┘
                  ws://127.0.0.1:7786/ws         http://127.0.0.1:7786/icons/*.png
┌──────────────────── BOTTOM SCREEN: ZomboidDS Companion ──────────────────────┐
│  Kotlin + Jetpack Compose; never takes the gamepad while the game runs       │
│   ├─ setup:  checklist, mod installer (folder picker → Zomdroid's provider), │
│   │          ZombieBuddy download, app updates                               │
│   ├─ domain: GameState, commands, menus, crafting, building (ports)          │
│   ├─ data:   WebSocketGameGateway (OkHttp), ProtocolV1                       │
│   └─ ui:     Inventory, Here (Vehicle), Status, Craft ▾ (Craft, Build, Tailor), Deck │
└──────────────────────────────────────────────────────────────────────────────┘
```

The two sides only share [the protocol](../protocol/PROTOCOL.md); its example messages are test
fixtures for both, and the mock server serves them.

**Version-specific code lives in adapters.** The Java core (`bridge/core`) and the Lua core
(`mod/ZomboidDS/common`) know nothing about a game build; `bridge/adapter-b42` and
`mod/ZomboidDS/42/.../Adapters/B42*.lua` do. Another build (e.g. B41) is an added adapter. The app
only speaks the protocol and reads `session.capabilities` to hide what an adapter can't do.

**Threading.** Game state and Kahlua are touched only on the game thread: commands are queued by
the bridge and drained in the game's tick (`OnTickEvenPaused`, so the app can unpause the game).
Network I/O happens only on bridge threads. State messages are full snapshots, sent only when they
change, and replayed to a client that (re)connects.

## How each feature talks to the game (Build 42)

Everything below was checked against the game's Lua sources and `projectzomboid.jar` (42.20; the
mod's calls were checked again against 42.21).

| Feature | The game's own code it uses |
|---|---|
| Containers | The inventory and loot windows' container lists (`ISInventoryPage.backpacks`): the game's own reachability, locks, safehouses, corpses, vehicles. Hidden windows keep updating (`UIManager.updateUIElements`), so they follow the player. |
| Moving items | `ISInventoryPane:transferItemsByWeight`, what the game's Take All / Transfer All use: timed actions, capacity checks, walking to the container. "Move all" applies the same filters as those buttons. |
| Highlighting | Opening a container's tab selects it in the hidden loot window (`selectButtonForContainer`), which outlines it in the world. |
| Item menu | `ISInventoryPaneContextMenu.createMenu`, built hidden and closed in the same tick; its options are copied and a choice runs `option.onSelect(target, params…)` exactly like a click. Entries the app has as buttons are left out by the function behind them. |
| The Y button | The controller prompt's `cmdShowLoot` / `cmdShowInventory` are wrapped: with the app connected, the container opens on the bottom screen instead of the game's window. |
| Game speed | The speed buttons' own `ButtonClicked` (like the controller's wheel); refused while the pause menu is open, as the game does. |
| "Here" | The interact prompt's objects (`getInteractOptionsButtonObjects`) and the world menu the controller's interact button opens; rebuilt when the player moves, turns or an action finishes. Each top-level option is keyed by the object its actions act on (square and index), so the app keeps its own order: what has been in front first, most recent on top. "In front" is the interact prompt's object, or for doors and windows the one the game picks the same way (`getContextDoorOrWindowOrWindowFrame`); without either (a sink has no prompt), the first card for something on the faced square other than a door or window. A submenu that is one action over several objects (Disassemble) is marked as a list and shown apart. |
| Vehicle | In a vehicle there's no world menu: the game's vehicle radial menu (`ISVehicleMenu.showRadialMenu`) is built into a recorder instead of the real radial menu, with its sound and controller focus switched off for that moment; its slices become the Vehicle tab's buttons. |
| Command deck | Each command calls what its key binding calls (zoom: `Core.doZoomScroll`; search mode: the search manager; flashlight: `ItemBindingHandler.toggleLight`; map: `ISWorldMap.ToggleWorldMap`; ...), named with the game's key binding texts. Weapons is the game's hotbar (`ISHotbar:activateSlot`) plus what's in the hands from anywhere (put away with the game's Unequip, `ISInventoryPaneContextMenu.unequipItem`); drop held is the "Drop Both Held Items" key (`CFarming_Interact.FastDropItem`), then picks those items up again as equipping from the floor does (`luautils.walkAdj`, `ISInventoryPaneContextMenu.equipWeapon`), auto-walk the left stick wheel's toggle; emotes are the emote wheel's (`ISEmoteRadialMenu.menu`, played as `ISEmoteRadialMenu:emote` plays them); Alarm sets the watch as the game's alarm dialog does. The clock line follows the game's own clock (only with a watch). |
| Injuries | `ISHealthPanel.getDamagedParts` and the health list's own `doDrawItem`, run with a stand-in that records its text and colours: the lines depend on the player's First Aid level, like in the game. Treatments are the game's body-part menu. |
| Body silhouette | The health panel's `bps_male_*` / `bps_female_*` layers (UI2.pack), tinted per body part. |
| Moodles | `player:getMoodles()` for levels, names and descriptions; the moodle column's rules (level > 0, "food eaten" from level 3, background grey → good/bad highlight colour by level/4). The type → icon table is Java-only (`zombie.ui.MoodleTextureSet`), so the adapter holds a copy. |
| Food freshness | The rule `Food:getName` uses for "Fresh / Stale / Rotten". |
| Crafting | Java `HandcraftLogic` with the crafting window's default query (`InHandCraft;AnySurfaceCraft`), its containers and manual input selection; crafting runs the window's own `startHandcraft` with a stand-in for its craft control (fetch ingredients, walk to a surface, queue the actions, put items back). |
| Building | Java `BuildLogic` (the build window's, same base as `HandcraftLogic`) with `getAllBuildableRecipes`. Versions of one thing (Shoddy, Poor, Good) are entities named `<thing>_Lvl<n>` and share a tile. Place does what the window's Build button does (`ISBuildPanel:createBuildIsoEntity`): it turns on the game's placement cursor, which the player moves, turns and places with the controller; after each placement the logic re-checks what's in reach and the cursor comes back. |
| Tailoring | The Inspect window (`ISGarmentUI`): a garment's covered parts (`Clothing:getCoveredParts`) with `getDefForPart`, holes, blood and patches; its per-part menu from `ISGarmentUI:doContextMenu` on a window that's built but never shown, so patching runs the game's own `repairClothing` / `removePatch` (which also move the garment and kit into the main inventory). Inspect in the item menu opens the app's panel instead of the window while the app is connected (`onInspectClothingUI`). |
| Devices | The Device Options window (`ISRadioWindow`), one window for every TV, radio, walkie-talkie, CD player and car radio, built from parts (power or mains, volume and headphones, microphone, CD/VHS slot, presets or TV channels) that the app shows the same way. Every way the game opens it goes through `ISRadioWindow.activate` (Here, an item's menu, the car, the controller prompt, clicking the device), so with the app connected it opens the app's panel instead. Controls queue the game's own actions (`ISRadioAction`, `ISDeviceBatteryAction`, `ISDeviceMediaAction`) after walking to the device as the window does, or from a distance with a TV remote. A tape or CD from a nearby container is fetched first (`transferIfNeeded`), like the window's media slot. While a tape plays the device picks up no broadcast, so picking a channel stops it. |
| Ovens | The settings window (`ISOvenUI`, `ISMicrowaveUI`) opens from `ISOvenUITimedAction:perform`, after the walk to the stove; the app takes over there. The dials stop on the window's marks, read from its `addKnobValues`; a knob turned sets the stove as the window does (`setMaxTemperature`, `setTimer`, `sync`), Turn on/off sends the server's `setOvenParamsAndToggle`. The mod sends the dial's numbers and a unit letter; the app adds the degree sign (text from the mod's Lua reaches the game as ASCII only). |
| Vehicles on foot | Here gets a card for the vehicle you stand at (`B42Menu.lua`): the same radial menu's outside slices plus the world menu's vehicle options, without doubles. If another mod breaks that menu, the slices added before the error are kept. |
| Vehicle Mechanics | The mechanics window (`ISVehicleMechanics`) opens from `ISOpenMechanicsUIAction:perform`; the app takes over there (`Mechanics.lua`). A part's actions are the window's own part menu, so requirements, chances and the queued actions are unchanged. |
| AC/Heater, lightbar | The windows open from `ISVehicleMenu.onToggleHeater` and `ISLightbarUITimedAction:perform`; the app takes over there (`CarControls.lua`). The cards send the same vehicle commands as the windows (`toggleHeater`, `setLightbarSirenMode`, `setLightbarLightsMode`); what can be set comes from the windows' `addKnobValues`. |
| Questions | Every in-game yes/no dialog (`ISModalDialog`, e.g. sleep, delete items) is built as usual but not shown while the app is there; the app's answer presses the dialog's button (`onClick`), so what follows is unchanged. The controller still answers it; if the app disconnects, the dialog is shown in the game. |
| Info cards | The generator, campfire, barbecue, plant and animal track windows open from their info actions' `perform`, Check Back Cover from `ISMediaInfo.openPanel`. Generator, campfire and barbecue text comes from the windows' `setObject` / `getRichText`, run on a stand-in so no window opens; a plant's rows follow `ISFarmingInfo:render` and its Farming-level rules. Each card closes where the window would. |
| Exercise | One hidden instance of the exercise window (`ISFitnessUI`) per player: the app reads the exercises, regularity and why Start is greyed from it (`updateButtons`) and presses its OK and Cancel, so the items it equips and puts back afterwards are handled by the window. |
| Print media | `ISReadABook:displayPrintMedia` (when reading a newspaper, magazine or flyer ends) opens the app's reader. The page goes to the app as its layout (`Print_Media *_info`: pictures, plain rectangles and text at positions), which the app draws in Old Standard TT, the typeface the game's newspapers use (bundled, OFL). Show on map marks the place known and opens the map there (`ISReadWorldMap`), as the window's button does. |
| Set Alarm | `ISInventoryPaneContextMenu.onSetAlarm` opens the Deck's alarm panel for that clock, before the game's dialog exists (the dialog would take the controller's focus). |
| Map | The app reads the game's own map files from the player's copy (`worldmap.xml.bin` and the forest file, the format of `WorldMapBinary`) and draws them in the minimap's style (`MapUtils.initDefaultStyleV1`: colours, and detail fading out by zoom). Shown only where `ISMiniMap.IsAllowed` (or with the mod option "Map on every save", never without the world map). Explored areas are the game's `WorldMapVisited` bits; symbols are the player's own from `MapItem`'s symbol list plus the game's labels from each map's `worldmap-annotations.lua`, shown like the minimap's Symbols option (off by default, handwriting, each label's zoom range, with zoom converted by `MapProjection`). Zoom stops between the game's zoom levels 15.5 and 20. |
| Icons | The bridge serves loose textures (`media/textures`, `media/ui`), item and UI packs, and world-object sprites from `Tiles1x.pack`, cropped to their visible pixels; a missing icon is never cached. |

## Setup and install

Findings in Zomdroid's and ZombieBuddy's sources that shape the setup:

- The game's JVM runs inside Zomdroid's process. Zomdroid supports **ZombieBuddy**, which loads a
  mod's jar and exposes its Java to Lua: the mod's bridge needs no JVM arguments.
- Zomdroid's storage is an exported, writable DocumentsProvider: through Android's folder picker
  the app gets access and installs the mod into `<instance>/Zomboid/mods/`, and adds it to
  `default.txt` (what new games start with).
- ZombieBuddy's GitHub release has only the jar, not its mod folder, so mods that require it can't
  be enabled. The app builds the complete package from the same official release and tag
  (verified against hashes in `gradle.properties`) and saves it for Zomdroid's installer.
  ZombieBuddy isn't bundled or hosted by ZomboidDS.
- Zomdroid stops reading the gamepad when its activity pauses, so while the game is connected the
  app's window never takes input focus; touches still arrive. With the Thor's focus setting on
  Automatic the gamepad follows the focused screen, so nothing in the app may open a window that
  takes focus (menus are non-focusable, panels are drawn in the app's window). Without a game the
  window takes focus normally: otherwise Android sends it the gamepad's buttons, can't deliver
  them, and reports the app as not responding.
- Cocoon can launch the app on the bottom screen together with Zomdroid.

The app bundles the mod; after an app update the checklist offers the matching mod update. The app
checks this repository's releases for its own updates and hands a downloaded APK to Android's
installer (same signing key only).

## Testing

- `mod/test`: the Lua core and B42 adapter against fakes of the game's API (`tools/test-lua.py`).
- `bridge/*`: server, state hub, protocol codec, `.pack` reader, and Kahlua conversion against the
  game's real Kahlua classes.
- `companion-app`: protocol mapping, stacking, setup logic, updates, and end-to-end tests of the
  app's gateway against the real bridge with a fake game (`bridge/mock-server`).
- On the device: every feature was tried in the game on an AYN Thor (42.20.4) before it was done.

## Known issues and limits

- Zomdroid's default graphics driver can garble other apps' drawing, including this one. The Mr.
  Purple Turnip T30 driver avoids it (see the user guide).
- Game menus the game builds only while you hover them can arrive empty (seen once: "Natural Water
  Source" in "Here").
- Build 42 only for now; one Zomdroid instance at a time (the one picked in the checklist).
- The vehicle dashboard is simple (speed, engine, fuel), with the car's menu below it.

## What's next

- A fuller vehicle dashboard.
- Character info (skills, protection, books read) under Status ▾; one panel for the B42 workstations.
- Inventory organisation.
- Several Zomdroid instances at once, and B41 through its own adapter.
- Upstream ideas: a Zomdroid intent to launch an instance on a chosen display; a ZombieBuddy release
  asset with the full mod for non-Steam installs.
