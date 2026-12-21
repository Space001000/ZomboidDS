--- Build 42 adapter: this file and the modules next to it (B42Menu.lua, B42/) are the only Lua that
--- calls the game API. Implements the contract documented in ZomboidDS/Core/Adapters.lua.
---
--- Each area has its own module in B42/ (items, containers, health, moodles, time, Here, crafting, building, tailoring, devices, ovens, mechanics, deck); this file
--- puts them together, with the player, vehicle and item commands. Engine calls go through Util.try
--- (see there). Every call was checked against 42.20's Lua sources and projectzomboid.jar.
local Adapters = require("ZomboidDS/Core/Adapters")
local B42Menu = require("ZomboidDS/Adapters/B42Menu")
local Util = require("ZomboidDS/Adapters/B42/Util")
local Items = require("ZomboidDS/Adapters/B42/Items")
local Containers = require("ZomboidDS/Adapters/B42/Containers")
local Health = require("ZomboidDS/Adapters/B42/Health")
local Moodles = require("ZomboidDS/Adapters/B42/Moodles")
local Time = require("ZomboidDS/Adapters/B42/Time")
local Here = require("ZomboidDS/Adapters/B42/Here")
local Deck = require("ZomboidDS/Adapters/B42/Deck")
local Crafting = require("ZomboidDS/Adapters/B42/Crafting")
local Building = require("ZomboidDS/Adapters/B42/Building")
local Tailoring = require("ZomboidDS/Adapters/B42/Tailoring")
local Devices = require("ZomboidDS/Adapters/B42/Devices")
local Ovens = require("ZomboidDS/Adapters/B42/Ovens")
local Mechanics = require("ZomboidDS/Adapters/B42/Mechanics")
local CarControls = require("ZomboidDS/Adapters/B42/CarControls")
local Questions = require("ZomboidDS/Adapters/B42/Questions")
local InfoWindows = require("ZomboidDS/Adapters/B42/InfoWindows")
local Exercise = require("ZomboidDS/Adapters/B42/Exercise")
local PrintMedia = require("ZomboidDS/Adapters/B42/PrintMedia")
local Map = require("ZomboidDS/Adapters/B42/Map")
local Character = require("ZomboidDS/Adapters/B42/Character")
local try, round = Util.try, Util.round

local B42 = {
    id = "b42",
    capabilities = { "player", "inventory", "vehicle", "cmd.equip", "cmd.wear", "cmd.unequip", "cmd.drop", "item_menu",
                     "containers", "transfer", "time", "world_menu", "here", "select_container", "health", "moodles", "craft", "build", "tailor", "devices", "ovens", "mechanics", "car_controls", "questions", "info", "exercise", "print", "deck", "map", "character", "skills", "temperature", "item_details" },
    dirtyEvents = {
        -- Not OnRefreshInventoryWindowContainers: it fires on every step, and walking doesn't change
        -- what you carry. Moves into the inventory are caught by dirtyChannels below.
        inventory = { "OnContainerUpdate", "OnClothingUpdated", "OnEquipPrimary", "OnEquipSecondary" },
        vehicle = { "OnEnterVehicle", "OnExitVehicle", "OnSwitchVehicleSeat" },
        -- The game refreshes its container lists when you move or turn (OnRefreshInventoryWindowContainers).
        containers = { "OnContainerUpdate", "OnRefreshInventoryWindowContainers" },
    },
}

function B42.matches(major, _minor)
    return major == 42
end

B42.snapshotInventory = Items.snapshotInventory
B42.snapshotContainers = Containers.snapshot
B42.reachableContainer = Containers.reachable
B42.snapshotHealth = Health.snapshot
B42.snapshotMoodles = Moodles.snapshot
B42.snapshotTime = Time.snapshot
B42.snapshotHere = Here.snapshot
B42.snapshotDeck = Deck.snapshot
B42.snapshotMap = Map.snapshot
B42.snapshotBuilding = Building.snapshot
B42.snapshotCharacter = Character.snapshot
B42.snapshotSkills = Character.snapshotSkills
B42.snapshotTemperature = Character.snapshotTemperature

--- Something was moved, taken or dropped: the game flags its inventory windows for a refresh
--- without an event (see Containers.windowsDirty). Both channels at once, on the next tick.
local MOVED = { "inventory", "containers" }
function B42.dirtyChannels(player)
    return Containers.windowsDirty(player) and MOVED or nil
end

-- Player ---------------------------------------------------------------------

--- 42.20 only has stats:get(CharacterStat.X); the per-stat getters (getHunger, ...) are gone.
--- The getter fallback is for earlier B42 builds that still had them.
local function stat(stats, getter, enumName)
    local okEnum, key = pcall(function() return CharacterStat[enumName] end)
    if okEnum and key ~= nil then
        local value = try(stats, "get", key)
        if value ~= nil then
            return value
        end
    end
    return try(stats, getter)
