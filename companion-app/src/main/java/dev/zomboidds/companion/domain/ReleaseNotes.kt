package dev.zomboidds.companion.domain

/**
 * One release as the app's "What's new" shows it: short versions of the GitHub release notes,
 * without the install steps. [notes] may mark words **bold**. [date] is null until released.
 */
data class Release(val version: String, val title: String, val date: String?, val notes: List<String>)

/**
 * Newest first. The next release collects its notes at the top as they're made, undated; when
 * releasing, give it its final version (same as versionName), date and title.
 */
val RELEASES = listOf(
    Release("1.8.0", "", null, listOf(
        "**Vehicle Mechanics** opens on the bottom screen: the car with every part in its condition's colour, and a list beside it. Tap a part to uninstall, install or repair it, with what you need and your chances next to it. The speed buttons are there while you work, and other tabs stay free: tap Here to go back to the car.",
        "**Vehicles on Here:** stand next to a car and Here shows a card for it: Vehicle Mechanics, Enter Vehicle, open or lock the door, hood or trunk, smash a window, fuel, attach a trailer and more.",
        "**AC/Heater and lightbar** in a vehicle open on the bottom screen: the AC's dial from cold to hot, and one tap for each siren and light mode.",
        "**Unlocked** in Craft and Build: shows what you have the skills for, also when you don't have the materials yet.",
        "Craft and Build remember your search and filters when you look at another screen.",
        "Recipes now say when they need a surface or more light.",
        "Device Options works with mods that have their own radio or music window (True Music's boombox): **Open in the game** opens it.",
        "Fixed: crafting and building times were shown ten times too long.",
        "Fixed: getting out of a vehicle could open a tab you had used earlier. You now stay on Here.",
    )),
    Release("1.7.0", "A closer look", "27 Nov 2026", listOf(
        "**Status ▾** has two new pages: **Info** (profession, traits, weight, kills, time survived; change your hair and beard) and **Skills** (every skill with its level and XP; tap one for the details).",
        "**Temperature** is on the Status tab: your core temperature, and when you're cold, hot or wet, your insulation, wind resistance and wetness. Tap it for the coldest body parts.",
        "**Item details:** tap an item, then switch **Move to** to **Details** to see its condition, sharpness, damage, food values, wetness, ammo and more.",
        "**Search** in Craft and Build, with a keyboard on the bottom screen.",
        "**Bigger items:** the new **View** button in the inventory has a Large size for tiles and their names. The container layout and grid or list moved into View too, which leaves more room for your bags.",
        "Fewer accidental selections while scrolling. To draw a selection box, hold empty space first, then drag.",
        "Swiping in from the side of the bottom screen no longer sends the game to the background.",
        "**Items from mods** now show their icons.",
    )),
    Release("1.6.1", "Easier setup", "17 Nov 2026", listOf(
        "Smoother setup: if ZomboidDS is open on the top screen, it offers to move to the bottom screen. Added a button to open Zomdroid.",
        "Added a **User guide** button.",
    )),
    Release("1.6.0", "Tying up loose screens", "12 Nov 2026", listOf(
        "**Ovens and microwaves:** Settings now opens on the bottom screen, with the oven's dials for temperature and timer. **Turn on** / **Turn off** and °F / °C are there too, and on the right what's inside, with its cooking bars.",
        "**Newspapers, magazines and flyers** open on the bottom screen once read: the printed page (drag to move, pinch to zoom), **Text** to read it comfortably, and **Show on map** for the place a flyer advertises.",
        "**Questions** like \"Are you sure you want to sleep?\" or \"Delete all these items?\" now show on the bottom screen. Tap Yes or No, or answer with the controller as before.",
        "**Info** on a generator, campfire, barbecue, plant or animal track, and a CD's or tape's back cover, opens as a card on the bottom screen: fuel and condition with bars, what a generator powers, a plant's water and pests.",
        "**Exercise** is on the Status tab: pick an exercise, see your regularity, set the minutes and Start. Ones that need a barbell or dumbbells are greyed until you have one.",
        "**Set Alarm** on a clock or watch opens the alarm panel on the bottom screen, for that clock, also one on a shelf.",
        "**Voice chat on the Deck:** in multiplayer, add **Voice chat** to the Deck to switch your mic on and off with one tap. On, it sends whenever it hears you talk, so there's no key to hold.",
    )),
    Release("1.5.1", "All decked out", "26 Oct 2026", listOf(
        "**Pin to the tab bar:** hold a command on the Deck, like **Weapons**, to pin it at the end of the tab bar. It's there on every tab: Weapons shows what's in your hands, and a tap opens your hotbar over what you're looking at.",
        "Up to two pins. To unpin, hold the pin, or hold the command on the Deck.",
        "**Weapons** shows the weapon in your hands, also when you equipped it from your inventory. Then a line above your hotbar says so, with **Put away**.",
        "**New on the Deck:** **Auto-walk** (keeps walking the way you were going) and **Drop held** (drops what's in your hands, never a favourite; asks first). Then it turns into **Pick up again**: one tap puts them back in your hands while they're nearby.",
        "**Emotes** on the Deck: the emote wheel's emotes, by group, one tap each. Hold an emote to add it to **Favourites** (up to 6).",
        "In **Add or edit**, numbers beside your commands show which row of the Deck each one lands in.",
        "Performance and stability improvements.",
    )),
    Release("1.5.0", "TVs, radios and your tab order", "23 Oct 2026", listOf(
        "**TVs, radios and CD players:** Device Options now opens on the bottom screen. Turn it on, pick a channel, set the volume, or tune a radio with the number pad and save the station. Tapes, CDs, batteries and headphones on you or nearby are listed on the right: tap one to put it in, or drag it onto its slot.",
        "**Tabs can now be reordered:** hold any tab, then drag them into the order you like. **Reset** puts them back.",
        "The app opens on the tab you were on last.",
        "**Build 42.21:** ZombieBuddy 2.3.3 doesn't load ZomboidDS there. The setup list now tells you when ZombieBuddy needs an update and gets 2.3.4, which fixes it. Once everything is set up, the list folds into one line.",
        "There's a ZomboidDS Discord now: **Join the Discord** in the About card.",
        "**Fixed:** the setup screen flickered every few seconds.",
    )),
    Release("1.4.0", "Build, Tailor and Here", "8 Oct 2026", listOf(
        "**Build:** tap **Craft ▾** and pick Build for the build menu. Wood Chair (Shoddy, Poor, Good) is one tile; pick the version in its panel. **Place** brings up the placement cursor on the top screen: d-pad moves, LB/RB turn, A builds, B stops.",
        "**Tailor:** **Craft ▾** → Tailor shows your clothes, worn and in your bags, with their holes and patches, and your needle, thread and fabric. Tap one to see each body part it covers, then tap a part to patch a hole, add padding or remove a patch. **Inspect** in an item's panel opens it too.",
        "**Here** holds still: each object keeps its place as you move. What's in front of you goes on top once you've faced it for a second. **Disassemble** and other loose actions sit in a row at the bottom. While you touch the screen, nothing moves.",
        "**Fixed:** Android could say ZomboidDS isn't responding when you pressed controller buttons while the game wasn't running.",
        "**Fixed:** opening a car's trunk opened the game's loot window on the top screen. It opens on the bottom screen now, like Loot.",
        "**Fixed:** a container that appeared or went away nearby (like an opened or closed trunk) showed up in the app only after you moved or turned.",
        "**Fixed:** with the Thor's focus setting on Automatic, the layout menus (inventory layout, map position) took the controller away from the game.",
        "**Fixed:** food didn't age while you used the app instead of the game's inventory window: frozen food never thawed, and everything could rot at once later. Food ages, freezes and thaws normally again, and wet clothes in your bags dry.",
    )),
    Release("1.3.1", "Food, drinks and stacks", "3 Oct 2026", listOf(
        "**Food** says how fresh and cooked it is in its name, \"Steak (Fresh, Cooked)\". In the list the words are coloured, on a tile the corner says Cooked, Uncooked or Burnt.",
        "**In the oven:** a bar on the food fills while it cooks and turns red once it starts burning.",
        "**Bottles and pots** show how full they are: \"0.3 / 0.6 L\" in the list, a bar on the tile, and what's in them.",
        "**Part of a stack:** in an item's panel, each place under Move to has **1** and half. Or tap a stack's **×5** to unfold it and pick, drag or move single items.",
        "**Read books** and watched tapes get a tick.",
        "Items you set **Unwanted** in the game are faded.",
        "**Fixed:** with Worn unfolded in the list view, swiping on your clothes didn't scroll.",
    )),
    Release("1.3.0", "Map", "30 Sep 2026", listOf(
        "**Map:** the minimap on the bottom screen. It follows you (or your car), and only shows what you've explored.",
        "It sits beside **Here**, left or right, or on a tab of its own: the button in the map's corner moves it.",
        "Zoom with + and −, drag to look around. The star shows your map symbols and notes, and place names.",
        "It shows on saves that allow the minimap. For other saves, tick **Map on every save** in **Options → Mods → ZomboidDS**.",
        "**Inventory layouts:** the button next to Put all picks top and bottom, **side by side**, or one at a time.",
        "**What's new** after an update, with every earlier version. It's also in the About card.",
        "**Fixed:** tapping Worn in list view didn't unfold your clothes in the top-and-bottom layout.",
    )),
    Release("1.2.1", "Pick several items", "28 Sep 2026", listOf(
        "**Hold to pick:** hold an item and let go without moving to pick it. Then tap other items to add or remove them.",
        "**Box select:** draw a box from empty space over items to pick them together.",
        "**N selected ›** opens what you can do with the group: move them all, or their menu (drop, eat, ...). ✕ or a tap on empty space clears the pick.",
        "**Drag** one picked item and the rest come along.",
    )),
    Release("1.2.0", "Drag and drop", "26 Sep 2026", listOf(
        "**Tap an item** and the panel lists everywhere it can go: your bags and key ring, then the containers around you. One tap moves it.",
        "**Hold an item and drag it** onto a container's tab, or onto the other open container. Places it can go light up green.",
        "**An item's main uses are buttons**: eat, drink, wear, read, apply bandage, reload, ... Buttons with › unfold the choices.",
        "**Deck** moved to the middle of the tabs, and **Weapons** is on it by default.",
    )),
    Release("1.1.0", "Here and the Deck", "26 Sep 2026", listOf(
        "**Here** is its own tab: what you can do where you stand, as cards per object (fridge, sink, door, ...), updating as you walk.",
        "**In a car** it becomes **Vehicle**: speed, engine and fuel, and the car's own menu as big buttons.",
        "**The command deck:** the speed buttons, the time and your alarm (with a watch), and the commands you pick under **Add or edit**: zoom, search mode, flashlight, map, sit, shout, drop bag, weapons, alarm.",
        "**Take all** puts things in the bag you have open, same as Loot all.",
    )),
    Release("1.0.1", "Take all fix", "26 Sep 2026", listOf(
        "**Take all** puts everything into the container you have selected (a bag, for example), same as Loot all.",
        "In the **Single** layout, picking one of your bags makes it where Take all goes.",
    )),
    Release("1.0.0", "First release", "25 Sep 2026", listOf(
        "**Inventory:** your bags and every container around you, with the game's icons. Move items with a tap, use them through their menu. The controller's Loot button opens the container here.",
        "**Deck:** the speed buttons, and what you can do where you stand.",
        "**Status:** your moodles, your body with its injuries, and how to treat them.",
        "**Craft:** the recipes you can make with what's in reach, and crafting them.",
        "**Vehicle:** speed, fuel and engine while you drive.",
    )),
)
