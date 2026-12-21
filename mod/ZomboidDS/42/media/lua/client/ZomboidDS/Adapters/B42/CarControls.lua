--- The two small windows of a vehicle's dashboard, as cards on the bottom screen: the air
--- conditioning and heater, and the lightbar (siren and lights) of police cars and the like.
---
--- 42.21 opens each from one place: ISVehicleMenu.onToggleHeater (the wheel, the key and the
--- dashboard) and ISLightbarUITimedAction:perform (the wheel). The app takes over there. Both windows
--- only send the server's vehicle commands (toggleHeater, setLightbarSirenMode,
--- setLightbarLightsMode); the cards send the same ones. The knobs' marks come from the windows
--- themselves (addKnobValues).
local Util = require("ZomboidDS/Adapters/B42/Util")
local try = Util.try

local CarControls = {}

local open = {} -- playerNum -> { vehicle, kind = "climate" | "lightbar", marks, read }: the card the app shows
local READ_MS = 2000 -- the app reads an open card twice a second; not read for this long, it's gone

--- The window's own knob marks, in the order it adds them (ISKnob:addValue).
local function knobMarks(window, knobName, vehicle)
    local marks = {}
    local knob = {
        addValue = function(_, angle, value) marks[#marks + 1] = { angle = angle, value = value } end,
        setKnobPosition = function() end,
    }
    if window == nil or window.addKnobValues == nil
        or not pcall(window.addKnobValues, { [knobName] = knob, vehicle = vehicle }) then
        return nil
    end
    return marks
end

local function isMark(marks, value)
    for _, mark in ipairs(marks) do
        if mark.value == value then return true end
    end
    return false
end

--- Both windows work on the vehicle the player sits in; the card goes when they get out.
local function current(player)
    local playerNum = player:getPlayerNum()
    local entry = open[playerNum]
    if entry ~= nil and try(player, "getVehicle") ~= entry.vehicle then
        open[playerNum] = nil
        return nil
    end
    return entry
end

--- Turn on needs the engine running or the key in (ISVehicleACUI:updateButtons).
local function hasPower(vehicle)
    return try(vehicle, "isEngineRunning") == true or try(vehicle, "isKeysInIgnition") == true
end

local kinds = {}

kinds.climate = {
    marks = function(vehicle) return knobMarks(ISVehicleACUI, "tempKnob", vehicle) end,
    state = function(entry)
        local heater = try(entry.vehicle, "getHeater")
        if heater == nil then
            return nil
        end
        local data = heater:getModData()
        local temperature = data.temperature or 0
        local state = {
            on = data.active == true,
            powered = hasPower(entry.vehicle),
            temperature = temperature,
            icon = temperature < 0 and "vehicle_temperatureCOLD" or "vehicle_temperatureHOT",
            knob = "KnobDial",
            dial = { art = "KnobBG_AC", marks = entry.marks },
        }
        if not state.powered then
            state.info = getText("UI_Vehicle_HeaterNeedKey")
        end
        if (try(entry.vehicle, "windowsOpen") or 0) > 0 then
            state.warning = getText("UI_Vehicle_WindowOpen")
        end
        return state
    end,
}

kinds.lightbar = {
    marks = function(vehicle) return knobMarks(ISLightbarUI, "lightsKnob", vehicle) end,
    state = function(entry)
        return {
            name = getText("IGUI_VehicleLightbar_Title"),
            icon = "vehicle_lightbar",
            siren = try(entry.vehicle, "getLightbarSirenMode") or 0,
            lights = try(entry.vehicle, "getLightbarLightsMode") or 0,
            sirens = { getText("IGUI_VehicleLightbar_STANDBY"), getText("IGUI_VehicleLightbar_YELP"),
                       getText("IGUI_VehicleLightbar_WAIL"), getText("IGUI_VehicleLightbar_ALARM") },
            dial = { marks = entry.marks },
        }
    end,
}

-- Controls ------------------------------------------------------------------------------

local controls = { climate = {}, lightbar = {} }

--- The knob turned (ISVehicleACUI:changeKnob).
function controls.climate.temperature(player, entry, args)
    local value = tonumber(args.value)
    if value == nil or not isMark(entry.marks, value) then
        return false, "Not a setting of this knob"
    end
    local data = entry.vehicle:getHeater():getModData()
    getSoundManager():playUISound("VehicleACSetTemperature")
    sendClientCommand(player, "vehicle", "toggleHeater", { on = data.active, temp = value })
    return true
end

--- Turn on / Turn off (ISVehicleACUI:onClick), at the temperature it's set to.
function controls.climate.toggle(player, entry)
    if not hasPower(entry.vehicle) then
        return false, getText("UI_Vehicle_HeaterNeedKey")
    end
    local data = entry.vehicle:getHeater():getModData()
    getSoundManager():playUISound("VehicleACButton")
    sendClientCommand(player, "vehicle", "toggleHeater", { on = not data.active, temp = data.temperature or 0 })
    return true
end

--- The server sets a broken lightbar back to off without a word (VehicleCommands).
local function brokenLightbar(vehicle, mode)
    local part = mode > 0 and try(vehicle, "getPartById", "lightbar") or nil
    return part ~= nil and try(part, "getCondition") == 0
end

--- One of the four siren buttons (ISLightbarUI:onOptionMouseDown).
function controls.lightbar.siren(player, entry, args)
    local mode = tonumber(args.value)
    if mode ~= 0 and mode ~= 1 and mode ~= 2 and mode ~= 3 then
        return false, "Not a siren"
    end
    if brokenLightbar(entry.vehicle, mode) then
        return false, "The lightbar is broken"
    end
    getSoundManager():playUISound("VehicleSetSiren")
    sendClientCommand(player, "vehicle", "setLightbarSirenMode", { mode = mode })
    return true
end

--- The lights' knob (ISLightbarUI:ChangeKnob).
function controls.lightbar.lights(player, entry, args)
    local mode = tonumber(args.value)
    if mode == nil or not isMark(entry.marks, mode) then
        return false, "Not a setting of this knob"
    end
    if brokenLightbar(entry.vehicle, mode) then
        return false, "The lightbar is broken"
    end
    getSoundManager():playUISound("VehicleSetLights")
    sendClientCommand(player, "vehicle", "setLightbarLightsMode", { mode = mode })
    return true
end

CarControls.commands = {
    car_controls_state = function(player, _args)
        local entry = current(player)
        local state = entry and kinds[entry.kind].state(entry)
        if state == nil then
            open[player:getPlayerNum()] = nil
            return true, nil, { gone = true }
        end
        entry.read = getTimestampMs()
        state.kind = entry.kind
        return true, nil, state
    end,
    car_controls_close = function(player, _args)
        open[player:getPlayerNum()] = nil
        return true
    end,
    car_controls_set = function(player, args)
        local entry = current(player)
        if entry == nil then
            return false, "You're not in the vehicle any more"
        end
        local control = controls[entry.kind][tostring(args.control)]
        if control == nil then
            return false, "Unknown control"
        end
        return control(player, entry, args)
    end,
}

--- Opens the app's card for `kind`; false when the game should open its own window.
local function show(player, kind, onShow)
    local playerNum = player:getPlayerNum()
    local vehicle = player:getVehicle()
    if vehicle == nil then
        return false
    end
    local marks = kinds[kind].marks(vehicle)
    if marks == nil or marks[1] == nil then
        return false -- a game version or mod with another window: leave it to that
    end
    local entry = { vehicle = vehicle, kind = kind, marks = marks, read = getTimestampMs() }
    if kinds[kind].state(entry) == nil then
        return false
    end
    local previous = open[playerNum]
    open[playerNum] = entry
    if not onShow(playerNum, { panel = "car_controls" }) then
        open[playerNum] = previous
        return false
    end
    return true
end

--- The game's AC and lightbar windows open the app's cards instead, while the app is there.
function CarControls.redirect(onShow)
    if ISVehicleMenu ~= nil and ISVehicleMenu.onToggleHeater ~= nil and not ISVehicleMenu.zomboidDSHeater then
        ISVehicleMenu.zomboidDSHeater = true
        local original = ISVehicleMenu.onToggleHeater
        ISVehicleMenu.onToggleHeater = function(player, ...)
            local ok, handled = pcall(function()
                local playerNum = player:getPlayerNum()
                local window = ISVehicleMenu.acui and ISVehicleMenu.acui[playerNum]
                if window ~= nil and window:isReallyVisible() then
                    return false -- opened before the app was there: the game closes it
                end
                -- The same button closes it again, as the game's does.
                local entry = current(player)
                if entry ~= nil and entry.kind == "climate" and getTimestampMs() - entry.read < READ_MS then
                    open[playerNum] = nil
                    return true
                end
                return show(player, "climate", onShow)
            end)
            if ok and handled then
                player:playSound("VehicleACButton")
                return
            end
            return original(player, ...)
        end
    end
    if ISLightbarUITimedAction ~= nil and ISLightbarUITimedAction.perform ~= nil and not ISLightbarUITimedAction.zomboidDSRedirect then
        ISLightbarUITimedAction.zomboidDSRedirect = true
        local original = ISLightbarUITimedAction.perform
        ISLightbarUITimedAction.perform = function(self, ...)
            local ok, handled = pcall(show, self.character, "lightbar", onShow)
            if ok and handled then
                -- The action itself still finishes, as the game's perform does before opening its window.
                return ISBaseTimedAction.perform(self)
            end
            return original(self, ...)
        end
    end
end

return CarControls
