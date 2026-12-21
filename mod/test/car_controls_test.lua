-- The AC and lightbar cards (B42/CarControls.lua): the game's windows open them, the state, and the
-- controls sending what the windows send. Fakes stand in for the vehicle and the windows.
-- Set CAR_UI to the game's client/Vehicles folder to read the knobs from its own window files.
-- Run with: python tools/test-lua.py
local MOD = MOD_ROOT
package.path = MOD .. "/common/media/lua/client/?.lua;" .. MOD .. "/42/media/lua/client/?.lua;" .. package.path

local now = 0
function getTimestampMs() return now end
function instanceof() return false end
function getText(key) return key end
local function check(cond, msg) if not cond then error("FAIL: " .. msg, 2) end print("ok   " .. msg) end

local sounds, sent = {}, {}
function getSoundManager() return { playUISound = function(_, name) table.insert(sounds, name) end } end
function sendClientCommand(_, module, command, args) table.insert(sent, { module = module, command = command, args = args }) end

-- 42.21's marks.
ISVehicleACUI = { addKnobValues = function(self)
  for _, m in ipairs({ { 0, 0 }, { 30, 8 }, { 60, 15 }, { 90, 25 }, { 270, -25 }, { 300, -15 }, { 330, -8 } }) do self.tempKnob:addValue(m[1], m[2]) end
end }
ISLightbarUI = { addKnobValues = function(self)
  for _, m in ipairs({ { 30, 2 }, { 90, 3 }, { 270, 0 }, { 330, 1 } }) do self.lightsKnob:addValue(m[1], m[2]) end
  self.lightsKnob:setKnobPosition(self.vehicle:getLightbarLightsMode())
end }
local dir = os and os.getenv and os.getenv("CAR_UI")
if dir then
  function require_game(name) local f = assert(io.open(dir .. name)); local s = f:read("*a"); f:close(); return assert(loadstring((s:gsub('require "ISUI/ISPanelJoypad"', "")))) end
  ISPanelJoypad = { derive = function() return {} end }
  require_game("/ISUI/ISVehicleACUI.lua")(); require_game("/ISUI/ISLightbarUI.lua")()
end

local heaterData = {}
local car = { engine = true, key = false, windows = 0, siren = 0, lights = 0, barCondition = 100, heater = true }
function car:getHeater() return self.heater and { getModData = function() return heaterData end } or nil end
function car:isEngineRunning() return self.engine end
function car:isKeysInIgnition() return self.key end
function car:windowsOpen() return self.windows end
function car:getLightbarSirenMode() return self.siren end
function car:getLightbarLightsMode() return self.lights end
function car:getPartById() return { getCondition = function() return self.barCondition end } end

local heard, inCar = {}, car
local player = { getPlayerNum = function() return 0 end, getVehicle = function() return inCar end,
                 playSound = function(_, name) table.insert(heard, name) end }

local gameAC, gameBar, finished = 0, 0, 0
ISVehicleMenu = { onToggleHeater = function() gameAC = gameAC + 1 end }
ISBaseTimedAction = { perform = function() finished = finished + 1 end }
ISLightbarUITimedAction = { perform = function() gameBar = gameBar + 1 end }
local shown, appThere = nil, true
local CarControls = require("ZomboidDS/Adapters/B42/CarControls")
CarControls.redirect(function(_, show) if not appThere then return false end shown = show return true end)
local C = CarControls.commands
local function state() local ok, _, s = C.car_controls_state(player, {}) check(ok, "read") return s end
local function set(control, value) return C.car_controls_set(player, { control = control, value = value }) end

