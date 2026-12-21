-- Test kits (mod/dev, development builds only): the Tailor kit against fakes of the inventory,
-- clothing and the action queue. Run with: python tools/test-lua.py
local MOD = MOD_ROOT
package.path = MOD .. "/common/media/lua/client/?.lua;" .. MOD .. "/42/media/lua/client/?.lua;"
  .. MOD .. "/../dev/ZomboidDS/42/media/lua/client/?.lua;" .. package.path

function getTimestampMs() return 0 end
function instanceof() return false end
function getText(k) return k end
function isClient() return false end
local events = {}
function triggerEvent(name) events[#events + 1] = name end
local function check(cond, msg) if not cond then error("FAIL: " .. msg, 2) end print("ok   " .. msg) end

BloodBodyPartType = setmetatable({}, { __index = function(_, k) return k end })
BodyPartType = BloodBodyPartType
Perks = { Tailoring = "Tailoring", Woodwork = "Woodwork", MetalWelding = "MetalWelding", Doctor = "Doctor" }
Fluid = { Water = "Water" }

local function newContainer()
  local c = { items = {} }
  function c:AddItem(fullType)
    local item = { type = fullType, holes = {}, patches = {}, condition = 10 }
    function item:getVisual() local i = self return { setHole = function(_, part) i.holes[part] = true end } end
    function item:getCondition() return self.condition end
    function item:setCondition(v) self.condition = v end
    function item:getCondLossPerHole() return 1.25 end
    function item:addPatch(_, part, fabric) self.patches[part] = fabric end
    function item:getInventory() self.inner = self.inner or newContainer() return self.inner end
    function item:getOffAge() return 4 end
    function item:getOffAgeMax() return 8 end
    function item:setAge(v) self.age = v end
    function item:setFreezingTime(v) self.frozen = v >= 100 end
    function item:setCooked(v) self.cooked = v end
    function item:setUsedDelta(v) self.charge = v end
    function item:setBurnt(v) self.burnt = v end
    function item:setUnwanted(_, v) self.unwanted = v end
    function item:getRecordedMediaIndex() return self.media and 1 or -1 end
    function item:getScriptItem() local i = self return { getRecordedMediaCat = function() return i.type == "Base.VHS_Retail" and "Retail-VHS" or "CDs" end } end
    function item:setRecordedMediaData(media) self.media = media end
    function item:getFluidContainer()
      if self.type ~= "Base.Pot" and self.type ~= "Base.PetrolCan" and self.type ~= "Base.WaterBottle" then return nil end
      local i = self
      return { getCapacity = function() return 2 end, addFluid = function(_, fluid, amount) i.fluid, i.amount = fluid, amount end }
    end
    table.insert(self.items, item)
    return item
  end
  function c:count(fullType) local n = 0 for _, i in ipairs(self.items) do if i.type == fullType then n = n + 1 end end return n end
  function c:find(fullType) for _, i in ipairs(self.items) do if i.type == fullType then return i end end end
  return c
end
local inventory = newContainer()
local levels = {}
local injuries = {}
local function bodyPart(id)
  return { setScratched = function() injuries[id] = "scratch" end, setCut = function() injuries[id] = "cut" end,
    generateDeepShardWound = function() injuries[id] = "glass" end }
end
local player = { getInventory = function() return inventory end, getPlayerNum = function() return 0 end,
  getBodyDamage = function() return { getBodyPart = function(_, id) return bodyPart(id) end } end,
  setPerkLevelDebug = function(_, perk, level) levels[perk] = level end,
  getXp = function() return { setXPToLevel = function(_, perk, level) levels[perk .. "xp"] = level end } end,
  setPrimaryHandItem = function(self, item) self.hand = item end }
getZomboidRadio = function() return { getRecordedMedia = function() return {
  getRandomFromCategory = function(_, category) return { category = category } end } end } end
function instanceItem(fullType) return { type = fullType } end
local queued = {}
ISTimedActionQueue = { add = function(action) queued[#queued + 1] = action end }
ISWearClothing = { new = function(_, chr, item) return { wear = item, chr = chr } end }

local B42 = require("ZomboidDS/Adapters/B42")
require("ZomboidDS/Dev/TestKits")

local hasCap = false
for _, c in ipairs(B42.capabilities) do if c == "dev.kits" then hasCap = true end end
check(hasCap, "the dev mod announces its test kits")
local ok, _, data = B42.commands.dev_kits(player, {})
check(ok and data.kits[1].id == "tailor" and data.kits[1].name == "Tailor", "lists the kits")

check(B42.commands.dev_kit(player, { kit = "tailor" }), "gives the Tailor kit")
check(inventory:count("Base.Needle") == 1 and inventory:count("Base.Thread") == 1, "a needle and thread")
check(inventory:count("Base.RippedSheets") == 6 and inventory:count("Base.DenimStrips") == 3 and inventory:count("Base.LeatherStrips") == 0,
  "6 Rags and 3 Denim Strips, no Leather Strips")
local jacket = inventory:find("Base.Jacket_LeatherBlack")
check(jacket.holes.UpperArm_L and jacket.holes.ForeArm_R and jacket.condition == 6, "a jacket with two holes, condition lowered for each")
check(jacket.patches.Torso_Lower ~= nil, "and a patch")
check(queued[1] and queued[1].wear == jacket, "put on the way the game does it")
local bag = inventory:find("Base.Bag_ALICEpack")
local hoodie = bag and bag.inner and bag.inner:find("Base.HoodieDOWN_WhiteTINT")
check(hoodie and hoodie.holes.Torso_Upper and hoodie.holes.ForeArm_L, "a hoodie with holes in a backpack")
check(inventory:count("Base.Shoes_ArmyBoots") == 1, "boots the game can't repair")
check(levels.Tailoring == 4 and levels.Tailoringxp == 4, "Tailoring 4")
check(not B42.commands.dev_kit(player, { kit = "nope" }), "an unknown kit: refused")

check(B42.commands.dev_kit(player, { kit = "build" }), "gives the Build kit")
check(inventory:count("Base.Plank") == 20 and inventory:count("Base.Nails") == 20 and inventory:count("Base.SmallSheetMetal") == 2,
  "planks, nails, and too few metal sheets")
check(levels.Woodwork == 5 and levels.MetalWelding == 3, "Carpentry 5, Welding 3")

check(B42.commands.dev_kit(player, { kit = "craft" }), "gives the Craft kit")
check(inventory:count("Base.Log") == 2 and inventory:count("Base.HuntingKnife") == 1, "logs and tools")

check(B42.commands.dev_kit(player, { kit = "food" }), "gives the Food kit")
local apples = {}
for _, i in ipairs(inventory.items) do if i.type == "Base.Apple" then apples[#apples + 1] = i end end
check(#apples == 7 and apples[6].age == 6 and apples[7].age == 9 and apples[1].age == nil, "5 fresh apples, a stale and a rotten one")
local steaks = {}
for _, i in ipairs(inventory.items) do if i.type == "Base.Steak" then steaks[#steaks + 1] = i end end
check(steaks[2].frozen and steaks[3].cooked and steaks[3].burnt and not steaks[1].cooked, "raw, frozen and burnt steak")
check(inventory:find("Base.Pot").amount == 1 and inventory:find("Base.WaterBottle").amount == 2, "a half pot and a full bottle of water")
check(inventory:find("Base.Bread").unwanted, "bread set Unwanted")

check(B42.commands.dev_kit(player, { kit = "medic" }), "gives the Medic kit")
check(injuries.Hand_L == "scratch" and injuries.ForeArm_R == "cut" and injuries.UpperLeg_L == "glass", "three injuries to treat")
check(inventory:count("Base.Bandage") == 3 and levels.Doctor == 4, "bandages and First Aid 4")

check(B42.commands.dev_kit(player, { kit = "devices" }), "gives the Devices kit")
check(player.hand and player.hand.type == "Base.CDplayer", "a CD player in hand")
local tapes, cds = 0, 0
for _, i in ipairs(inventory.items) do
  if i.type == "Base.VHS_Retail" and i.media and i.media.category == "Retail-VHS" then tapes = tapes + 1 end
  if i.type == "Base.Disc_Retail" and i.media and i.media.category == "CDs" then cds = cds + 1 end
end
check(tapes == 3 and cds == 2 and inventory:count("Base.Battery") == 4, "titled tapes and CDs (one more in the bag), batteries")
check(B42.commands.dev_kit(player, { kit = "exercise" }), "gives the Exercise kit")
check(inventory:count("Base.BarBell") == 1 and inventory:count("Base.DumbBell") == 1, "a barbell and a dumbbell")
check(player.hand and player.hand.type == "Base.BaseballBat", "a bat in hand, to see it put away and back")
-- Vehicles: a street running north-south at x 10..16, everything else indoors.
IsoDirections = { N = "N", W = "W" }
Perks.Mechanics, Perks.Electricity, Fluid.Petrol = "Mechanics", "Electricity", "Petrol"
function getTextOrNull(k) return k == "IGUI_VehicleNameCarNormal" and "Chevalier Dart" or nil end
local taken = {}
getCell = function() return { getGridSquare = function(_, x, y, z)
  if z ~= 0 or math.abs(x) > 60 or math.abs(y) > 60 then return nil end
  return { x = x, y = y, isOutside = function() return x >= 10 and x <= 16 end, isSolidFloor = function() return true end,
    isFree = function() return true end, HasTree = function() return false end, isWaterSquare = function() return false end,
    isVehicleIntersecting = function() return taken[x .. "," .. y] == true end, isBlockedTo = function() return false end }
end } end
local function script(name, file, width, length)
  return { getName = function() return name end, getFullName = function() return "Base." .. name end, getFileName = function() return file end,
    getExtents = function() return { x = function() return width end, z = function() return length end } end }
end
local OWN = "C:\\game\\media\\scripts\\generated\\vehicles\\v.txt"
local MODDED = "C:\\mods\\rv\\42\\media\\scripts\\rv.txt"
local all = { script("CarNormal", OWN, 1.6, 4.7), script("RV", MODDED, 2.4, 8), script("RVBurnt", MODDED, 2.4, 8), script("Camper", MODDED, 2, 6) }
getScriptManager = function() return {
  getVehicle = function(_, name)
    for _, s in ipairs(all) do if s:getFullName() == name then return s end end
    return script(string.sub(name, 6), OWN, 1.6, 4.7)
  end,
  getAllVehicleScripts = function() return { size = function() return #all end, get = function(_, i) return all[i + 1] end } end } end
-- Devices from mods
ItemType = { RADIO = "radio" }
local function itemScript(name, file, kind, category)
  return { getFileName = function() return file end, getObsolete = function() return false end, getFullName = function() return name end,
    getModuleName = function() return string.match(name, "^(.-)%.") end, getDisplayCategory = function() return category end,
    isItemType = function(_, t) return t == kind end }
end
local items = { itemScript("Base.RadioBlack", OWN, "radio"), itemScript("Music.Boombox", MODDED, "radio"),
  itemScript("Music.Tape", MODDED, "normal", "Entertainment"), itemScript("Other.Toy", MODDED, "normal", "Entertainment") }
local vehicleScripts = getScriptManager()
vehicleScripts.getAllItems = function() return { size = function() return #items end, get = function(_, i) return items[i + 1] end } end
getScriptManager = function() return vehicleScripts end
local radios = inventory:count("Base.RadioBlack")
local okD, whyD = B42.commands.dev_kit(player, { kit = "devices_mod" })
check(okD, "gives the Modded devices kit" .. (whyD and (": " .. whyD) or ""))
check(inventory:count("Music.Boombox") == 1 and inventory:count("Music.Tape") == 1, "the mod's player and its tape")
check(inventory:count("Base.RadioBlack") == radios and inventory:count("Other.Toy") == 0, "nothing of the game's own or of other mods")
items = { items[1] }
check(B42.commands.dev_kit(player, { kit = "devices_mod" }) == false, "no such mod: says so")
local cars, removed = {}, {}
function addVehicleDebug(name, dir, _, square)
  local car = { name = name, dir = dir, square = square, parts = {}, ids = {} }
  for _, id in ipairs({ "TireFrontLeft", "EngineDoor", "Muffler", "HeadlightLeft", "GasTank", "Battery", "TruckBed", "DoorFrontLeft" }) do
    local part = { id = id, item = "part", condition = 100, container = id == "TruckBed" and newContainer() or nil }
    if id == "DoorFrontLeft" then part.door = { locked = true, setLocked = function(self, v) self.locked = v end } end
    function part:getDoor() return self.door end
    function part:setCondition(v) self.condition = v end
    function part:setInventoryItem(v) self.item = v end
    function part:getInventoryItem() return self end
    function part:setUsedDelta(v) self.charge = v end
    function part:setContainerContentAmount(v) self.amount = v end
    function part:getContainerCapacity() return 40 end
    function part:getItemContainer() return self.container end
    car.parts[#car.parts + 1] = part
    car.ids[id] = part
  end
  function car:repair() self.repaired = true end
  function car:setAlarmed(v) self.alarmed = v end
  function car:setKeyIsOnDoor(v) self.doorKey = v end
  function car:getSquare() return self.square end
  function car:createVehicleKey() return "key" end
  function car:getPartCount() return #self.parts end
  function car:getPartByIndex(i) return self.parts[i + 1] end
  function car:getPartById(id) return self.ids[id] end
  cars[#cars + 1] = car
  return car
end
function removeVehicle(_, car) removed[#removed + 1] = car end
local plainAdd = inventory.AddItem
function inventory:AddItem(what) if what == "key" then self.key = true return what end return plainAdd(self, what) end
player.getX = function() return 0.5 end
player.getY = function() return 0.5 end
player.getVehicle = function(self) return self.riding end
local known = {}
player.learnRecipe = function(_, name) known[name] = true end

local gave, why, reply = B42.commands.dev_kit(player, { kit = "mechanics" })
check(gave, "gives the car to work on" .. (why and (": " .. why) or ""))
check(cars[1].name == "Base.CarNormal" and cars[1].dir == "N" and cars[1].square.x == 12, "on the nearest street it fits on, along it")
check(string.find(reply.message, "^Chevalier Dart: %d+ steps away, "), "and says where: " .. reply.message)
check(inventory.key and not cars[1].ids.DoorFrontLeft.door.locked, "its key on you, doors unlocked")
check(cars[1].ids.Muffler.item == nil and cars[1].ids.TireFrontLeft.condition == 18 and cars[1].ids.EngineDoor.condition == 45, "with things wrong")
check(cars[1].ids.TruckBed.container:count("Base.NormalCarMuffler1") == 1 and inventory:count("Base.Jack") == 1, "spare parts in the trunk, tools on you")
check(levels.Mechanics == 5 and known["Advanced Mechanics"], "Mechanics 5 and the recipes")

local _, _, first = B42.commands.dev_kit(player, { kit = "vehicle_mod" })
local _, _, second = B42.commands.dev_kit(player, { kit = "vehicle_mod" })
check(cars[2].name == "Base.RV" and cars[3].name == "Base.Camper", "modded vehicles one by one, no wrecks or the game's own")
check(string.find(first.message, "1 of 2", 1, true) and string.find(second.message, "2 of 2", 1, true), "and which one of how many")
check(#removed == 1 and removed[1] == cars[2], "the one before it goes; the car to work on stays")
check(B42.commands.dev_kit(player, { kit = "vehicle" }) and cars[4].name == "Base.PickUpTruck", "other vehicles: a pickup first")
local function give(id)
  local before = #cars
  inventory.key = nil
  local done, failure = B42.commands.dev_kit(player, { kit = id })
  check(done, "gives " .. id .. (failure and (": " .. failure) or ""))
  return cars[before + 1], cars[before + 2]
end
local car = give("vehicle_drive")
check(car.repaired and car.ids.GasTank.amount == 40 and car.ids.Battery.charge == 1 and inventory.key, "a full tank, a charged battery, the key")
car = give("vehicle_locked")
check(car.ids.DoorFrontLeft.door.locked and not inventory.key and car.alarmed == false and levels.Electricity == 2, "locked, no key, no alarm, enough skill to hotwire")
car = give("vehicle_dead")
check(car.ids.GasTank.amount == 0 and car.ids.Battery.charge == 0 and inventory:find("Base.PetrolCan").amount == 2
  and inventory:find("Base.CarBattery1").charge == 1, "nothing in the tank or battery; a full can and a charged battery on you")
local truck, trailer = give("vehicle_tow")
check(truck.name == "Base.PickUpTruck" and trailer.name == "Base.Trailer" and trailer.square.x == truck.square.x
  and trailer.square.y == truck.square.y + 4, "a trailer right behind the pickup, close enough to attach")
player.riding = {}
local sat, reason = B42.commands.dev_kit(player, { kit = "vehicle" })
check(not sat and string.find(reason, "Get out", 1, true) and #removed == 1, "not while you sit in one")
player.riding = nil
for x = 10, 16 do for y = -60, 60 do taken[x .. "," .. y] = true end end
local fitted, full = B42.commands.dev_kit(player, { kit = "mechanics" })
check(not fitted and string.find(full, "No room", 1, true), "says so when there's no room")
print("ALL LUA CHECKS PASSED")