end

function B42.snapshotPlayer(player)
    local body = try(player, "getBodyDamage")
    local stats = try(player, "getStats")
    return {
        health = round(try(body, "getOverallBodyHealth"), 1),
        bleeding = (try(body, "getNumPartsBleeding") or 0) > 0,
        stats = {
            hunger = round(stat(stats, "getHunger", "HUNGER"), 3),
            thirst = round(stat(stats, "getThirst", "THIRST"), 3),
            fatigue = round(stat(stats, "getFatigue", "FATIGUE"), 3),
            endurance = round(stat(stats, "getEndurance", "ENDURANCE"), 3),
        },
    }
end

-- Vehicle --------------------------------------------------------------------

function B42.isInVehicle(player)
    return try(player, "getVehicle") ~= nil
end

function B42.snapshotVehicle(player)
    local vehicle = try(player, "getVehicle")
    if vehicle == nil then
        return { inVehicle = false }
    end

    local gasTank = try(vehicle, "getPartById", "GasTank")
    local capacity = try(gasTank, "getContainerCapacity")
    local amount = try(gasTank, "getContainerContentAmount")
    local fuel = nil
    if capacity and amount and capacity > 0 then
        fuel = round(amount / capacity, 3)
    end

    local scriptName = try(try(vehicle, "getScript"), "getName")
    return {
        inVehicle = true,
        name = scriptName and getText("IGUI_VehicleName" .. scriptName) or "Vehicle",
        speedKmh = round(math.abs(try(vehicle, "getCurrentSpeedKmHour") or 0), 1),
        engineRunning = try(vehicle, "isEngineRunning") == true,
        fuel = fuel,
        isDriver = try(vehicle, "isDriver", player) == true,
    }
end

-- Commands -------------------------------------------------------------------
-- These use the vanilla context-menu helpers, which queue the proper timed actions (animations,
-- moving the item out of a bag first, ...) exactly like clicking in the inventory would.
-- Signatures as in 42.20's ISInventoryPaneContextMenu.lua. Note they can silently do nothing:
-- unequipItem ignores items that aren't equipped, onDropItems skips favourites. So "ok" means
-- "queued"; the next inventory update shows what actually happened.

local function findItem(player, args)
    local id = tonumber(args.itemId)
    if id == nil then
        return nil, "missing itemId"
    end
    local item = Items.inInventory(player, id)
    if item == nil then
        return nil, "item not found"
    end
    return item
end

local function contextMenu(functionName, ...)
    local fn = ISInventoryPaneContextMenu and ISInventoryPaneContextMenu[functionName]
    if fn == nil then
        return false, functionName .. " is not available in this build"
    end
    fn(...)
    return true
end

--- Wraps a handler so it receives the resolved item instead of raw args.
local function withItem(handler)
    return function(player, args)
        local item, err = findItem(player, args)
        if item == nil then
            return false, err
        end
        return handler(player, item, args)
    end
end

B42.commands = {
    -- The app's Deck is open (on = true, repeated every few seconds) or closed.
    watch_here = function(_player, args)
        Here.watch(args.on ~= false)
        return true
    end,

    -- The game's speed buttons (see B42/Time.lua).
    set_speed = function(_player, args)
        return Time.setSpeed(tonumber(args.speed))
    end,

    -- The Command deck: zoom, search mode, flashlight, ... as their key bindings (see B42/Deck.lua).
    deck_run = function(player, args)
        return Deck.run(player, tostring(args.id), args)
    end,

    -- The game's own right-click menu for an item (see B42Menu.lua): for items you carry, and for
    -- items in containers within reach, which get the loot window's menu (Grab, and options like
    -- Read or Eat that take the item first).
    -- `itemIds`: several items picked together (the first leads); or one `itemId`.
    item_menu = function(player, args)
        local ids = type(args.itemIds) == "table" and args.itemIds or { args.itemId }
        local items = {}
        for _, id in ipairs(ids) do
            local item = Containers.findItem(player, tonumber(id))
            if item == nil then
                return false, "item not found"
            end
            items[#items + 1] = item
        end
        if #items == 0 then
            return false, "item not found"
        end
        return B42Menu.open(player, items)
    end,

    -- The game's treatment menu for a body part from `health` (see B42Menu.openHealth).
    health_menu = function(player, args)
        return B42Menu.openHealth(player, tostring(args.part))
    end,

    -- The haircut or beard menu of the game's Info tab (`kind` "hair" or "beard"; see B42Menu.openStyle).
    style_menu = function(player, args)
        return B42Menu.openStyle(player, args.kind == "beard" and "beard" or "hair")
    end,

    -- The game's world menu for where the player stands (see B42Menu.openWorld).
    world_menu = function(player, _args)
        return B42Menu.openWorld(player)
    end,

    menu_select = function(player, args)
        local ok, reason = B42Menu.select(player, args, function(id) return Containers.findItem(player, id) end)
        Here.lookAgainSoon() -- whatever ran may change what's here (a door opens)
        return ok, reason
    end,

    equip = withItem(function(player, item, args)
        local slot = args.slot or "primary"
        local playerNum = player:getPlayerNum()
        if slot == "both" then
            return contextMenu("equipWeapon", item, true, true, playerNum)
        elseif slot == "secondary" then
            return contextMenu("equipWeapon", item, false, false, playerNum)
        elseif slot == "primary" then
            return contextMenu("equipWeapon", item, true, false, playerNum)
        end
        return false, "bad slot '" .. tostring(slot) .. "'"
    end),

    wear = withItem(function(player, item)
        return contextMenu("onWearItems", { item }, player:getPlayerNum())
    end),

    unequip = withItem(function(player, item)
        return contextMenu("unequipItem", item, player:getPlayerNum())
    end),

    drop = withItem(function(player, item)
        return contextMenu("onDropItems", { item }, player:getPlayerNum())
    end),
}