-- AC/Heater ---------------------------------------------------------------------------------
check(state().gone, "nothing open: gone")
ISVehicleMenu.onToggleHeater(player)
check(shown and shown.panel == "car_controls" and gameAC == 0 and heard[1] == "VehicleACButton", "the heater button: the app's card, with the button's sound")
local s = state()
check(s.kind == "climate" and s.on == false and s.powered and s.temperature == 0 and s.icon == "vehicle_temperatureHOT", "never used: off, at 0")
check(#s.dial.marks == 7 and s.dial.art == "KnobBG_AC" and s.info == nil and s.warning == nil, "the window's seven marks on its dial")
check(set("temperature", -15) and sent[1].module == "vehicle" and sent[1].command == "toggleHeater" and sent[1].args.on == nil
  and sent[1].args.temp == -15 and sounds[#sounds] == "VehicleACSetTemperature", "the knob: the temperature, on or off as it was")
heaterData = { active = false, temperature = -15 }
check(state().icon == "vehicle_temperatureCOLD", "below zero: the cold icon")
check(set("toggle") and sent[2].args.on == true and sent[2].args.temp == -15 and sounds[#sounds] == "VehicleACButton", "Turn on, at that temperature")
heaterData.active = true
check(state().on and set("toggle") and sent[3].args.on == false, "then Turn off")
check(not set("temperature", -10) and #sent == 3, "a value between the marks is refused")
car.engine, car.windows = false, 1
s = state()
check(not s.powered and s.info == "UI_Vehicle_HeaterNeedKey" and s.warning == "UI_Vehicle_WindowOpen", "no engine or key, a window open: both of the game's lines")
check(not set("toggle") and #sent == 3 and set("temperature", 25), "then no Turn on, but the knob still turns")
car.key = true
check(state().powered, "the key in is enough")
car.engine, car.key, car.windows = true, false, 0

now = 500
ISVehicleMenu.onToggleHeater(player)
check(state().gone and gameAC == 0, "the same button again closes the card")
ISVehicleMenu.onToggleHeater(player)
now = 5000
shown = nil
ISVehicleMenu.onToggleHeater(player)
check(shown ~= nil and state().kind == "climate", "a card nobody reads any more doesn't count as open")
inCar = nil
check(state().gone and not set("toggle"), "getting out: gone")
inCar = car

-- Lightbar ----------------------------------------------------------------------------------
sent = {}
ISLightbarUITimedAction.perform({ character = player })
check(gameBar == 0 and finished == 1, "Lightbar: the app's card, and the action still finishes")
car.siren, car.lights = 1, 2
s = state()
check(s.kind == "lightbar" and s.siren == 1 and s.lights == 2 and #s.sirens == 4 and #s.dial.marks == 4, "its siren, its lights, four of each")
check(set("siren", 3) and sent[1].command == "setLightbarSirenMode" and sent[1].args.mode == 3 and sounds[#sounds] == "VehicleSetSiren", "a siren button")
check(set("lights", 0) and sent[2].command == "setLightbarLightsMode" and sent[2].args.mode == 0 and sounds[#sounds] == "VehicleSetLights", "the lights off")
check(not set("siren", 4) and not set("lights", 9) and not set("toggle") and #sent == 2, "nothing the window doesn't have")
car.barCondition = 0
check(not set("siren", 1) and set("siren", 0) and #sent == 3, "a broken lightbar: only off")
check(C.car_controls_close(player, {}) and state().gone, "Close")

-- The game's own windows ----------------------------------------------------------------------
appThere = false
ISVehicleMenu.onToggleHeater(player); ISLightbarUITimedAction.perform({ character = player })
check(gameAC == 1 and gameBar == 1 and state().gone, "without the app: the game's windows")
appThere = true
ISVehicleMenu.acui = { [0] = { isReallyVisible = function() return true end } }
ISVehicleMenu.onToggleHeater(player)
check(gameAC == 2, "the game's window already open: the game closes it")
ISVehicleMenu.acui = nil
ISVehicleACUI = {}
ISVehicleMenu.onToggleHeater(player)
check(gameAC == 3, "a window we don't know: left to the game")
print("ALL LUA CHECKS PASSED")
