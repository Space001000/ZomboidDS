-- Mechanics (B42/Mechanics.lua): the game's Vehicle Mechanics window as the app's panel: opening it
-- instead of the window, the parts and the picture, a part's details and menu, how a job went, closing.
-- Fakes stand in for the car and the window; with MECHANICS_LUA set (the path of the game's own
-- ISVehicleMechanics.lua) the window is the game's.
-- Run with: python tools/test-lua.py
local MOD = MOD_ROOT
package.path = MOD .. "/common/media/lua/client/?.lua;" .. MOD .. "/42/media/lua/client/?.lua;" .. package.path

local function check(cond, msg) if not cond then error("FAIL: " .. msg, 2) end print("ok   " .. msg) end

local now = 1000
function getTimestampMs() return now end
local texts = {
  Tooltip_craft_Needs = "Needs", Tooltip_chanceFailure = "Chance of damage:", Tooltip_chanceSuccess = "Chance of success:",
  ContextMenu_PartInfo = "Part Info", IGUI_Uninstall = "Uninstall", IGUI_Install = "Install", IGUI_InflateTire = "Inflate Tire",
  IGUI_DeflateTire = "Deflate Tire", IGUI_Item = "Item", IGUI_char_Weight = "Weight", IGUI_Missing = "Missing",
  IGUI_VehiclePartCattire = "Tires", IGUI_VehiclePartCatengine = "Under Hood", IGUI_VehiclePartCatOther = "Other",
  IGUI_VehiclePartTireFrontLeft = "Front Left Tire", IGUI_VehiclePartTireRearRight = "Rear Right Tire",
  IGUI_VehiclePartBattery = "Battery", IGUI_VehicleNameCarNormal = "Chevalier Nyala", IGUI_VehicleType_1 = "Standard",
  IGUI_Vehicle_CondInfoTireFrontLeft = "Less friction. <LINE> Can burst.", IGUI_perks_Mechanics = "Mechanics",
  Tooltip_vehicle_recommendedSkill = "Recommended skill: %1 %2", IGUI_WheelFriction = "Wheel Friction",
  IGUI_Vehicle_ContainerCapacity_Air = "Tire Pressure: %1",
}
local function fill(text, ...)
  for i, v in ipairs({ ... }) do text = string.gsub(text, "%%" .. i, (string.gsub(tostring(v), "%%", "%%%%"))) end
  return text
end
function getText(key, ...) return fill(texts[key] or key, ...) end
function getTextOrNull(key, ...) return texts[key] and fill(texts[key], ...) or nil end
function round(x, digits) local m = 10 ^ (digits or 0) return math.floor(x * m + 0.5) / m end
function instanceof(o, class) return type(o) == "table" and o.class == class end
function getItem(type) return { getNormalTexture = function() return { getName = function() return "media/textures/Item_CarTire.png" end } end } end
function getItemName(type) return "Tire - Regular" end
function getItemDisplayName(type) return ({ ["Base.TirePump"] = "Tire Pump" })[type] or "Tire - Regular" end
local function colour(r, g, b) return { getR = function() return r end, getG = function() return g end, getB = function() return b end,
  interp = function(_, to, t, out) out.r, out.g, out.b = r + (to:getR() - r) * t, g + (to:getG() - g) * t, b + (to:getB() - b) * t end } end
local good, bad = colour(0, 1, 0), colour(1, 0, 0)
local function mutable(r, g, b) local c = { r = r, g = g, b = b }
  c.getR = function() return c.r end c.getG = function() return c.g end c.getB = function() return c.b end
  c.interp = function(_, to, t, out) out.r, out.g, out.b = c.r + (to:getR() - c.r) * t, c.g + (to:getG() - c.g) * t, c.b + (to:getB() - c.b) * t end
  return c end
Color, ColorInfo = { new = mutable }, { new = mutable }
function getCore() return { getGoodHighlitedColor = function() return good end, getBadHighlitedColor = function() return bad end,
  getDebug = function() return false end } end
function getDebug() return false end
function isClient() return false end
function isDebugEnabled() return false end
function getSandboxOptions() return { isUnstableScriptNameSpam = function() return false end } end
local speed = 1
UIManager = { getSpeedControls = function() return { getCurrentGameSpeed = function() return speed end } end }
UIFont, Keyboard, Events = {}, {}, setmetatable({}, { __index = function() return { Add = function() end } end })
function getTextManager() return { getFontHeight = function() return 10 end } end