-- Moving items between containers, crafting, building, tailoring and devices (see B42/Containers.lua,
-- B42/Crafting.lua, B42/Building.lua, B42/Tailoring.lua, B42/Devices.lua, B42/Ovens.lua, B42/Mechanics.lua, B42/CarControls.lua, B42/Questions.lua,
-- B42/InfoWindows.lua, B42/Exercise.lua, B42/PrintMedia.lua).
for _, module in ipairs({ Containers, Crafting, Building, Tailoring, Devices, Ovens, Mechanics, CarControls, Questions, InfoWindows, Exercise, PrintMedia }) do
    for name, command in pairs(module.commands) do
        B42.commands[name] = command
    end
end

-- UI -------------------------------------------------------------------------

function B42.notify(player, text)
    player:setHaloNote(text, 255, 190, 90, 600) -- orange, ~10 s
end

-- The game's inventory windows ---------------------------------------------------
-- With a controller the game keeps its inventory and loot windows hidden until the player presses
-- Y: "Loot" when a container is in front of them (ISButtonPrompt.cmdShowLoot), "Inventory"
-- otherwise (cmdShowInventory). Both make the window visible and give it the controller's focus.
-- We wrap those two so the app can show the container on the bottom screen instead. Hidden windows
-- keep working for us: the engine updates every window it knows about, visible or not (42.20
-- UIManager.updateUIElements), so their container lists still follow the player.

