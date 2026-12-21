# ZomboidDS: user guide

Play Project Zomboid on the top screen of your AYN Thor and manage your inventory, health, crafting
and vehicle on the bottom screen.

## Contents

- [What you need](#what-you-need)
- [1. Install the companion app](#1-install-the-companion-app)
- [2. Follow the setup checklist](#2-follow-the-setup-checklist)
- [3. Game on top, ZomboidDS on the bottom](#3-game-on-top-zomboidds-on-the-bottom)
- [4. Better graphics: the Turnip driver](#4-better-graphics-the-turnip-driver)
- [5. Play](#5-play)
- [Troubleshooting](#troubleshooting)
- [What's on the bottom screen](#whats-on-the-bottom-screen)
- [About](#about)

## What you need

- A **dual-screen Android device**, like the AYN Thor or a foldable phone.
- **Your own copy of Project Zomboid** (Build 42): ZomboidDS is a mod, it doesn't include the game.
  Tested on 42.20 and 42.21. On 42.21 it needs ZombieBuddy 2.3.4 or newer, which the app gets for
  you.
- **[Zomdroid](https://github.com/udarmolota/zomdroid)** with **Project Zomboid Build 42** installed
  and working. Use this version of Zomdroid (udarmolota's): it's the one that's still maintained and
  the one ZomboidDS is built and tested with. The original Zomdroid stopped development in 2025.
  Getting the game into Zomdroid is part of Zomdroid's own setup. Zomdroid can also download Build
  41, but ZomboidDS needs **Build 42**.
- The **ZomboidDS Companion** app: `ZomboidDS-<version>.apk` from the
  [latest release](https://github.com/Space001000/ZomboidDS/releases/latest). It contains the
  ZomboidDS mod; you don't need to download the mod separately.
- Recommended: the **Mr. Purple Turnip** graphics driver, see
  [Better graphics](#4-better-graphics-the-turnip-driver).

## 1. Install the companion app

Install the APK on the Thor (open the downloaded file and allow installing apps if Android asks),
then open **ZomboidDS**. A setup checklist guides you through the rest; every step shows ✓ when it's
done.

## 2. Follow the setup checklist

1. **ZomboidDS app**: shows your version, and when a new one is out: tap **Download**, then
   **Install**. The first time, Android asks to allow installing apps from ZomboidDS: allow it, come
   back and tap **Install** again. After updating the app, the checklist may offer an update of the
   mod too (see below).
2. **Zomdroid**: installed, with Project Zomboid set up in it.
3. **Access to Zomdroid**: tap **Grant access**. A folder picker opens in Zomdroid's folder; tap
   **Use this folder**, then **Allow**. This lets the app install the mod into Zomdroid.
4. **ZombieBuddy**: ZomboidDS needs [ZombieBuddy](https://github.com/zed-0xff/ZombieBuddy), a
   Project Zomboid mod that lets mods use Java. If it's missing, tap **Download**: the app gets it
   from ZombieBuddy's official GitHub page and saves it to your Downloads folder. Then tap **Open
   Zomdroid**, open its menu (**☰**, top left), go to **Optimization** at the bottom of that menu →
   **ZombieBuddy**, select `ZombieBuddy-…-full.zip` and install it.
   The checklist turns ✓ by itself when you come back.

   > Why "full"? The download on ZombieBuddy's GitHub page contains only half of ZombieBuddy (the
   > part Zomdroid needs, but not the part the game needs), so mods that require it can't be
   > enabled. The app builds the complete package from the same official files.
5. **ZomboidDS mod**: tap **Install**.
6. **Enabled for new games**: tap **Enable**. New games now start with ZomboidDS and ZombieBuddy.
7. **Bottom screen**: ZomboidDS has to run on the bottom screen, the game on the top one. If you
   opened ZomboidDS on the top screen, tap **Move**. (Not shown on a single screen.)
8. **Play**: tap **Open Zomdroid** to start it on the top screen.

When everything is done, the checklist folds into one **All set** line with the **Open Zomdroid**
button; tap the line to see the steps again.

## 3. Game on top, ZomboidDS on the bottom

Project Zomboid runs in **Zomdroid** on the top screen, and **ZomboidDS** runs on the bottom screen.
ZomboidDS fills the bottom screen only while it's open there; if it's on the top screen behind the
game, nothing shows below.

### Launch both together with Cocoon

If you use [Cocoon](https://cocoon-shell.com), let it open the companion on the bottom screen
whenever you start Zomdroid:

1. From Cocoon's app drawer, add **Zomdroid** to the home screen.
2. Select Zomdroid on the home screen, press **Y → Edit → Companion app**, and choose
   **ZomboidDS**.

Starting Zomdroid from Cocoon now opens ZomboidDS on the bottom screen as well. Without Cocoon, open
ZomboidDS on the bottom screen and tap **Open Zomdroid** in its checklist.

## 4. Better graphics: the Turnip driver

Zomdroid's default graphics driver can make the bottom screen flicker or show garbled patches while
the game runs. The **Mr. Purple Turnip** driver fixes that. Version **T30** is the one tested on the Thor (it fixed it
right away); other versions may work too:

1. Download the T30 driver from
   [MrPurple666/purple-turnip releases](https://github.com/MrPurple666/purple-turnip/releases) and
   extract the `.so` file from the zip.
2. In Zomdroid, open the **Import** tab (bottom bar). Under **Custom Vulkan Driver**, the last
   option, tap **Import** and select that `.so` file. (Zomdroid keeps one custom driver at a time.)
3. In your Zomdroid instance's settings, under **Rendering**, select **Custom driver**.

## 5. Play

Start Project Zomboid in Zomdroid and load a game. The bottom screen switches from the checklist to
your character. Each save has its own mod list: for a save made before installing ZomboidDS, enable
it first (see [Troubleshooting](#troubleshooting)).

**Your own tab order:** hold any tab to arrange the tabs, then drag them into place; the tab bar
follows along. **Reset** goes back to the default order. The app opens on the tab you used last.

The **Loot / Inventory button (Y)** opens the container on the bottom screen instead of the game's
windows on the top screen, and so does opening a car's trunk (without the app, both work as usual). The gamepad keeps controlling the game
while you use the bottom screen.

**The map** is on the bottom screen only on saves that allow the game's minimap (Sandbox options →
Map → Allow Mini-Map). To have it on every save, tick **Map on every save** in the game's
**Options → Mods → ZomboidDS**.

Everything the bottom screen can do is listed under
[What's on the bottom screen](#whats-on-the-bottom-screen).

## Troubleshooting

- **Nothing on the bottom screen, but the checklist is all ✓.** ZomboidDS is probably on the top
  screen, behind the game. Open it on the bottom screen (in its checklist, **Move** does it), or set
  up [Cocoon](#launch-both-together-with-cocoon).
- **The top screen stops responding after swiping between apps.** The Thor's app-switch gesture can
  get stuck when it pulls an app over from the bottom screen, ZomboidDS included. Press **Home** or
  **Back** to get out of it.
- **ZomboidDS never connects on Build 41.** ZomboidDS needs Build 42; Build 41 isn't supported.
- **"Waiting for the game" while I'm playing.** Your save doesn't have ZomboidDS enabled. Every save
  has its own mod list: saves made before installing ZomboidDS need it added. In the game's main
  menu go to **Load**, select the save, open its **Mods** list and enable **Zomboid DS** (and
  ZombieBuddy).
- **An orange message in the game says ZomboidDS can't connect.** ZombieBuddy isn't active: check
  the ZombieBuddy step in the checklist, and that ZombieBuddy is switched on in Zomdroid's
  **Optimization** settings (Zomdroid's menu, **☰** top left).
- **On Build 42.21 that message shows with ZombieBuddy 2.3.3.** 2.3.3 can't load Java mods on
  42.21, ZomboidDS included (ZombieBuddy
  [issue #53](https://github.com/zed-0xff/ZombieBuddy/issues/53)). In the checklist's ZombieBuddy
  step tap **Update**, then install the new version in Zomdroid as the step says.
- **No Map tab.** The save doesn't allow the minimap. Tick **Map on every save** in the game's
  **Options → Mods → ZomboidDS** (see [Play](#5-play)).
- **"The game is paused"** when tapping an item or Here: unpause first (Treat has its own
  **Unpause** button). The game doesn't offer these menus while paused, on either screen.
- **Speed buttons greyed out**: the game's pause menu (Esc/Start) is open. Close it first.
- **Some options open a window on the top screen** (renaming, crafting, maps): use the gamepad
  there, then continue on the bottom screen.
- **Flickering or garbled graphics on the bottom screen** while the game runs: this comes from
  Zomdroid's default graphics driver, which disturbs other apps' drawing too. Install the Turnip
  driver ([above](#4-better-graphics-the-turnip-driver)).
- **After updating the app**, the checklist may offer **Update** for the mod: close the game first,
  tap Update, then start the game again.

## What's on the bottom screen

- **Inventory**: your inventory and bags, and every container around you (drawers, shelves, the
  floor, ...). Yours are on top and the ones around you below, or side by side (yours on the left),
  or one container at a time. The open container's tab shows its name and weight; the others show
  their icon (tap one to open it). Opening a container's tab outlines it on the top screen.
  - Tap an item: on the left **Move to**, every container it can go to, one tap each (your bags,
    then the ones around you, the open one outlined). On the right its menu: its
    main uses as buttons on top (eat, drink, wear, read, apply bandage, reload, turn on, ...; equip
    and attach for weapons), the rest below. Buttons with **›** unfold the choices (Eat: all,
    half, quarter).
  - Or **hold an item a moment and drag it** onto a container's tab, or onto the other open
    container's items. The places it can go light up green.
  - **Part of a stack:** in a stack's panel, each place under Move to also has **1** and half (the
    row itself moves all of it). Or tap the stack's **×5** to unfold it: its items follow one by
    one, and each can be tapped, picked or dragged on its own. Tap **×5 ▴** to fold it again.
  - **Several at once:** hold an item and let go without moving to pick it; then tap more to add
    or remove them. Or draw a box from empty space over the items. **N selected ›** opens the panel
    for all of them (Move to, the menu for the lot), dragging one of them takes them all,
    and **✕** or a tap on empty space lets go.
  - Your worn clothes are folded into one **Worn** tile: tap it to show them, tap again to fold.
  - A thin bar under an item means it's damaged (green, yellow, red); undamaged items have none.
  - Food says how fresh and cooked it is in its name: "Steak (Fresh, Cooked)". In the list the words are
    coloured (green fresh, yellow stale or uncooked, red rotten or burnt); on a tile a dot shows
    how fresh and the corner says Cooked, Uncooked or Burnt. While food heats in an oven or on a
    stove, a bar along its bottom fills while it cooks and turns red once it's burning.
  - Bottles, pots and other fluid containers show how full they are: "0.3 / 0.6 L" in the list, a
    bar along the tile's bottom, and in the panel what's in them, in its colour.
  - Read books and magazines, watched tapes and heard CDs get a tick. Items you set
    Unwanted (the item's menu, under More) are faded.
  - **Take all** and **Put all** move everything, so they ask first: tap once (the button turns red
    and asks), tap again within 3 seconds to do it. Take all puts things in the bag you have open in
    your half (your main inventory if none), same as Loot all.
  - **View** at the top right has the layout (top and bottom, side by side, one at a time), grid or
    list, and the size of the items.
- **Here**: what you can do where you stand (open a door, sit, drink, ...), as cards per object,
  updating by itself as you walk. Each object keeps its place; what you face goes on top after a
  second (outlined, "In front"), with the one before right under it. Disassemble and loose actions
  (Sit on ground) are in the row at the bottom; lists open over the cards. Tap an action to do it;
  greyed-out ones tell you why when tapped. While your finger is on the screen, nothing moves.
  **In a vehicle** this tab becomes **Vehicle**: speed, engine and fuel, and the car's own menu (the
  one the controller's radial menu shows) as big buttons: start the engine, headlights, heater,
  horn, windows, doors, sleep, switch seat, get out, ...
  **Next to a vehicle**, Here has a card for it: **Vehicle Mechanics**, Enter Vehicle, doors, hood and
  trunk, windows, fuel, and Attach Trailer when the two hitches are close together.
- **Deck**, your command deck: the speed buttons (pause, play, fast forward, wait), the time
  and your alarm (if you wear a watch), and the commands you choose. **Add or edit** lists
  them all: zoom in and out, search mode, flashlight, map, sit, auto-walk, drop bag and drop held
  items (both ask first; after dropping, **Pick up again** puts them back in your hands while
  they're nearby), shout, **Weapons** (your hotbar: tap an item on your belt or back to
  draw it, tap it again to put it away; a weapon from your inventory gets its own **Put away**; on by default), **Emotes** (the emote
  wheel's emotes by group; hold one to add it to **Favourites**, up to 6) and **Alarm** (set your
  watch). Switch them on and drag them into your order; the numbers beside the list show which
  row of the Deck each command lands in. A green dot shows a mode that's on.
  **Hold a command** to pin it to the end of the tab bar, on every tab (up to two). Hold the pin, or
  the command again, to unpin it.
- **Status**: your moodles along the top (hungry, thirsty, bleeding, ...; tap one
  for what it means). Below, your body with injured parts in colour, what's wrong with each (as your
  First Aid skill lets you see it), and **Treat ›** for the treatments (bandage,
  disinfect, ...). While the game is paused, the treatments wait: tap **Unpause** and they appear.
- **Map**, on saves that allow the game's minimap (Sandbox options, Map, Allow Mini-Map): the
  minimap, beside **Here** or on a tab of its own (the button in the map's top-left corner moves it).
  It follows you and only shows what you've explored. **+** and **−** zoom,
  dragging looks around (it comes back after a few seconds, or with **⌖**), and the **star** shows
  your map symbols and notes and place names. To have it on every save, tick **Map on
  every save** in the game's Options → Mods → ZomboidDS.
- **Craft**: the recipes, by default only the ones you can make now with what's in reach
  (your bags and the containers around you); categories along the top. Tap one to see what it needs
  (✓ have, ✗ missing), what it makes and how long it takes, then **Craft** (− / + for several). Your
  character fetches the ingredients and does it. **Unlocked** shows only the recipes you have the
  skills for, also without the materials (in Build too).
- **Build**: tap the arrow on **Craft ▾** and pick Build for the build menu (Craft ▾ switches
  back). Things that come in versions (Wood Chair Shoddy, Poor, Good) are one tile; pick the version
  in its panel. **Place** brings up the placement cursor on the top screen: the d-pad moves it, LB/RB
  turn it, A builds, B stops. The cursor stays up for the next one. While it's up, the bottom screen
  says what you're placing (red when something runs out), with **Stop**.
- **Tailor** (Craft ▾ → Tailor): your clothes, worn ones first, then what's in your bags. Red corners
  count holes; ✕ means the game can't repair it (boots, helmets). The line above shows your needle,
  thread and fabrics (Rag, Denim Strips, Leather Strips). Tap a garment for its Inspect view:
  each body part it covers with its Bite and Scratch protection, holes, blood and patches. Tap a part
  for what you can do there (Patch Hole or Add Padding with a fabric, Remove Patch); your character
  sews it, and the part shows the progress. **Inspect** in a garment's item panel opens the same view.
- **TVs, radios, walkie-talkies and CD players**: **Device Options** (on a Here card, in an item's
  panel, in the car, or the controller button when you face the device) opens the device on the bottom
  screen. Turn it on or off, set the volume or mute it, and pick a channel; on a radio, **Tune…** opens
  a number pad to tune to any frequency, and **Save preset** adds it to your list. A tape or CD that's
  playing is what's on: picking a channel stops it. On the right are the tapes, CDs, batteries and
  headphones that fit, on you and in the containers around you: tap one to put it in (your character
  fetches it first), or hold and drag it onto its slot. Tap the battery or headphones to take them out.
- **Ovens and microwaves**: **Settings** opens the oven's dials on the bottom screen. Drag a dial, tap a
  number on its ring, or use **‹ ›** to step one mark; **Turn on** / **Turn off** and **°F / °C** are in
  the panel too. On the right is what's inside, with its cooking bars (**Open ›** shows it on the
  Inventory tab). An oven's timer only rings when it runs out; a microwave turns itself off.
- **Vehicle Mechanics**: opens on **Here**, with every part of the car coloured by its condition and a
  list beside it. Tap a part to install, uninstall or repair it, or to inflate a tire; you see the
  tools and skills it needs and your chances first. While you work there are speed buttons, and you can
  use the other tabs; tap **Here** to go back to the car. Walking away closes it.
- **AC/Heater and lightbar**: these buttons on the **Vehicle** tab open a card on the bottom screen. Turn
  the AC's dial from cold (blue) to hot (red) and tap **Turn on**; it needs the engine running or the
  key in, and open windows work against it. In a police car, fire truck or ranger's car, **Lightbar** has
  buttons for the siren and the lights.
- **Newspapers, magazines and flyers**: when you finish reading one, its printed page opens on the
  bottom screen (drag to move, pinch to zoom). **Text** switches to an easy-to-read text version. A
  flyer for a place has **Show on map**, which marks it on your map.
- **Questions** such as "Are you sure you want to sleep?" or "Delete all these items?" appear as a
  card; tap Yes or No, or answer with the controller.
- **Info** on a generator, campfire, barbecue, plant or animal track, and a CD's or tape's back cover,
  opens as a card: fuel and condition bars, what a generator powers, a plant's water and pests.
- **Exercise**: on the **Status** tab, under your injuries. Pick an exercise (ones that need a barbell
  or dumbbells are greyed until you have one), set the minutes and **Start**; while it runs,
  **> >> >>>** speed up the game.
- **Set Alarm** on a clock or watch opens the alarm panel for that clock.
- **Voice chat** (multiplayer): add it to the Deck to switch your mic on and off with one tap. On, it
  sends whenever it hears you talk.


## About

The setup screen's **About** card has the source code, the open-source licences, the user guide, and
a Ko-fi link if you'd like to support ZomboidDS (it never unlocks anything: everything is free).
