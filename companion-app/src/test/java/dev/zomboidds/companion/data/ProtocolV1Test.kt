package dev.zomboidds.companion.data

import dev.zomboidds.companion.domain.HealthLine
import dev.zomboidds.companion.domain.DetailRow
import dev.zomboidds.companion.domain.MenuPill
import dev.zomboidds.companion.domain.CookState
import dev.zomboidds.companion.domain.Cooking
import dev.zomboidds.companion.domain.FluidFill
import dev.zomboidds.companion.domain.Freshness
import dev.zomboidds.companion.domain.tileName
import dev.zomboidds.companion.domain.HealthTone
import dev.zomboidds.companion.domain.MoodleTone
import dev.zomboidds.companion.domain.HereState
import dev.zomboidds.companion.domain.GameSpeed
import dev.zomboidds.companion.domain.TimeState
import dev.zomboidds.companion.domain.DeckClock
import dev.zomboidds.companion.domain.DeckCommand
import dev.zomboidds.companion.domain.HotbarSlot
import dev.zomboidds.companion.domain.HotbarItem
import dev.zomboidds.companion.domain.AlarmClock
import dev.zomboidds.companion.domain.Emote
import dev.zomboidds.companion.domain.HandItem
import dev.zomboidds.companion.domain.Hands
import dev.zomboidds.companion.domain.CommandResult
import dev.zomboidds.companion.domain.ContainerKind
import dev.zomboidds.companion.domain.GameEvent
import dev.zomboidds.companion.domain.GameState
import dev.zomboidds.companion.domain.ItemAction
import dev.zomboidds.companion.domain.ItemCommand
import dev.zomboidds.companion.domain.MapPosition
import dev.zomboidds.companion.domain.MediaSlot
import dev.zomboidds.companion.domain.MediaKind
import dev.zomboidds.companion.domain.HeadphoneSlot
import dev.zomboidds.companion.domain.GridPower
import dev.zomboidds.companion.domain.DrawerItem
import dev.zomboidds.companion.domain.DrawerFit
import dev.zomboidds.companion.domain.DeviceWhere
import dev.zomboidds.companion.domain.DeviceControl
import dev.zomboidds.companion.domain.DeviceBattery
import dev.zomboidds.companion.domain.CarControl
import dev.zomboidds.companion.domain.CarControlsState
import dev.zomboidds.companion.domain.OvenControl
import dev.zomboidds.companion.domain.withDegrees
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProtocolV1Test {

    /** The shared contract fixtures; unit tests run with the module directory as working directory. */
    private fun fixture(name: String) = File("../protocol/fixtures/$name").readText()

    private fun applyAll(vararg fixtures: String) =
        fixtures.fold(GameState()) { state, name -> ProtocolV1.apply(state, fixture(name)) }

    @Test
    fun `fixtures build up the game state`() {
        val state = applyAll("hello.json", "session.json", "player.json")

        assertEquals("b42", state.bridge?.adapter)
        assertEquals(true, state.session?.inGame)
        assertEquals("42.12", state.session?.gameVersion)
        assertTrue("cmd.equip" in state.session!!.capabilities)
        assertEquals(87.5f, state.player?.health)
        assertEquals(0.34f, state.player?.thirst)
    }

    @Test
    fun `leaving the game clears player data`() {
        val inGame = applyAll("hello.json", "session.json", "player.json")
        val atMenu = ProtocolV1.apply(inGame, """{"v":1,"type":"session","seq":9,"data":{"inGame":false}}""")

        assertFalse(atMenu.session!!.inGame)
        assertNull(atMenu.player)
        assertEquals(inGame.bridge, atMenu.bridge)
    }

    @Test
    fun `hello starts from a clean state`() {
        val state = ProtocolV1.apply(applyAll("hello.json", "session.json", "player.json"), fixture("hello.json"))
        assertNull(state.session)
        assertNull(state.player)
    }

    @Test
    fun `unknown message types are ignored`() {
        val before = applyAll("hello.json")
        assertSame(before, ProtocolV1.apply(before, """{"v":1,"type":"from_the_future","data":{}}"""))
    }

    @Test
    fun `empty Lua tables are accepted where objects or lists are meant`() {
        // Lua sends {} as [] (it can't tell them apart).
        val state = ProtocolV1.apply(GameState(), """{"v":1,"type":"player","data":{"health":50,"stats":[]}}""")
        assertEquals(50f, state.player?.health)
        assertNull(state.player?.hunger)

        val session = ProtocolV1.apply(GameState(), """{"v":1,"type":"session","data":{"inGame":true,"capabilities":[]}}""")
        assertTrue(session.session!!.capabilities.isEmpty())
    }

    @Test
    fun `item actions come from the game side`() {
        val items = applyAll("inventory.json").inventory!!.items
        assertEquals(listOf(ItemAction.UNEQUIP, ItemAction.DROP), items.first { it.name == "Axe" }.actions)
        assertEquals(
            listOf(ItemAction.EQUIP_PRIMARY, ItemAction.EQUIP_SECONDARY, ItemAction.DROP),
            items.first { it.name == "Beans" }.actions,
        )
    }

    @Test
    fun `unknown actions from a newer mod are skipped`() {
        val state = ProtocolV1.apply(GameState(), """{"v":1,"type":"inventory","data":{"items":[
            {"id":1,"name":"Pan","actions":["cook","drop"]}]}}""")
        assertEquals(listOf(ItemAction.DROP), state.inventory!!.items.single().actions)
    }

    @Test
    fun `commands encode like the shared fixture`() {
        val encoded = ProtocolV1.encode("c-17", ItemCommand(10234, ItemAction.EQUIP_PRIMARY))
        val fixture = fixture("command_equip.json")
        fun normalize(json: String) = kotlinx.serialization.json.Json.parseToJsonElement(json)
        assertEquals(normalize(fixture), normalize(encoded))
    }

    @Test
    fun `command results decode as replies`() {
        val reply = ProtocolV1.decode(fixture("command_result.json")) as ProtocolV1.ServerMessage.Reply
        assertEquals("c-17", reply.id)
        assertEquals(CommandResult.Failed("item not found"), reply.result)
    }

    @Test
    fun `vehicle fixtures map to driving and on foot`() {
        val driving = applyAll("vehicle_driving.json").vehicle as dev.zomboidds.companion.domain.Vehicle.Driving
        assertEquals("Chevalier Nyala", driving.name)
        assertEquals(42f, driving.speedKmh)
        assertEquals(0.63f, driving.fuel)
        assertTrue(driving.engineRunning && driving.isDriver)

        assertSame(dev.zomboidds.companion.domain.Vehicle.OnFoot, applyAll("vehicle_driving.json", "vehicle_on_foot.json").vehicle)
    }

    @Test
    fun `item menu replies carry the game's menu`() {
        val reply = ProtocolV1.decode(fixture("item_menu_result.json")) as ProtocolV1.ServerMessage.Reply
        assertEquals(CommandResult.Ok, reply.result)
        val menu = ProtocolV1.itemMenu(reply.data)
        assertEquals("m7", menu.menuId)
        assertEquals(listOf("Read", "Eat", "Rip into sheets", "Drop"), menu.options.map { it.name })
        assertEquals(
            listOf(MenuPill.ACTION, MenuPill.ACTION, null, MenuPill.DROP),
            menu.options.map { it.pill },
        )
        assertEquals(listOf("2.1", "2.2"), menu.options[1].children.map { it.id })
        assertFalse(menu.options[2].enabled)
        assertEquals("Requires a knife", menu.options[2].tooltip)
        assertEquals(
            listOf(
                DetailRow("Encumbrance", value = "0.5"),
                DetailRow("Condition", bar = 0.85f, tone = 0.85f),
                DetailRow("Limited impact when used one-handed."),
                DetailRow("Tainted", tone = 0f),
            ),
            menu.details,
        )
    }

    @Test
    fun `menu requests encode their arguments`() {
        fun parse(json: String) = kotlinx.serialization.json.Json.parseToJsonElement(json).toString()
        assertEquals(
            parse("""{"v":1,"type":"command","id":"c-1","name":"item_menu","args":{"itemId":42}}"""),
            parse(ProtocolV1.encode("c-1", ProtocolV1.itemMenuRequest(listOf(42)))),
        )
        assertEquals(
            parse("""{"v":1,"type":"command","id":"c-2","name":"item_menu","args":{"itemId":42,"itemIds":[42,43]}}"""),
            parse(ProtocolV1.encode("c-2", ProtocolV1.itemMenuRequest(listOf(42, 43)))),
        )
        assertEquals(
            parse("""{"v":1,"type":"command","id":"c-2","name":"menu_select","args":{"menuId":"m7","optionId":"2.1"}}"""),
            parse(ProtocolV1.encode("c-2", ProtocolV1.menuSelectRequest("m7", "2.1"))),
        )
    }

    @Test
    fun `containers list what the game's windows show`() {
        val containers = applyAll("containers.json").containers!!
        assertEquals(listOf("Inventory", "School Bag", "Shelves", "Crate", "Floor", "Oven"), containers.map { it.name })
        assertEquals(
            listOf(ContainerKind.INVENTORY, ContainerKind.BAG, ContainerKind.NEARBY, ContainerKind.NEARBY, ContainerKind.FLOOR, ContainerKind.NEARBY),
            containers.map { it.kind },
        )
        assertNull("the inventory's items are in the inventory message", containers[0].items)
        assertEquals(listOf("Book", "Pen"), containers[2].items!!.map { it.name })
        assertEquals(50f, containers[2].capacity)
        assertTrue(containers[3].locked)
        assertNull("locked containers can't be looked into", containers[3].items)
        assertEquals(emptyList<Any>(), containers[4].items)
    }

    @Test
    fun `unknown container kinds from a newer mod count as nearby`() {
        val state = ProtocolV1.apply(GameState(),
            """{"v":1,"type":"containers","data":{"containers":[{"id":"c9","kind":"trunk","name":"Trunk"}]}}""")
        assertEquals(ContainerKind.NEARBY, state.containers!!.single().kind)
    }

    @Test
    fun `deck carries the game's clock and commands`() {
        val deck = applyAll("deck.json").deck!!
        assertEquals(DeckClock("14:25", "July 9", "07:00"), deck.clock)
        assertEquals(13, deck.commands.size)
        assertEquals(listOf("friendly", "hostile", "group", "signal"), deck.emotes.map { it.id })
        assertEquals(Emote("wavehi", "Wave Hi", "emotes/wavehello"), deck.emotes[0].emotes[0])
        assertEquals(8, deck.emotes.single { it.id == "signal" }.emotes.size)
        assertEquals(4, deck.hotbar.size)
        assertEquals(HotbarSlot(1, "Back", HotbarItem("Axe", "Item_Axe"), inHand = true), deck.hotbar[0])
        assertEquals("an empty slot has no item", null, deck.hotbar[3].item)
        assertEquals(AlarmClock("Digital Watch", 7, 0, on = true), deck.alarmClock)
        assertEquals("what's in the hands, also when it's not on the hotbar",
            Hands(HandItem("Axe", "Item_Axe", onHotbar = true), HandItem("Hunting Knife", "Item_HuntingKnife", onHotbar = false)), deck.hands)
        assertEquals(null, deck.commands.first { it.id == "drop_held" }.pickUp)
        val dropped = ProtocolV1.apply(GameState(),
            """{"v":1,"type":"deck","data":{"commands":[{"id":"drop_held","name":"Drop","pickUp":[{"name":"Duffel Bag","icon":"Item_Duffelbag"}]}]}}""").deck
        assertEquals("what Drop held can pick up again", listOf(HotbarItem("Duffel Bag", "Item_Duffelbag")), dropped?.commands?.single()?.pickUp)
        val emptyHands = ProtocolV1.apply(GameState(), """{"v":1,"type":"deck","data":{"commands":[],"hands":[]}}""").deck
        assertEquals("empty hands arrive as an empty Lua table, []", Hands(null, null), emptyHands?.hands)
        assertEquals(DeckCommand("search_mode", "Toggle Search Mode", "Search_Icon_Off", available = true, on = true), deck.commands[2])
        assertEquals(null, deck.commands[0].on)
        assertEquals(false, deck.commands.first { it.id == "drop_bag" }.available)

        val noWatch = ProtocolV1.apply(GameState(), """{"v":1,"type":"deck","data":{"commands":[{"id":"map","name":"Map"},{"name":"no id"}]}}""")
        assertEquals("no watch, no clock", null, noWatch.deck!!.clock)
        assertEquals("commands without an id are dropped", listOf("map"), noWatch.deck!!.commands.map { it.id })
    }

    @Test
    fun `time carries the game's speed`() {
        assertEquals(TimeState(GameSpeed.FAST, canChange = true), applyAll("time.json").time)
        val unknown = ProtocolV1.apply(GameState(), """{"v":1,"type":"time","data":{"speed":9}}""")
        assertEquals("a speed from a newer game is unknown, not a crash", TimeState(null, false), unknown.time)
        assertEquals(
            kotlinx.serialization.json.Json.parseToJsonElement("""{"v":1,"type":"command","id":"c-1","name":"set_speed","args":{"speed":0}}"""),
            kotlinx.serialization.json.Json.parseToJsonElement(ProtocolV1.encode("c-1", ProtocolV1.setSpeedRequest(GameSpeed.PAUSED))),
        )
    }

    @Test
    fun `map carries the player's position and the save's map rules`() {
        assertEquals(MapPosition(10745.3f, 9960.7f, 0, 90, miniMapAllowed = true, worldMapAllowed = true), applyAll("map.json").mapPosition)
        val noPosition = ProtocolV1.apply(GameState(), """{"v":1,"type":"map","data":{"miniMap":true}}""")
        assertNull("without a position there's nothing to show", noPosition.mapPosition)
    }

    @Test
    fun `explored unpacks the game's seen-areas bits`() {
        val explored = applyAll("explored.json").explored!!
        assertTrue("unit (0, 0) visited", explored.isUnitSeen(0, 0))
        assertTrue("unit (7, 1) known from a map", explored.isUnitSeen(7, 1))
        assertFalse(explored.isUnitSeen(1, 0))
        assertFalse(explored.isUnitSeen(6, 1))
        assertFalse("outside the world", explored.isUnitSeen(8, 0))
        assertFalse("outside the world", explored.isUnitSeen(-1, 0))
        val broken = ProtocolV1.apply(GameState(), """{"v":1,"type":"explored","data":{"width":8,"height":2,"bits":"not base64!"}}""")
        assertNull("broken data is dropped, not a crash", broken.explored)
    }

    @Test
    fun `map symbols carry the player's icons and notes`() {
        val symbols = applyAll("map_symbols.json").mapSymbols
        assertEquals("a kind from a newer mod is skipped", 2, symbols.size)
        val star = symbols[0]
        assertEquals("LootableMaps/map_star", star.icon)
        assertEquals(listOf(0.8f, 0.1f, 0.1f, 1f), star.color)
        val note = symbols[1]
        assertEquals("Safehouse", note.text)
        assertNull(note.icon)
        assertEquals(15f, note.rotation)
        assertEquals(0f, note.anchorX)
    }

    @Test
    fun `health lists the game's injury lines with their tone`() {
        val parts = applyAll("health.json").health!!.parts
        assertEquals(listOf("Left Hand", "Right Shin"), parts.map { it.name })
        assertEquals(HealthLine("Scratched (Severe)", HealthTone.BAD), parts[0].lines[0])
        assertEquals(HealthTone.GOOD, parts[1].lines[0].tone)
        val empty = ProtocolV1.apply(GameState(), """{"v":1,"type":"health","data":{"parts":[]}}""")
        assertEquals("no injuries is an empty list, not unknown", emptyList<Any>(), empty.health!!.parts)
    }

    @Test
    fun `food carries its freshness, other items none`() {
        val items = applyAll("inventory_full.json").inventory!!.items
        assertEquals(Freshness.STALE, items.first { it.tileName == "Bread" }.freshness)
        assertEquals(Freshness.ROTTEN, items.first { it.tileName == "Banana" }.freshness)
        assertEquals(null, items.first { it.name == "Axe" }.freshness)
    }

    @Test
    fun `food and drinks carry the game's name, cooking and fill`() {
        val items = applyAll("inventory_full.json").inventory!!.items
        val chicken = items.first { it.tileName == "Chicken" }
        assertEquals("Chicken (Fresh, Uncooked)", chicken.name)
        assertEquals("Fresh", chicken.freshnessText)
        assertEquals(Cooking(CookState.UNCOOKED, "Uncooked", progress = 0.62f), chicken.cooking)
        assertEquals(CookState.BURNT, items.first { it.tileName == "Bacon" }.cooking?.state)
        val water = items.first { it.name == "Water Bottle (Water)" }.fluid!!
        assertEquals(0.5f, water.fraction, 0.001f)
        assertEquals("Water", water.name)
        assertEquals(Triple(0.4f, 0.6f, 0.85f), water.color)
        val empty = items.first { it.name == "Empty Water Bottle" }
        assertEquals(0f, empty.fluid!!.fraction, 0f)
        assertNull(empty.fluid!!.name)
        val axe = items.first { it.name == "Axe" }
        assertNull(axe.shortName)
        assertNull(axe.cooking)
        assertNull(axe.fluid)
        assertEquals("Axe", axe.tileName)
        val burning = applyAll("containers.json").containers!!.flatMap { it.items.orEmpty() }.first { it.tileName == "Steak" }.cooking!!
        assertTrue(burning.burning)
        assertEquals(0.35f, burning.progress!!, 0.001f)
    }

    @Test
    fun `read and unwanted items are marked`() {
        val items = applyAll("inventory_full.json").inventory!!.items
        assertTrue(items.first { it.name == "Book" }.read)
        assertTrue(items.first { it.name == "Newspaper" }.unwanted)
        assertFalse(items.first { it.name == "Magazine" }.read)
        assertFalse(items.first { it.name == "Magazine" }.unwanted)
    }

    @Test
    fun `fluid amounts read like the game's tooltip`() {
        val locale = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.US)
        try {
            assertEquals("0.3 / 0.6 L", FluidFill(0.3f, 0.6f).amountText())
            assertEquals("0 / 0.6 L", FluidFill(0f, 0.6f).amountText())
            assertEquals("2.5 / 5 L", FluidFill(2.5f, 5f).amountText())
            assertEquals("12.5 / 20 L", FluidFill(12.5f, 20f).amountText())
        } finally {
            java.util.Locale.setDefault(locale)
        }
    }

    @Test
    fun `crafting replies become the recipe list and a recipe's details`() {
        val list = (ProtocolV1.decode(fixture("craft_list_result.json")) as ProtocolV1.ServerMessage.Reply)
            .let { ProtocolV1.recipeList(it.data) }
        assertEquals(listOf("Rip Clothing", "Crude Stone Axe", "Log Sled"), list.recipes.map { it.name })
        assertEquals(listOf(true, false, false), list.recipes.map { it.canCraft })
        assertEquals(listOf(true, false, true), list.recipes.map { it.unlocked })
        assertEquals("Assembly", list.categories[1].name)
        val axe = (ProtocolV1.decode(fixture("craft_recipe_result.json")) as ProtocolV1.ServerMessage.Reply)
            .let { ProtocolV1.recipeDetails(it.data) }
        assertEquals(listOf(true, false, true), axe.inputs.map { it.ok })
        assertEquals(5, axe.inputs[2].others)
        assertEquals("Stone Axe", axe.outputs.single().name)
        assertEquals(false, axe.skills.single().ok)
        assertEquals(2, axe.seconds)
        assertEquals(listOf(dev.zomboidds.companion.domain.RecipeBlocker.SURFACE), axe.blockers)
    }

    @Test
    fun `build replies group a thing's versions`() {
        val list = (ProtocolV1.decode(fixture("build_list_result.json")) as ProtocolV1.ServerMessage.Reply)
            .let { ProtocolV1.buildList(it.data) }
        assertEquals(190, list.recipes.size)
        val chair = list.groups.single { it.key == "Wood_Chair" }
        assertEquals("Wood Chair", chair.name)
        assertEquals(listOf("Shoddy", "Poor", "Good"), chair.versions.map { it.version })
        assertEquals(listOf(1, 3, 6), chair.versions.map { it.skill?.level })
        assertEquals("the best version you can build", "Base.Wood_Chair_Lvl2", chair.preferred.id)
        val crate = list.groups.single { it.key == "Wood_Crate" }
        assertEquals("a version without brackets keeps its name", listOf("Shoddy", null), crate.versions.map { it.version })
        val bench = list.groups.single { it.key == "Base.Log_Bench" }
        assertEquals("one version: its own name", "Log Bench", bench.name)
        assertTrue(list.groups.size < list.recipes.size)

        val door = (ProtocolV1.decode(fixture("build_recipe_result.json")) as ProtocolV1.ServerMessage.Reply)
            .let { ProtocolV1.buildRecipeDetails(it.data) }
        assertTrue("canBuild reads as can make", door.canCraft)
        assertEquals(1, door.max)
        assertTrue(door.inputs[0].keep)
    }

    @Test
    fun `building says what's being placed, and nothing as an empty table`() {
        val placing = applyAll("building.json").placing!!
        assertEquals("Log Bench", placing.name)
        assertTrue(placing.blocked)
        assertEquals(listOf("Log"), placing.missing)
        val placed = GameState(placing = placing)
        assertNull(ProtocolV1.apply(placed, """{"v":1,"type":"building","data":{}}""").placing)
        assertNull("an empty Lua table can come as a list", ProtocolV1.apply(placed, """{"v":1,"type":"building","data":[]}""").placing)
    }

    @Test
    fun `moodles come with the game's texts, colours and images`() {
        val moodles = applyAll("moodles.json").moodles!!
        assertEquals(listOf("Bleeding", "Peckish", "Drowsy"), moodles.list.map { it.name })
        val bleeding = moodles.list[0]
        assertEquals("Moodles/128/Status_Bleeding", bleeding.icon)
        assertEquals(MoodleTone.BAD, bleeding.tone)
        assertEquals(2, bleeding.level)
        assertEquals(listOf(0.608f, 0.392f, 0.392f), bleeding.color)
        assertEquals("Moodles/128/_Moodles_BGsolid", moodles.background)
        val none = ProtocolV1.apply(GameState(), """{"v":1,"type":"moodles","data":{"moodles":[]}}""")
        assertEquals("no moodles is an empty list, not unknown", emptyList<Any>(), none.moodles!!.list)
    }

    @Test
    fun `character info comes with the game's profession, traits and styles`() {
        val info = applyAll("character.json").character!!
        assertEquals("Jake Ward", info.name)
        assertEquals("profession_hammer2", info.professionIcon)
        assertEquals(dev.zomboidds.companion.domain.WeightTrend.UP, info.weightTrend)
        assertEquals(8, info.traits.size)
        assertEquals(dev.zomboidds.companion.domain.TraitTone.BAD, info.traits.first { it.name == "Smoker" }.tone)
        assertEquals("Full Beard", info.beard)
        assertEquals(1284, info.kills)
    }

    @Test
    fun `skills come grouped with level, XP and multipliers`() {
        val skills = applyAll("skills.json").skills!!
        assertEquals(listOf("Passive", "Agility", "Combat", "Crafting"), skills.groups.map { it.name })
        val carpentry = skills.groups.last().skills.first()
        assertEquals(8, carpentry.level)
        assertEquals(0.62f, carpentry.progress, 0.001f)
        assertEquals(3f, carpentry.multiplier)
        val strength = skills.groups.first().skills.last()
        assertNull("level 10 has nothing to go", strength.xpNeeded)
        assertEquals(0f, strength.progress)
    }

    @Test
    fun `temperature reads cold below the game's 36_5 and shows the player's unit`() {
        val temperature = applyAll("temperature.json").temperature!!
        assertEquals(dev.zomboidds.companion.domain.TemperatureState.COLD, temperature.state)
        assertEquals("35.6 °C", temperature.format(temperature.core).replace(',', '.'))
        assertEquals("the average over the parts", 0.268f, temperature.insulation!!, 0.001f)
        val fahrenheit = temperature.copy(celsius = false)
        assertEquals("96.1 °F", fahrenheit.format(35.6f).replace(',', '.'))
        assertNull(ProtocolV1.apply(GameState(), """{"v":1,"type":"temperature","data":[]}""").temperature)
    }

    @Test
    fun `here carries the world menu while watched`() {
        val here = applyAll("here.json").here!!
        assertEquals("m9", here.menu!!.menuId)
        assertEquals(listOf("Sit on chair", "Door", "Disassemble"), here.menu!!.options.map { it.name })
        val (sit, door, disassemble) = here.menu!!.options
        assertEquals(listOf(null, "9,20,0#4", "list:Disassemble"), listOf(sit.key, door.key, disassemble.key))
        assertEquals("only the door is in front", listOf(false, true, false), listOf(sit.front, door.front, disassemble.front))
        assertEquals("only Disassemble is a list of objects", listOf(false, false, true), listOf(sit.tray, door.tray, disassemble.tray))
        val paused = ProtocolV1.apply(GameState(), """{"v":1,"type":"here","data":{"watching":true,"unavailable":"The game is paused"}}""")
        assertEquals(HereState(null, "The game is paused"), paused.here)
        assertNull(ProtocolV1.apply(GameState(), """{"v":1,"type":"here","data":{"watching":false}}""").here)
    }

    @Test
    fun `show asks the app to open a container`() {
        val message = ProtocolV1.decode(fixture("show.json")) as ProtocolV1.ServerMessage.Event
        assertEquals(GameEvent.ShowInventory("c3"), message.event)
        // Events don't change the game state.
        val before = applyAll("hello.json")
        assertSame(before, ProtocolV1.apply(before, fixture("show.json")))
    }

    @Test
    fun `show asks the app to open a garment`() {
        val message = ProtocolV1.decode(fixture("show_garment.json")) as ProtocolV1.ServerMessage.Event
        assertEquals(GameEvent.ShowGarment(30003), message.event)
    }

    @Test
    fun `tailor replies list the clothes and read a garment`() {
        val list = (ProtocolV1.decode(fixture("tailor_list_result.json")) as ProtocolV1.ServerMessage.Reply)
            .let { ProtocolV1.tailorList(it.data) }
        assertEquals(15, list.garments.size)
        val jacket = list.garments[2]
        assertEquals("Leather Jacket", jacket.name)
        assertTrue(jacket.worn)
        assertEquals(2, jacket.holes)
        assertEquals(1, jacket.patches)
        assertEquals(false, list.garments.single { it.name == "Military Boots" }.repairable)
        assertEquals("carried in a bag", false, list.garments.last().worn)
        assertEquals(listOf("Rag" to 12, "Denim Strips" to 3, "Leather Strips" to 0), list.kit.fabrics.map { it.name to it.count })
        assertTrue(list.kit.needle && list.kit.thread)
        assertEquals(4, list.tailoring)

        val garment = (ProtocolV1.decode(fixture("tailor_garment_result.json")) as ProtocolV1.ServerMessage.Reply)
            .let { ProtocolV1.garment(it.data) }
        assertEquals(30003L, garment.id)
        assertEquals(0.58f, garment.condition)
        assertEquals(null, garment.cantRepair)
        val forearm = garment.parts.single { it.id == "ForeArm_R" }
        assertTrue(forearm.hole)
        assertEquals(0, forearm.bite)
        assertEquals(0.35f, forearm.blood)
        assertEquals("Patch Hole", forearm.sewing?.name)
        assertEquals(forearm.sewing, garment.sewing)
        assertEquals("Leather Strips patch", garment.parts.single { it.id == "Torso_Lower" }.patch)
        assertEquals(40, garment.parts.single { it.id == "Torso_Upper" }.scratch)
    }

    @Test
    fun `transfer requests encode their arguments`() {
        fun parse(json: String) = kotlinx.serialization.json.Json.parseToJsonElement(json).toString()
        assertEquals(
            parse("""{"v":1,"type":"command","id":"c-1","name":"transfer","args":{"itemId":10,"to":"c1"}}"""),
            parse(ProtocolV1.encode("c-1", ProtocolV1.transferRequest(10, "c1"))),
        )
        assertEquals(
            parse("""{"v":1,"type":"command","id":"c-2","name":"transfer_all","args":{"from":"c3","to":"c1"}}"""),
            parse(ProtocolV1.encode("c-2", ProtocolV1.transferAllRequest("c3", "c1"))),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `other protocol versions are rejected`() {
        ProtocolV1.apply(GameState(), """{"v":2,"type":"hello","data":{}}""")
    }

    private fun deviceFixture(name: String) =
        ProtocolV1.deviceState((ProtocolV1.decode(fixture(name)) as ProtocolV1.ServerMessage.Reply).data)

    @Test
    fun `Device Options opens the device panel`() {
        assertEquals(GameEvent.ShowDevice, (ProtocolV1.decode(fixture("show_device.json")) as ProtocolV1.ServerMessage.Event).event)
    }

    @Test
    fun `a TV with a tape playing`() {
        val tv = deviceFixture("device_state_tv.json")
        assertEquals("ValuTech Television", tv.name)
        assertTrue(tv.tv && tv.on && tv.powered)
        assertEquals(GridPower(true, "Has power."), tv.grid)
        assertEquals(MediaSlot(MediaKind.VHS, "VHS: Breaking Points", playing = true, empty = "- NO TAPE -"), tv.media)
        assertEquals(listOf("Triple-N", "WBLN News", "Life and Living TV"), tv.presets.map { it.name })
        // The tape is what's on: no channel is marked while it plays.
        assertNull(tv.tunedPreset)
        assertNull(tv.range)
        assertNull(tv.headphones)
        assertEquals(listOf(true, false), tv.drawer.map { it.onYou })
        assertEquals("Shelves", tv.drawer[1].name)
        assertEquals(DrawerItem(503, "VHS: Home Invaders 2", "Item_Cassette3", DrawerFit.MEDIA), tv.drawer[1].items.single())
    }

    @Test
    fun `a radio in your hand on batteries`() {
        val radio = deviceFixture("device_state_radio.json")
        assertEquals(DeviceWhere.HAND, radio.where)
        assertTrue(radio.modWindow)
        assertEquals(DeviceBattery(0.63f, true), radio.battery)
        assertEquals(88000..108000, radio.range)
        assertEquals("NNR Radio", radio.presets[1].name)
        assertEquals("LBMW - Kentucky Radio", radio.tunedPreset?.name)
        assertEquals(HeadphoneSlot(), radio.headphones)
        assertNull(radio.media)
        assertEquals(3, radio.drawer[0].items[0].count)
        assertEquals(DrawerFit.HEADPHONES, radio.drawer[0].items[1].fits)
    }

    private fun carControlsFixture(name: String) =
        ProtocolV1.carControlsState((ProtocolV1.decode(fixture(name)) as ProtocolV1.ServerMessage.Reply).data)

    @Test
    fun `the AC or lightbar button opens its card`() {
        assertEquals(GameEvent.ShowCarControls,
            (ProtocolV1.decode(fixture("show_car_controls.json")) as ProtocolV1.ServerMessage.Event).event)
    }

    @Test
    fun `the AC without a key, set to cold`() {
        val ac = carControlsFixture("car_controls_climate.json") as CarControlsState.Climate
        assertFalse(ac.on || ac.powered)
        assertEquals(-15, ac.temperature)
        assertEquals(300f, ac.dial.markFor(ac.temperature)!!.angle)
        assertEquals(listOf(-25, -15, -8, 0, 8, 15, 25), ac.dial.byValue.map { it.value })
        assertTrue(ac.info!!.startsWith("Start the vehicle") && ac.warning!!.startsWith("Open vehicle windows"))
    }

    @Test
    fun `the lightbar's sirens and lights`() {
        val bar = carControlsFixture("car_controls_lightbar.json") as CarControlsState.Lightbar
        assertEquals(listOf("Standby", "Yelp", "Wail", "Alarm"), bar.sirens)
        assertEquals(listOf(0, 1, 2, 3), bar.lightModes)
        assertEquals(1 to 2, bar.siren to bar.lights)
        assertEquals("""{"control":"siren","value":3}""", ProtocolV1.carControlsSetRequest(CarControl.Siren(3)).args.toString())
    }

    @Test
    fun `out of the vehicle the car's controls are gone`() {
        assertEquals(CarControlsState.Gone, ProtocolV1.carControlsState(kotlinx.serialization.json.Json.parseToJsonElement("""{"gone":true}""")))
    }

    private fun ovenFixture(name: String) =
        ProtocolV1.ovenState((ProtocolV1.decode(fixture(name)) as ProtocolV1.ServerMessage.Reply).data)

    @Test
    fun `Settings on an oven opens the oven panel`() {
        assertEquals(GameEvent.ShowOven, (ProtocolV1.decode(fixture("show_oven.json")) as ProtocolV1.ServerMessage.Event).event)
    }

    @Test
    fun `an oven, running`() {
        val oven = ovenFixture("oven_state_oven.json")
        assertEquals("Chrome Oven", oven.name)
        assertTrue(oven.on && oven.powered && !oven.microwave)
        assertEquals("c6", oven.container)
        assertEquals(200, oven.temperature)
        assertEquals("400", oven.temperatureText)
        assertEquals("400 °F", oven.withDegrees(oven.temperatureText))
        assertEquals(false, oven.celsius)
        assertEquals(30, oven.timer)
        assertEquals(18, oven.left)
        assertEquals("KnobBGFarhenOvenTemp", oven.temperatureDial.art)
        assertEquals(7, oven.temperatureDial.marks.size)
        assertEquals("250", oven.temperatureDial.marks[1].label)
        assertEquals(16, oven.timerDial.marks.size)
        // 18 minutes left is between the 15 and 20 marks: the knob shows 20, as the game's.
        assertEquals(20, oven.timerDial.markFor(18)?.value)
        assertEquals(15, oven.timerDial.markFor(17)?.value)
    }

    @Test
    fun `a microwave without power`() {
        val mw = ovenFixture("oven_state_microwave.json")
        assertTrue(mw.microwave && !mw.on && !mw.powered)
        // No degrees on a microwave, even if the game sent one.
        assertNull(mw.celsius)
        assertNull(mw.left)
        assertNull(mw.container)
        assertEquals(listOf(50, 70, 90, 110, 130), mw.temperatureDial.byValue.map { it.value })
        assertEquals(45f, mw.temperatureDial.markFor(110)?.angle)
    }

    @Test
    fun `an oven the player walked away from`() {
        assertTrue(ovenFixture("oven_state_gone.json").gone)
    }

    @Test
    fun `oven controls`() {
        assertEquals("""{"control":"set","temperature":250}""", ProtocolV1.ovenControlRequest(OvenControl.Temperature(250)).args.toString())
        assertEquals("""{"control":"set","timer":5}""", ProtocolV1.ovenControlRequest(OvenControl.Timer(5)).args.toString())
        assertEquals("""{"control":"toggle"}""", ProtocolV1.ovenControlRequest(OvenControl.Toggle).args.toString())
        assertEquals("""{"control":"units","celsius":true}""", ProtocolV1.ovenControlRequest(OvenControl.Units(true)).args.toString())
    }

    private fun reply(name: String) = (ProtocolV1.decode(fixture(name)) as ProtocolV1.ServerMessage.Reply).data

    @Test
    fun `the game's questions and info windows open their cards`() {
        assertEquals(GameEvent.ShowQuestion(7), (ProtocolV1.decode(fixture("show_question.json")) as ProtocolV1.ServerMessage.Event).event)
        assertEquals(GameEvent.ShowInfo, (ProtocolV1.decode(fixture("show_info.json")) as ProtocolV1.ServerMessage.Event).event)
    }

    @Test
    fun `a yes-no question`() {
        val q = ProtocolV1.question(reply("question_state.json"))
        assertEquals("Are you sure you want to sleep?", q.text)
        assertEquals(listOf("yes", "no"), q.buttons.map { it.id })
        assertTrue(ProtocolV1.question(reply("question_gone.json")).gone)
        assertEquals("""{"id":7,"button":"no"}""", ProtocolV1.answerRequest(7, "no").args.toString())
    }

    @Test
    fun `a generator's info`() {
        val info = ProtocolV1.infoCard(reply("info_generator.json"))
        assertEquals("Gas-powered Generator", info.title)
        // A row with neither a label nor text is dropped.
        assertEquals(4, info.rows.size)
        assertEquals(0.63f, info.rows[0].meter)
        assertNull(info.rows[1].value)
        assertTrue(info.rows[2].indent)
        assertTrue(info.rows[3].bad)
    }

    @Test
    fun `the exercises`() {
        val e = ProtocolV1.exercise(reply("exercise_state.json"))
        assertEquals("(Requires Barbell)", e.exercises[0].needs)
        assertEquals(0.6f, e.exercises[1].regularity)
        assertFalse(e.canStart)
        assertEquals("Carrying too much to exercise.", e.why)
        assertEquals(listOf(10, 20, 30, 40, 50, 60), e.minutes.toList())
        assertEquals(7, e.running?.done)
        assertEquals("""{"id":"pushups","minutes":20}""", ProtocolV1.exerciseStartRequest("pushups", 20).args.toString())
    }

    @Test
    fun `a flyer read, with the game's page layout`() {
        assertEquals(GameEvent.ShowPrint, (ProtocolV1.decode(fixture("show_print.json")) as ProtocolV1.ServerMessage.Event).event)
        val p = ProtocolV1.printedPage(reply("print_state.json"))
        assertEquals("Sunstar Motel", p.title)
        assertEquals(1, p.places)
        assertEquals(800f, p.page.width)
        assertEquals(1131f, p.page.height)
        val picture = p.page.parts.single() as dev.zomboidds.companion.domain.PagePart.Picture
        assertEquals("printMedia/FlyerPics/Sunstar", picture.texture)
        assertTrue(p.text.startsWith("Stay with us at the Sunstar Motel!"))
    }

    @Test
    fun `a newspaper page's parts`() {
        val page = dev.zomboidds.companion.domain.PageLayout.parse(
            "<type:parent, width:805, height:910><type:texture, x:20, y:20, width:375, height:105, r:0, g:0, b:0, a:0.9>" +
                "<type:text, x:410, y:135, r:0, g:0, b:0, a:1, pivotX:0.5, scaleX:0.6, scaleY:0.6, font:SdfOldBold>THURSDAY" +
                "<type:text, x:22, y:285, scaleX:1.2, scaleY:1.2, textLeading:-4, font:SdfOldBold>Brandenburg^disaster funds" +
                "<type:text, x:25, y:470, scaleX:0.4, scaleY:0.4, autoWidth:617.5, font:SdfOldRegular>FRANKFORT - Governor")
        assertEquals(805f, page.width)
        val rect = page.parts[0] as dev.zomboidds.companion.domain.PagePart.Picture
        assertNull(rect.texture)
        assertEquals(0.9f, rect.color.a)
        val day = page.parts[1] as dev.zomboidds.companion.domain.PagePart.Words
        assertEquals(0.5f, day.pivotX)
        assertTrue(day.font.bold)
        assertEquals("Brandenburg\ndisaster funds", (page.parts[2] as dev.zomboidds.companion.domain.PagePart.Words).text)
        assertEquals(617.5f * 0.4f, (page.parts[3] as dev.zomboidds.companion.domain.PagePart.Words).wrapWidth!!, 0.01f)
    }

    @Test
    fun `a device the player walked away from`() {
        assertTrue(deviceFixture("device_state_gone.json").gone)
    }

    @Test
    fun `device controls`() {
        assertEquals("""{"control":"channel","value":201}""", ProtocolV1.deviceControlRequest(DeviceControl.Channel(201)).args.toString())
        assertEquals("""{"control":"insert","itemId":503}""", ProtocolV1.deviceControlRequest(DeviceControl.Insert(503)).args.toString())
        assertEquals("""{"control":"mic","value":true}""", ProtocolV1.deviceControlRequest(DeviceControl.Microphone(true)).args.toString())
    }

    @Test
    fun `Vehicle Mechanics opens its panel`() {
        assertEquals(GameEvent.ShowMechanics, (ProtocolV1.decode(fixture("show_mechanics.json")) as ProtocolV1.ServerMessage.Event).event)
    }

    @Test
    fun `a car's parts and picture`() {
        val car = ProtocolV1.carState(reply("mechanics_state.json"))
        assertEquals("Chevalier Nyala", car.name)
        assertEquals(380, car.power)
        assertEquals("Under Hood", car.categories.first().name)
        assertEquals(43, car.part("Battery")?.left)
        val missing = car.part("TireRearRight")!!
        assertTrue(missing.missing && missing.condition == 0)
        assertEquals("4door_base", car.picture?.base)
        assertEquals("TireFrontLeft", car.picture?.partAt(66f, 200f, 30f))
        assertNull(car.picture?.parts?.first { it.id == "HeadlightLeft" }?.box)
        assertNull(car.job)
    }

    @Test
    fun `a car part's details and menu`() {
        val part = ProtocolV1.partDetails(reply("mechanics_part.json"))
        assertEquals("Tire Pressure: 12 / 35", part.details[2].text)
        assertEquals(1f, part.details[2].tone)
        assertNull(part.details[0].tone)
        assertEquals(2, part.info.size)
        val menu = part.menu!!
        assertEquals("m12", menu.menuId)
        assertEquals(listOf("Uninstall", "Inflate Tire", "Deflate Tire"), menu.actions.map { it.name })
        assertTrue(menu.actions[0].enabled && !menu.actions[1].enabled)
        assertEquals("Tire Pump 0/1", menu.actions[1].needs.single().text)
    }
}