--- Calls `onShow(playerNum, { panel = "inventory", container = id })` when the player asks the game
--- for its inventory or loot window. If it returns true, the game's window stays closed.
--- The trunk the game would show after opening this door, with the checks of 42.20's
--- ISOpenVehicleDoor:selectContainerInLootWindow; nil for other doors (those only pre-select a
--- seat's container without showing the window).
local function trunkOpenedBy(action)
    if isServer() or action.vehicle == nil or action.part == nil or action.character:getVehicle() ~= nil then
        return nil
    end
    local id = action.part:getId()
    if id ~= "TrunkDoor" and id ~= "DoorRear" then
        return nil
    end
    local bed = action.vehicle:getPartById("TruckBed")
    if bed == nil or bed:getItemContainer() == nil or not action.vehicle:canAccessContainer(bed:getIndex(), action.character) then
        return nil
    end
    return bed:getItemContainer()
end

--- Opening a trunk (A at the trunk, or the vehicle menu) shows the trunk in the game's loot window
--- when the action is done (ISOpenVehicleDoor:selectContainerInLootWindow). Like Loot, it goes to
--- `onShow` instead.
local function redirectTrunk(onShow)
    if ISOpenVehicleDoor == nil or ISOpenVehicleDoor.selectContainerInLootWindow == nil or ISOpenVehicleDoor.zomboidDSRedirect then
        return
    end
    ISOpenVehicleDoor.zomboidDSRedirect = true
    local original = ISOpenVehicleDoor.selectContainerInLootWindow
    ISOpenVehicleDoor.selectContainerInLootWindow = function(self, ...)
        local ok, handled = pcall(function()
            local trunk = trunkOpenedBy(self)
            if trunk == nil then
                return false
            end
            local playerNum = self.character:getPlayerNum()
            if not onShow(playerNum, { panel = "inventory", container = Containers.idOf(trunk) }) then
                return false
            end
            -- The game's loot window still selects it, for when the player opens that. Its
            -- container list catches up with the open trunk at the next containers snapshot
            -- (Containers.lua, refreshHiddenWindows).
            getPlayerLoot(playerNum):setForceSelectedContainer(trunk, 100)
            return true
        end)
        if ok and handled then
            return
        end
        return original(self, ...)
    end
end

--- One quick tap of A at a car door is handled twice by 42.20: the button prompt opens or closes
--- the door on the press (ISButtonPrompt:cmdOpenVehicleDoor / cmdCloseVehicleDoor), and on the
--- release, if within 400 ms, Java's click fires OnUseVehicle, whose part "use" toggles the door
--- again (Vehicles.Use.TrunkDoor). The second one reopens what was just closed, or closes what was
--- just opened. The game hides this by moving the controller to the loot window after opening a
--- trunk, which mutes the release; with the app the controller stays with the character. So a
--- use of the same car right after the prompt's door command is that same tap, and is dropped.
local DOOR_TAP_MS = 500

local function guardDoorTaps()
    if ISButtonPrompt == nil or VehicleUtils == nil or VehicleUtils.OnUseVehicle == nil
        or Events == nil or Events.OnUseVehicle == nil or VehicleUtils.zomboidDSDoorTaps then
        return
    end
    VehicleUtils.zomboidDSDoorTaps = true
    local lastDoorPrompt = {} -- playerNum -> { vehicle, ms }
    for _, name in ipairs({ "cmdOpenVehicleDoor", "cmdCloseVehicleDoor" }) do
        local original = ISButtonPrompt[name]
        if original ~= nil then
            ISButtonPrompt[name] = function(self, playerObj, part, ...)
                pcall(function()
                    lastDoorPrompt[playerObj:getPlayerNum()] = { vehicle = part:getVehicle(), ms = getTimestampMs() }
                end)
                return original(self, playerObj, part, ...)
            end
        end
    end
    local onUse = VehicleUtils.OnUseVehicle
    local function onUseOnce(character, vehicle, ...)
        local ok, sameTap = pcall(function()
            local last = lastDoorPrompt[character:getPlayerNum()]
            return last ~= nil and last.vehicle == vehicle and getTimestampMs() - last.ms < DOOR_TAP_MS
        end)
        if ok and sameTap then
            return
        end
        return onUse(character, vehicle, ...)
    end
    -- The event holds the original function itself, so swap it there.
    Events.OnUseVehicle.Remove(onUse)
    Events.OnUseVehicle.Add(onUseOnce)
end

--- Inspect on a garment opens the app's garment panel instead of the game's window (42.20
--- ISInventoryPaneContextMenu.onInspectClothingUI, which the menu's Inspect calls after moving the
--- garment into the main inventory, as the game does).
local function redirectInspect(onShow)
    local menu = ISInventoryPaneContextMenu
    if menu == nil or menu.onInspectClothingUI == nil or menu.zomboidDSInspect then
        return
    end
    menu.zomboidDSInspect = true
    local original = menu.onInspectClothingUI
    menu.onInspectClothingUI = function(player, clothing, ...)
        local ok, handled = pcall(function()
            return onShow(player:getPlayerNum(), { panel = "garment", item = clothing:getID() })
        end)
        if ok and handled then
            return
        end
        return original(player, clothing, ...)
    end
end

function B42.redirectGameWindows(onShow, appThere)
    redirectTrunk(onShow)
    Questions.redirect(onShow, appThere)
    InfoWindows.redirect(onShow)
    Deck.redirect(onShow)
    PrintMedia.redirect(onShow)
    redirectInspect(onShow)
    Devices.redirect(onShow)
    Ovens.redirect(onShow)
    Mechanics.redirect(onShow)
    CarControls.redirect(onShow)
    guardDoorTaps()
    if ISButtonPrompt == nil or ISButtonPrompt.zomboidDSRedirect then
        return
    end
    ISButtonPrompt.zomboidDSRedirect = true
    local function wrap(original, containerFor)
        return function(self, ...)
            local ok, handled = pcall(function()
                local container = containerFor(self.player)
                return onShow(self.player, { panel = "inventory", container = container and Containers.idOf(container) or nil })
            end)
            if ok and handled then
                return
            end
            return original(self, ...)
        end
    end
    ISButtonPrompt.cmdShowLoot = wrap(ISButtonPrompt.cmdShowLoot, Containers.selectedLoot)
    ISButtonPrompt.cmdShowInventory = wrap(ISButtonPrompt.cmdShowInventory, function(playerNum)
        local player = getSpecificPlayer(playerNum)
        return player and player:getInventory() or nil
    end)
end

Adapters.register(B42)

return B42