local function list(items)
  return { size = function() return #items end, get = function(_, i) return items[i + 1] end, isEmpty = function() return #items == 0 end,
    indexOf = function(_, v) for i, x in ipairs(items) do if x == v then return i - 1 end end return -1 end }
end
local function item(name, condition)
  local i = { class = "InventoryItem" }
  function i:getDisplayName() return name end
  function i:getName() return name end
  function i:getWeight() return 15 end
  function i:getCondition() return condition end
  function i:getTex() return { getName = function() return "media/textures/Item_CarTire.png" end } end
  function i:getCurrentUsesFloat() return 0.436 end
  function i:getBrakeForce() return 0 end
  function i:getEngineLoudness() return 0 end
  function i:getID() return 7 end
  return i
end

-- The car: a worn front tire, a missing rear one, a battery, and a part the window doesn't list.
local vehicle, parts = {}, {}
local function part(o)
  local p = { item = o.item }
  function p:getId() return o.id end
  function p:getCategory() return o.category end
  function p:getCondition() return o.condition end
  function p:getInventoryItem() return self.item end
  function p:getTable(name) return o.fixed ~= true and { skills = "Mechanics:1" } or nil end
  function p:getItemType() return not o.noItem and list({ "Base.OldTire1" }) or nil end
  function p:getVehicle() return vehicle end
  function p:getScriptPart() return { isRepairMechanic = function() return false end } end
  function p:getWindow() return nil end
  function p:getDoor() return nil end
  function p:isContainer() return o.air ~= nil end
  function p:getContainerContentType() return o.air and "Air" or nil end
  function p:getContainerContentAmount() return o.air or 0 end
  function p:getContainerCapacity() return 35 end
  function p:getContainerSeatNumber() return -1 end
  function p:getItemContainer() return nil end
  function p:getModData() return {} end
  function p:getWheelFriction() return 1.4 end
  function p:getLuaFunction() return nil end
  parts[#parts + 1] = p
  return p
end
local other = part({ id = "GloveBox", category = nil, condition = 100, fixed = true, item = item("Glove Box", 100) })
local front = part({ id = "TireFrontLeft", category = "tire", condition = 18, item = item("Tire - Regular", 18), air = 12 })
local rear = part({ id = "TireRearRight", category = "tire", condition = 40, air = 0 })
local battery = part({ id = "Battery", category = "engine", condition = 71, item = item("Car Battery", 71) })
local hood = part({ id = "EngineDoor", category = "nodisplay", condition = 50, item = item("Hood", 50) })
function hood:getArea() return "Engine" end
local moving, inArea, bullet, uiOpen = { vehicle }, true, nil, nil
function vehicle:getPartCount() return #parts end
function vehicle:getPartByIndex(i) return parts[i + 1] end
function vehicle:getPartById(id) for _, p in ipairs(parts) do if p:getId() == id then return p end end end
function vehicle:getSquare() return { getMovingObjects = function() return list(moving) end } end
function vehicle:getX() return 1 end
function vehicle:getY() return 1 end
local overlay
function vehicle:getScript() return { getName = function() return "CarNormal" end, getCarModelName = function() return nil end,
  getMechanicType = function() return 1 end, getCarMechanicsOverlay = function() return overlay end } end
function vehicle:getScriptName() return "Base.CarNormal" end
function vehicle:getMass() return 800.4 end
function vehicle:getEnginePower() return 3800 end
function vehicle:setActiveInBullet(on) bullet = on end
function vehicle:setMechanicUIOpen(on) uiOpen = on end
function vehicle:isInArea(area) return inArea and area == "Engine" end
function vehicle:canInstallPart() return true end
function vehicle:canUninstallPart() return true end
function vehicle:isSeatOccupied() return false end

ISCarMechanicsOverlay = { CarList = { ["Base.CarNormal"] = { imgPrefix = "4door_", x = 10, y = 0 } }, PartList = {
  TireFrontLeft = { img = "wheel_front_left", vehicles = { ["4door_"] = { x = 71, y = 184, x2 = 80, y2 = 242 } } },
  TireRearRight = { img = "wheel_rear_right", vehicles = {} },
  Battery = { img = "battery", x = 48, y = 64, x2 = 92, y2 = 99, vehicles = {} },
} }

local distance, inVehicle = 1, nil
local player = {}
function player:getPlayerNum() return 0 end
function player:DistTo() return distance end
function player:getVehicle() return inVehicle end
function player:getPerkLevel() return 0 end
function player:getInventory() return { getFirstTagEvalRecurse = function() end, getFirstTypeRecurse = function() end } end
function getSpecificPlayer() return player end
Perks = { FromString = function(name) return name end }
ItemTag, ItemKey = {}, { Normal = {} }

-- Menus and timed actions, as far as the window uses them.
local shownMenu
local Menu = {} Menu.__index = Menu
function Menu:addOption(name, target, onSelect, ...)
  local a = { ... }
  local option = { name = name, target = target, onSelect = onSelect, param1 = a[1], param2 = a[2] }
  self.options[#self.options + 1] = option
  self.numOptions = #self.options + 1
  return option
end
function Menu:addSubMenu(option, sub) option.subOption = sub end
function Menu:getSubMenu(sub) return sub end
function Menu:setVisible(v) self.visible = v end
function Menu:getIsVisible() return self.visible end
function Menu:hideAndChildren() self.visible = false end
local function newMenu() return setmetatable({ options = {}, numOptions = 1, visible = true }, Menu) end
ISContextMenu = { get = function() shownMenu = newMenu() return shownMenu end, getNew = function() return newMenu() end }
ISToolTip = { new = function() return { initialise = function() end, setVisible = function() end } end }
local joypad = { focus = "world" }
JoypadState = { players = { joypad } }
function updateJoypadFocus() end
ISCollapsableWindow = { derive = function() local c = {} c.__index = c return c end }
FixingManager = { getFixes = function() return list({}) end }
VehicleUtils = {
  RequiredKeyNotFound = function() return false end,
  getItems = function() return { ["Base.OldTire1"] = { item("Tire - Regular", 62) } }, {} end,
  split = function(s, sep) return string.match(s, "(.-)" .. sep .. "(.*)") end,
  calculateInstallationSuccess = function() return 65, 35 end,
  getItemScripts = function() return {} end,
}
function string:split() return { self } end
local ran = {}
ISVehiclePartMenu = {
  onUninstallPart = function(who, p) ran[#ran + 1] = "uninstall " .. p:getId() end,
  onInstallPart = function(who, p, i) ran[#ran + 1] = "install " .. p:getId() .. " " .. i:getCondition() end,
  onInflateTire = function() end, onDeflateTire = function(who, p) ran[#ran + 1] = "deflate " .. p:getId() end,
}

if MECHANICS_LUA then
  local realRequire = require
  require = function(name) if string.find(name, "ZomboidDS") then return realRequire(name) end end
  dofile(MECHANICS_LUA)
  require = realRequire
else
  -- The parts of the window the module uses, much shorter.
  ISVehicleMechanics = {} ISVehicleMechanics.__index = ISVehicleMechanics
  function ISVehicleMechanics:recalculGeneralCondition()
    local sum = 0
    for i = 0, self.vehicle:getPartCount() - 1 do
      local p = self.vehicle:getPartByIndex(i)
      sum = sum + (p:getInventoryItem() and p:getCondition() or 0)
    end
    self.generalCondition = round(sum / self.vehicle:getPartCount(), 2)
  end
  function ISVehicleMechanics:renderPartDetail(p)
    local i = p:getInventoryItem()
    self:drawRect(0, 0, 1, 1)
    if i == nil then self:drawText("Item: Missing", 0, self.rectY, 1, 0, 0, 1) return end
    self:drawText("Item: " .. i:getDisplayName(), 0, self.rectY, 1, 1, 1, 1)
    self:drawText("Weight: 15", 0, self.rectY, 1, 1, 1, 1)
    self:drawText("Tire Pressure: 12 / 35", 0, self.rectY, 0, 1, 0, 1)
  end
  function ISVehicleMechanics:doPartContextMenu(p)
    if speed == 0 then return end
    self.context = ISContextMenu.get(self.playerNum, self:getAbsoluteX(), self:getAbsoluteY())
    local tip = "Needs : <LINE> <GHC>Jack 1/1 <LINE> <BHC>Lug Wrench 0/1 <LINE> <GHC> Recommended skill: Mechanics 0/1 <LINE> <LINE><RGB:0.35,0.65,0>Chance of success: 65% <LINE> <RGB:0,1,0>Chance of damage: 35%"
    if p:getInventoryItem() then
      self.context:addOption("Uninstall", self.chr, ISVehiclePartMenu.onUninstallPart, p).toolTip = { description = tip }
      local inflate = self.context:addOption("Inflate Tire", self.chr, ISVehiclePartMenu.onInflateTire, p)
      inflate.notAvailable = true
      inflate.toolTip = { description = "<BHC> Needs: <LINE> Tire Pump 0/1" }
      self.context:addOption("Deflate Tire", self.chr, ISVehiclePartMenu.onDeflateTire, p)
      self.context:addOption("Part Info", self.chr, nil).toolTip = { description = "Less friction." }
    else
      local install, types, items = self.context:addOption("Install", self.chr, nil), newMenu(), newMenu()
      self.context:addSubMenu(install, types)
      local type = types:addOption("Tire - Regular", self.chr, nil)
      types:addSubMenu(type, items)
      items:addOption("Tire - Regular (62%)", self.chr, ISVehiclePartMenu.onInstallPart, p, item("Tire - Regular", 62)).toolTip = { description = tip }
    end
    JoypadState.players[1].focus = self.context
  end
end

-- The player's own window, hidden, and the timed actions.
local window = setmetatable({ playerNum = 0, chr = player, rectY = 20, xCarTexOffset = 300, width = 800 }, { __index = ISVehicleMechanics })
local windowShown, queued = 0, {}
function window:getAbsoluteX() error("the hidden window isn't asked where it is") end
function window:initParts() end
function window:setVisible(on) if on then windowShown = windowShown + 1 end end
function window:addToUIManager() end
window.isReallyVisible = nil
ISVehicleMechanics.isReallyVisible = function() return false end
function getPlayerMechanicsUI() return window end
ISTimedActionQueue = { add = function(a) queued[#queued + 1] = a end, getTimedActionQueue = function() return { queue = { ISTimedActionQueue.now } } end }
local finished = 0
ISBaseTimedAction = { perform = function() finished = finished + 1 end }
ISOpenVehicleDoor = { new = function(_, _p, _v, p) return "open " .. p:getId() end }
ISCloseVehicleDoor = { new = function(_, _p, _v, p) return "close " .. p:getId() end }
ISOpenMechanicsUIAction = { perform = function(self)
  getPlayerMechanicsUI(0):setVisible(true)
  ISBaseTimedAction.perform(self)
end }

local Mechanics = require("ZomboidDS/Adapters/B42/Mechanics")
local B42Menu = require("ZomboidDS/Adapters/B42Menu")

-- Opening ------------------------------------------------------------------------------------
local appThere, shows = false, {}
Mechanics.redirect(function(_, show) shows[#shows + 1] = show return appThere end)
local action = { character = player, vehicle = vehicle, usedHood = hood }
ISOpenMechanicsUIAction.perform(action)
check(windowShown == 1 and finished == 1 and not window:isReallyVisible(), "without the app: the game's window")
local _, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.gone, "nothing open for the app then")

appThere = true
ISOpenMechanicsUIAction.perform(action)
check(windowShown == 1 and finished == 2 and shows[2].panel == "mechanics", "with the app: its panel, and the action still finishes")
check(bullet == true and uiOpen == true and queued[1] == "open EngineDoor", "the car woken and the hood held open, as the window does")
check(window:isReallyVisible(), "the game sees its window as open")

-- The car ------------------------------------------------------------------------------------
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.name == "Chevalier Nyala" and state.type == "Standard" and state.weight == 800 and state.power == nil, "the header; no power without an engine")
check(state.condition == round((100 + 18 + 0 + 71 + 50) / 5, 2), "overall condition: the window's sum, a missing part as 0")
check(#state.categories == 3 and state.categories[1].name == "Under Hood" and state.categories[2].name == "Tires"
  and state.categories[3].name == "Other", "the window's groups, Other last, the hidden ones left out")
local b, tires = state.categories[1].parts[1], state.categories[2].parts
check(b.name == "Battery" and b.left == 43 and b.condition == 71, "the battery's charge")
check(tires[1].name == "Front Left Tire" and tires[1].condition == 18 and tires[1].icon == "Item_CarTire" and not tires[1].missing, "a worn tire")
check(tires[2].missing and tires[2].condition == 0 and tires[2].icon == "Item_CarTire", "a missing one, with the icon of what fits")
check(state.picture.base == "4door_base" and #state.picture.parts == 3, "the game's picture")
local drawn = {}
for _, p in ipairs(state.picture.parts) do drawn[p.id] = p end
check(drawn.TireFrontLeft.images[1] == "4door_wheel_front_left" and drawn.TireFrontLeft.box[1] == 61 and drawn.TireFrontLeft.box[4] == 242,
  "a part's image and its box, moved to the picture's own pixels")
check(drawn.Battery.box[1] == 38 and drawn.TireRearRight.box == nil and drawn.TireRearRight.missing, "the shared box; none where the game has none")
-- Parts that are no item: the game's own pictures
ContainerButtonIcons = { TruckBed = { getName = function() return "media/ui/Container_TruckBed.png" end } }
local plain = #parts
for _, id in ipairs({ "Engine", "Heater", "lightbar", "TruckBed", "ModdedThing" }) do
  part({ id = id, category = "plain", condition = 50, fixed = true, noItem = true })
end
_, _, state = Mechanics.commands.mechanics_state(player, {})
local icons = {}
for _, c in ipairs(state.categories) do
  for _, p in ipairs(c.parts) do icons[p.id] = p.icon end
end
check(icons.Engine == "Item_EngineParts" and icons.Heater == "icon_heating_light" and icons.lightbar == "vehicle_lightbar",
  "engine, heater and lightbar: a picture though they are no item")
check(icons.TruckBed == "Container_TruckBed" and icons.ModdedThing == nil, "the trunk: its container's; none for an unknown part")
while #parts > plain do table.remove(parts) end
overlay = "Base.NoSuchCar"
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.picture == nil, "no picture for a car the game has none for")
overlay = nil

ISTimedActionQueue.now = { jobType = "Uninstalling Tire", getJobDelta = function() return 0.4567 end }
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.job.name == "Uninstalling Tire" and state.job.progress == 0.46 and state.result == nil and state.results == 0, "the job's bar")
ISTimedActionQueue.now = nil
if window:isReallyVisible() then window:startFlashRed() end -- as VehicleUtils.UninstallPart
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.job == nil and state.result == "failure" and state.results == 1, "how it went")

-- A part -------------------------------------------------------------------------------------
local ok, reason, tire = Mechanics.commands.mechanics_part(player, { part = "TireFrontLeft" })
check(ok and tire.details[1].text == "Item: Tire - Regular" and tire.details[1].tone == nil, "the details, white ones without a tone")
local pressure
for _, line in ipairs(tire.details) do if string.find(line.text, "12 / 35") then pressure = line end end
check(pressure ~= nil and pressure.tone == 1, "the pressure in the game's green")
check(#tire.info == 2 and tire.info[2].text == "Can burst.", "the part info as text")
check(#tire.options == 3 and tire.options[1].name == "Uninstall" and tire.options[1].enabled, "the window's menu, without Part Info")
local byText = {}
for _, line in ipairs(tire.options[1].lines) do byText[line.text] = line.tone or "none" end
check(byText["Recommended skill: Mechanics 0/1"] == 0.5, "a skill the player lacks: in between")
check(byText["Chance of success: 65%"] == 0.65 and byText["Chance of damage: 35%"] == 0, "the chances, damage in red")
check(byText["Needs"] == nil and byText["Needs :"] == nil, "no Needs heading")
local inflate = tire.options[2]
check(not inflate.enabled and #inflate.lines == 1 and inflate.lines[1].text == "Tire Pump 0/1" and inflate.lines[1].tone == 0, "greyed with what's missing")
check(tire.options[3].name == "Deflate Tire" and tire.options[3].lines == nil, "one without a tooltip")
check(shownMenu.visible == false and joypad.focus == "world" and rawget(window, "context") == nil, "the menu never shows, and the controller stays with the character")

now = now + 4000
Mechanics.commands.mechanics_state(player, {})
now = now + 90000 -- the panel stays open on a part for a while; polled all that time
Mechanics.commands.mechanics_state(player, {})
check(B42Menu.select(player, { menuId = tire.menuId, optionId = "1" }) and ran[1] == "uninstall TireFrontLeft", "an option runs, also after a minute")
check(not B42Menu.select(player, { menuId = tire.menuId, optionId = "1" }), "once")

local _, _, brake = Mechanics.commands.mechanics_part(player, { part = "TireRearRight" })
local install = brake.options[1]
check(install.name == "Install" and install.children[1].children[1].name == "Tire - Regular (62%)", "a missing part: what you have to put in")
check(brake.details[1].text == "Item: Missing" and brake.details[1].tone == 0, "missing in red")
check(B42Menu.select(player, { menuId = brake.menuId, optionId = install.children[1].children[1].id }) and ran[2] == "install TireRearRight 62", "install it")

speed = 0
_, _, tire = Mechanics.commands.mechanics_part(player, { part = "TireFrontLeft" })
check(tire.reason == "The game is paused" and #tire.options == 0 and #tire.details > 0, "paused: the details, no menu")
speed = 1
ok, reason = Mechanics.commands.mechanics_part(player, { part = "Wing" })
check(not ok and reason == "No such part", "an unknown part")

-- Closing ------------------------------------------------------------------------------------
_, _, tire = Mechanics.commands.mechanics_part(player, { part = "TireFrontLeft" })
queued = {}
Mechanics.commands.mechanics_close(player, {})
check(bullet == false and uiOpen == false and queued[1] == "close EngineDoor", "closing: the car asleep, the hood closed")
check(not window:isReallyVisible() and window.usedHood == nil, "the window is its own again")
check(not B42Menu.select(player, { menuId = tire.menuId, optionId = "3" }), "its menu is gone with it")

ISOpenMechanicsUIAction.perform(action)
window:close() -- the game's own toggle: Mechanics again, or the hood
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.gone, "the game closes it: gone in the app")

ISOpenMechanicsUIAction.perform(action)
queued, inArea, distance = {}, false, 6.5
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.gone and #queued == 0 and bullet == false, "walked off: gone, and the hood stays as it is")
distance = 1
ISOpenMechanicsUIAction.perform(action)
inVehicle = vehicle
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.gone, "got in: gone, for the dashboard")
inVehicle = nil
ISOpenMechanicsUIAction.perform(action)
now = now + 6000
check(not window:isReallyVisible() and bullet == false, "the app went away: the next Mechanics opens instead of closing")
ISOpenMechanicsUIAction.perform(action)
moving = {}
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.gone, "a removed car: gone")
moving = { vehicle }

-- Closed during a job, then Vehicle Mechanics on the car's card ----------------------------------
ISOpenMechanicsUIAction.perform(action)
inArea, distance = true, 1
local deflate = { Type = "ISDeflateTire", vehicle = vehicle, part = rear, jobType = "Deflating" }
local jobs = { queue = { deflate } }
function jobs:removeFromQueue(a) for i, q in ipairs(self.queue) do if q == a then table.remove(self.queue, i) end end end
ISTimedActionQueue.getTimedActionQueue = function() return jobs end
ISTimedActionQueue.add = function(a) jobs.queue[#jobs.queue + 1] = a end
ISCloseVehicleDoor = { new = function(_, _p, v, p) return { Type = "ISCloseVehicleDoor", vehicle = v, part = p } end }
Mechanics.commands.mechanics_close(player, {})
check(#jobs.queue == 2 and jobs.queue[2].Type == "ISCloseVehicleDoor", "closed at the hood: it closes after the job")
check(B42Menu.mechanics.workedOn(player) == vehicle, "the car keeps its card")
local shown = #shows
check(B42Menu.mechanics.reopen(player, vehicle) == true and #shows == shown + 1, "the job still runs: open again")
check(#jobs.queue == 1 and jobs.queue[1] == deflate, "the job goes on, and the hood stays open")
_, _, state = Mechanics.commands.mechanics_state(player, {})
check(state.job and state.job.name == "Deflating", "with the job's bar")
Mechanics.commands.mechanics_close(player, {})
table.remove(jobs.queue, 1)
check(B42Menu.mechanics.reopen(player, vehicle) == false, "the job is done, only the hood left to close: the game's way")
jobs.queue = { { Type = "ISEatFoodAction" }, { Type = "ISFixVehiclePartAction", vehicle = {}, vehiclePart = {} } }
check(B42Menu.mechanics.reopen(player, vehicle) == false, "a job that isn't about the car: the game's way")
distance = 6.5
check(B42Menu.mechanics.workedOn(player) == nil, "walked away: no card")
distance = 1
check(B42Menu.mechanics.workedOn(player) == nil, "and none on coming back")
