--- DEVELOPMENT ONLY. Test kits: one command puts a feature's test setup on the player (items, worn
--- clothes, skill levels), so testing on the device doesn't start with a hunt for materials.
---
--- This file lives in mod/dev/ and only goes into the dev builds' mod zip (version "<x>-dev", see
--- bridge/adapter-b42/build.gradle.kts). The release zip is built from mod/ZomboidDS alone and its
--- build fails if a Dev/ file ever gets in. The app's Test kits section exists only in the debug and
--- dev builds as well.
---
--- Commands: dev_kits (the list) and dev_kit { kit } (give it). Single player.
local B42 = require("ZomboidDS/Adapters/B42")

local Kits = {}
local order = {}

local function kit(id, name, description, give)
    Kits[id] = { name = name, description = description, give = give }
    order[#order + 1] = id
end

local function add(container, fullType, count)
    local last
    for _ = 1, count or 1 do
        last = container:AddItem(fullType)
    end
    return last
end

--- Holes in `parts` (BloodBodyPartType names), each costing condition like a real one.
local function holes(clothing, parts)
    for _, name in ipairs(parts) do
        clothing:getVisual():setHole(BloodBodyPartType[name])
        clothing:setCondition(math.max(1, math.floor(clothing:getCondition() - clothing:getCondLossPerHole())), false)
    end
end

local function wear(player, item)
    ISTimedActionQueue.add(ISWearClothing:new(player, item))
end

local function setSkill(player, perk, level)
    player:setPerkLevelDebug(perk, level)
    player:getXp():setXPToLevel(perk, level)
end

kit("tailor", "Tailor", "Needle, thread, 6 Rags, 3 Denim Strips (no Leather Strips); a worn Leather Jacket with "
    .. "two holes and a leather patch; a Hoodie with holes in a backpack; Military Boots; Tailoring 4.",
    function(player)
        local inventory = player:getInventory()
        add(inventory, "Base.Needle")
        add(inventory, "Base.Thread")
        add(inventory, "Base.RippedSheets", 6)
        add(inventory, "Base.DenimStrips", 3)
        local jacket = add(inventory, "Base.Jacket_LeatherBlack")
        holes(jacket, { "UpperArm_L", "ForeArm_R" })
        jacket:addPatch(player, BloodBodyPartType.Torso_Lower, instanceItem("Base.LeatherStrips"))
        wear(player, jacket)
        local bag = add(inventory, "Base.Bag_ALICEpack")
        local hoodie = add(bag:getInventory(), "Base.HoodieDOWN_WhiteTINT")
        holes(hoodie, { "Torso_Upper", "UpperArm_R", "ForeArm_L" })
        add(inventory, "Base.Shoes_ArmyBoots")
        setSkill(player, Perks.Tailoring, 4)
        triggerEvent("OnClothingUpdated", player)
    end)

kit("build", "Build", "Hammer, saw, 20 planks, 100 nails, hinges and doorknobs (a Wood Door); propane torch, "
    .. "welding mask and rods, 3 metal pipes but only 2 small metal sheets (something short); Carpentry 5, Welding 3.",
    function(player)
        local inventory = player:getInventory()
        add(inventory, "Base.Hammer")
        add(inventory, "Base.Saw")
        add(inventory, "Base.Plank", 20)
        add(inventory, "Base.Nails", 20) -- 5 a piece
        add(inventory, "Base.Hinge", 4)
        add(inventory, "Base.Doorknob", 2)
        add(inventory, "Base.BlowTorch")
        add(inventory, "Base.WeldingMask")
        add(inventory, "Base.WeldingRods")
        add(inventory, "Base.MetalPipe", 3)
        add(inventory, "Base.SmallSheetMetal", 2)
        setSkill(player, Perks.Woodwork, 5)
        setSkill(player, Perks.MetalWelding, 3)
    end)

kit("craft", "Craft", "Hunting knife, saw, hammer, scissors; 2 logs, 4 planks, 25 nails, 2 sheets, a tree branch, "
    .. "twine, duct tape, glue: something to make in most of Craft's categories.",
    function(player)
        local inventory = player:getInventory()
        add(inventory, "Base.HuntingKnife")
        add(inventory, "Base.Saw")
        add(inventory, "Base.Hammer")
        add(inventory, "Base.Scissors")
        add(inventory, "Base.Log", 2)
        add(inventory, "Base.Plank", 4)
        add(inventory, "Base.Nails", 5)
        add(inventory, "Base.Sheet", 2)
        add(inventory, "Base.TreeBranch2")
        add(inventory, "Base.Twine")
        add(inventory, "Base.DuctTape")
        add(inventory, "Base.Glue")
    end)

--- Food `age` days old: fresh, stale (between the two limits) or rotten (past the last one).
local function aged(item, state)
    local off, offMax = item:getOffAge(), item:getOffAgeMax()
    if state == "stale" then
        item:setAge((off + offMax) / 2)
    elseif state == "rotten" then
        item:setAge(offMax + 1)
    end
    return item
end

kit("food", "Food", "5 fresh apples (a stack), a stale and a rotten one; raw, frozen and burnt steak, cooked chicken; "
    .. "soup and a tin opener; a pot half full of water, a full water bottle, a pan; bread set Unwanted.",
    function(player)
        local inventory = player:getInventory()
        add(inventory, "Base.Apple", 5)
        aged(add(inventory, "Base.Apple"), "stale")
        aged(add(inventory, "Base.Apple"), "rotten")
        add(inventory, "Base.Steak")
        add(inventory, "Base.Steak"):setFreezingTime(100)
        local burnt = add(inventory, "Base.Steak")
        burnt:setCooked(true)
        burnt:setBurnt(true)
        add(inventory, "Base.Chicken"):setCooked(true)
        add(inventory, "Base.TinnedSoup")
        add(inventory, "Base.TinOpener")
        for fullType, fraction in pairs({ ["Base.Pot"] = 0.5, ["Base.WaterBottle"] = 1 }) do
            local fluids = add(inventory, fullType):getFluidContainer()
            if fluids then fluids:addFluid(Fluid.Water, fluids:getCapacity() * fraction) end
        end
        add(inventory, "Base.Pan")
        add(inventory, "Base.Bread"):setUnwanted(player, true)
    end)

kit("medic", "Medic", "A scratch on the left hand, a cut on the right forearm, glass in a deep wound on the left "
    .. "thigh; bandages, ripped sheets, disinfectant, tweezers, suture needle; First Aid 4.",
    function(player)
        local body = player:getBodyDamage()
        body:getBodyPart(BodyPartType.Hand_L):setScratched(true, true)
        body:getBodyPart(BodyPartType.ForeArm_R):setCut(true, true)
        body:getBodyPart(BodyPartType.UpperLeg_L):generateDeepShardWound()
        local inventory = player:getInventory()
        add(inventory, "Base.Bandage", 3)
        add(inventory, "Base.RippedSheets", 3)
        add(inventory, "Base.Disinfectant")
        add(inventory, "Base.Tweezers")
        add(inventory, "Base.SutureNeedle")
        setSkill(player, Perks.Doctor, 4)
    end)

--- A tape or CD with a title from its category, as the game's loot gives one.
local function recorded(container, fullType)
    local item = add(container, fullType)
    if item:getRecordedMediaIndex() < 0 then
        local category = item:getScriptItem():getRecordedMediaCat()
        local media = getZomboidRadio():getRecordedMedia():getRandomFromCategory(category)
        if media ~= nil then item:setRecordedMediaData(media) end
    end
    return item
end

kit("devices", "Devices", "A CD Player in your hand; a ValuTech Radio and a walkie-talkie; 3 VHS tapes and 3 CDs "
    .. "(one CD in a backpack); 4 batteries; headphones and earbuds. Find a TV for the tapes.",
    function(player)
        local inventory = player:getInventory()
        local cdPlayer = add(inventory, "Base.CDplayer")
        player:setPrimaryHandItem(cdPlayer)
        add(inventory, "Base.RadioBlack")
        add(inventory, "Base.WalkieTalkie3")
        for _ = 1, 3 do recorded(inventory, "Base.VHS_Retail") end
        for _ = 1, 2 do recorded(inventory, "Base.Disc_Retail") end
        local bag = add(inventory, "Base.Bag_Schoolbag")
        recorded(bag:getInventory(), "Base.Disc_Retail")
        add(inventory, "Base.Battery", 4)
        add(inventory, "Base.Headphones")
        add(inventory, "Base.Earbuds")
    end)

--- Whether a script comes from a mod: the game's own are all in scripts/generated.
local function isModded(script)
    local file = string.gsub(string.lower(tostring(script:getFileName())), "\\", "/")
    return not string.find(file, "scripts/generated/", 1, true)
end

kit("devices_mod", "Modded devices", "One of each radio or player your mods add, a few entertainment items from the "
    .. "same mods (their tapes or records), and 4 batteries.",
    function(player)
        local inventory = player:getInventory()
        local all = getScriptManager():getAllItems()
        local devices, extras, modules = {}, {}, {}
        for i = 0, all:size() - 1 do
            local script = all:get(i)
            if isModded(script) and not script:getObsolete() then
                if script:isItemType(ItemType.RADIO) then
                    devices[#devices + 1] = script:getFullName()
                    modules[script:getModuleName()] = true
                elseif script:getDisplayCategory() == "Entertainment" then
                    extras[#extras + 1] = script
                end
            end
        end
        if #devices == 0 then error("None found: is a mod with radios or players on in this save?", 0) end
        for i = 1, math.min(#devices, 8) do add(inventory, devices[i]) end
        local given = 0
        for _, script in ipairs(extras) do
            if given < 6 and modules[script:getModuleName()] then
                add(inventory, script:getFullName())
                given = given + 1
            end
        end
        add(inventory, "Base.Battery", 4)
        return "Added " .. math.min(#devices, 8) .. " devices, " .. given .. " tapes or records and 4 batteries"
    end)

kit("exercise", "Exercise", "A barbell and a dumbbell (all seven exercises open); a baseball bat in your hand and "
    .. "a school bag on your back, which exercising puts away and puts back after.",
    function(player)
        local inventory = player:getInventory()
        add(inventory, "Base.BarBell")
        add(inventory, "Base.DumbBell")
        local bat = add(inventory, "Base.BaseballBat")
        player:setPrimaryHandItem(bat)
        wear(player, add(inventory, "Base.Bag_Schoolbag"))
    end)

--- A newspaper or flyer with a printed page, as the game's OnCreate gives one (RecipeCodeHelper
--- setPrintMediaInfo); only if the game didn't already (AddItem may not run OnCreate).
local function printed(container, fullType, title, info, text, id)
    local item = add(container, fullType)
    local data = item:getModData()
    if data.printMedia == nil then
        data.printMedia = { title = title, info = info, text = text, id = id }
        data.literatureTitle = title
        item:setName(getText(title))
    end
    return item
end

kit("reading", "Reading", "A recent newspaper (Knox Knews) and two flyers (the Sunstar Motel, with Show on map, and a "
    .. "random one): read them for the reader. An alarm clock for Set Alarm.",
    function(player)
        local inventory = player:getInventory()
        printed(inventory, "Base.Newspaper_Recent", "Print_Media_KnoxKnews_July1_title", "Print_Media_KnoxKnews_July1_info",
            "Print_Text_KnoxKnews_July1_info", "KnoxKnews_July1")
        -- The Sunstar Motel even if the game picked another: it has a place on the map.
        local flyer = add(inventory, "Base.Flier")
        flyer:getModData().printMedia = { title = "Print_Media_SunstarMotel_title", info = "Print_Media_SunstarMotel_info",
            text = "Print_Text_SunstarMotel_info", id = "sunstarmotel" }
        flyer:getModData().literatureTitle = "Print_Media_SunstarMotel_title"
        flyer:setName(getText("Print_Media_SunstarMotel_title"))
        add(inventory, "Base.Flier")
        add(inventory, "Base.AlarmClock2")
    end)

kit("info", "Info", "A placed generator next to you (east), 60% fuel: use Generator Info on it; a full gas can; a "
    .. "hand shovel, tomato seeds and water to plant something and check its Info.",
    function(player)
        local inventory = player:getInventory()
        -- Placed, as dropping a carried one does (IsoGenerator from the item), on the square east of you.
        local here = player:getCurrentSquare()
        local square = getCell():getGridSquare(here:getX() + 1, here:getY(), here:getZ()) or here
        local generator = IsoGenerator.new(instanceItem("Base.Generator"), getCell(), square)
        generator:setFuel(60)
        generator:setCondition(80)
        local can = add(inventory, "Base.PetrolCan")
        local fluid = can.getFluidContainer and can:getFluidContainer() or nil
        if fluid ~= nil and Fluid ~= nil and Fluid.Petrol ~= nil then
            fluid:addFluid(Fluid.Petrol, fluid:getCapacity())
        end
        add(inventory, "Base.HandShovel")
        add(inventory, "Base.TomatoBagSeed2")
        add(inventory, "Base.WaterBottle")
    end)

kit("character", "Character", "Long hair and a long beard to cut (Info: Change), scissors and a razor; soaked to the "
    .. "skin with wet clothes (Status: the temperature card, colder outside); Carpentry 8, Long Blunt 6, "
    .. "Fitness 6, and a skill book's x3 on Carpentry (Skills: the arrows).",
    function(player)
        local inventory = player:getInventory()
        add(inventory, "Base.Scissors")
        add(inventory, "Base.Razor")
        local visual = player:getHumanVisual()
        if player:isFemale() then
            visual:setHairModel("Long2")
        else
            visual:setHairModel("Fabian")
            visual:setBeardModel("Long")
        end
        player:resetModel()
        -- Soaked like the game's own "A Really CD DA" challenge does it, and the clothes too.
        player:getStats():set(CharacterStat.WETNESS, CharacterStat.WETNESS:getMaximumValue())
        local parts = player:getBodyDamage():getBodyParts()
        for i = 0, parts:size() - 1 do
            parts:get(i):setWetness(CharacterStat.WETNESS:getMaximumValue())
        end
        local worn = player:getWornItems()
        for i = 0, worn:size() - 1 do
            local item = worn:getItemByIndex(i)
            if item then
                pcall(function() item:setWetness(100) end) -- clothing only
            end
        end
        setSkill(player, Perks.Woodwork, 8)
        setSkill(player, Perks.Blunt, 6)
        setSkill(player, Perks.Fitness, 6)
        player:getXp():addXpMultiplier(Perks.Woodwork, 3, 0, 10)
    end)

-- Vehicles: put on the street near the player, as the game's own debug tools do it (addVehicleDebug).

--- Can a car stand on every square of this box? Outside, nothing on it, no fence or wall through it.
local function clear(x, y, halfWidth, halfLength)
    local cell = getCell()
    for sx = x - halfWidth, x + halfWidth do
        for sy = y - halfLength, y + halfLength do
            local square = cell:getGridSquare(sx, sy, 0)
            if square == nil or not square:isOutside() or not square:isSolidFloor() or not square:isFree(false)
                or square:HasTree() or square:isWaterSquare() or square:isVehicleIntersecting() then
                return false
            end
            local west = sx > x - halfWidth and cell:getGridSquare(sx - 1, sy, 0)
            local north = sy > y - halfLength and cell:getGridSquare(sx, sy - 1, 0)
            if (west and square:isBlockedTo(west)) or (north and square:isBlockedTo(north)) then
                return false
            end
        end
    end
    return true
end

--- The nearest spot for something of this size: its middle square and the way it stands.
local function findSpot(player, width, length)
    local halfWidth = math.ceil(width / 2) + 1
    local halfLength = math.ceil(length / 2) + 1
    local px, py = math.floor(player:getX()), math.floor(player:getY())
    local function try(x, y)
        if clear(x, y, halfWidth, halfLength) then return x, y, IsoDirections.N end
        if clear(x, y, halfLength, halfWidth) then return x, y, IsoDirections.W end
    end
    -- Square rings around the player, nearest first.
    for ring = halfWidth + 1, 45 do
        for i = -ring, ring do
            for _, spot in ipairs({ { i, -ring }, { i, ring }, { -ring, i }, { ring, i } }) do
                local x, y, dir = try(px + spot[1], py + spot[2])
                if x then return x, y, dir end
            end
        end
    end
end

--- Where it is as you see it: the game looks at the world from a corner.
local function whereabouts(player, x, y)
    local dx, dy = x - player:getX(), y - player:getY()
    local right, down = dx - dy, dx + dy
    local steps = math.floor(math.sqrt(dx * dx + dy * dy) + 0.5)
    local vertical = down < 0 and "up" or "down"
    local horizontal = right < 0 and "left" or "right"
    local side
    if math.abs(right) > 2 * math.abs(down) then
        side = horizontal
    elseif math.abs(down) > 2 * math.abs(right) then
        side = vertical
    else
        side = vertical .. " and " .. horizontal
    end
    return steps .. " steps away, " .. side .. " on the screen"
end

local function vehicleName(script)
    return getTextOrNull("IGUI_VehicleName" .. script:getName()) or script:getName()
end

local function each(vehicle, change)
    for i = 0, vehicle:getPartCount() - 1 do
        change(vehicle:getPartByIndex(i))
    end
end

--- Puts it there, unlocked and with its key in your inventory; `locked`: doors locked, no key.
--- Errors with the reason if the game refuses (dev_kit reports it).
local function place(player, script, x, y, dir, locked)
    local vehicle = addVehicleDebug(script:getFullName(), dir, nil, getCell():getGridSquare(x, y, 0))
    if vehicle == nil or vehicle:getSquare() == nil then
        error("The game refused to put a " .. vehicleName(script) .. " there; move a bit and try again", 0)
    end
    if not locked then
        local key = vehicle:createVehicleKey()
        if key ~= nil then player:getInventory():AddItem(key) end
    end
    each(vehicle, function(part)
        local door = part:getDoor()
        if door ~= nil then door:setLocked(locked == true) end
    end)
    return vehicle
end

--- Finds a spot for the vehicle and puts it there. Returns the vehicle and where it is.
local function spawn(player, script, locked)
    if player:getVehicle() ~= nil then
        error("Get out of your vehicle first", 0)
    end
    local extents = script:getExtents()
    local x, y, dir = findSpot(player, extents:x(), extents:z())
    if x == nil then
        error("No room for a " .. vehicleName(script) .. " within 45 steps; try a more open place", 0)
    end
    local vehicle = place(player, script, x, y, dir, locked)
    return vehicle, vehicleName(script) .. ": " .. whereabouts(player, x, y)
end

local function withPart(vehicle, id, change)
    local part = vehicle:getPartById(id)
    if part ~= nil then change(part) end
end

--- Everything repaired; the tank and the battery filled to `fuel` and `charge` (0..1).
local function ready(vehicle, fuel, charge)
    vehicle:repair()
    withPart(vehicle, "GasTank", function(part) part:setContainerContentAmount(part:getContainerCapacity() * fuel) end)
    withPart(vehicle, "Battery", function(part)
        local battery = part:getInventoryItem()
        if battery ~= nil then battery:setUsedDelta(charge) end
    end)
end

local function ownVehicle(name)
    return getScriptManager():getVehicle("Base." .. name)
end

kit("vehicle_drive", "Car: ready to drive", "A car near you in perfect shape: full tank, charged battery, its key on you.",
    function(player)
        local vehicle, where = spawn(player, ownVehicle("CarNormal"))
        ready(vehicle, 1, 1)
        return where
    end)

kit("vehicle_locked", "Car: locked, no key", "A good car near you with every door locked and no key or alarm. A crowbar for the "
    .. "window; Electricity 2 and Mechanics 3, enough to hotwire it.",
    function(player)
        local vehicle, where = spawn(player, ownVehicle("CarNormal"), true)
        ready(vehicle, 1, 1)
        vehicle:setAlarmed(false)
        vehicle:setKeyIsOnDoor(false) -- the game leaves one now and then
        add(player:getInventory(), "Base.Crowbar")
        add(player:getInventory(), "Base.Screwdriver")
        setSkill(player, Perks.Electricity, 2)
        setSkill(player, Perks.Mechanics, 3)
        return where
    end)

kit("vehicle_dead", "Car: won't start", "A car near you with an empty tank and a flat battery; its key, a full gas can, a "
    .. "charged battery and a screwdriver and wrench on you.",
    function(player)
        local vehicle, where = spawn(player, ownVehicle("CarNormal"))
        ready(vehicle, 0, 0)
        local inventory = player:getInventory()
        local fluid = add(inventory, "Base.PetrolCan"):getFluidContainer()
        if fluid ~= nil then fluid:addFluid(Fluid.Petrol, fluid:getCapacity()) end
        add(inventory, "Base.CarBattery1"):setUsedDelta(1)
        add(inventory, "Base.Screwdriver")
        add(inventory, "Base.Wrench")
        return where
    end)

kit("vehicle_tow", "Pickup and trailer", "A pickup ready to drive with a trailer right behind it, not hitched yet.",
    function(player)
        if player:getVehicle() ~= nil then
            error("Get out of your vehicle first", 0)
        end
        local pickup, trailer = ownVehicle("PickUpTruck"), ownVehicle("Trailer")
        local x, y, dir = findSpot(player, 2.5, 11)
        if x == nil then
            error("No room for a pickup with a trailer within 45 steps; try a more open place", 0)
        end
        -- Four squares apart: the hitches must be within a square of each other to attach. Behind is south or east.
        local bx, by = 0, 1
        if dir == IsoDirections.W then bx, by = 1, 0 end
        ready(place(player, pickup, x - 3 * bx, y - 3 * by, dir), 1, 1)
        ready(place(player, trailer, x + bx, y + by, dir), 1, 1)
        return vehicleName(pickup) .. " and trailer: " .. whereabouts(player, x, y)
    end)

kit("mechanics", "Car: to work on", "A car near you with things wrong: a worn tire (nearly flat), a damaged hood, no "
    .. "muffler, no left headlight. Its key and the tools on you, spare parts in its trunk; Mechanics 5, Welding 2, all car recipes.",
    function(player)
        local vehicle, where = spawn(player, ownVehicle("CarNormal"))
        withPart(vehicle, "TireFrontLeft", function(part)
            part:setCondition(18)
            part:setContainerContentAmount(8, true, true)
        end)
        withPart(vehicle, "EngineDoor", function(part) part:setCondition(45) end)
        withPart(vehicle, "Muffler", function(part) part:setInventoryItem(nil) end)
        withPart(vehicle, "HeadlightLeft", function(part) part:setInventoryItem(nil) end)
        withPart(vehicle, "GasTank", function(part) part:setContainerContentAmount(part:getContainerCapacity() / 2) end)
        withPart(vehicle, "TruckBed", function(part)
            local trunk = part:getItemContainer()
            if trunk == nil then return end
            add(trunk, "Base.NormalTire1")
            add(trunk, "Base.OldTire1"):setCondition(40)
            add(trunk, "Base.NormalBrake1")
            add(trunk, "Base.NormalCarMuffler1")
            add(trunk, "Base.CarBattery1")
        end)
        local inventory = player:getInventory()
        for _, tool in ipairs({ "Jack", "LugWrench", "Wrench", "Screwdriver", "TirePump", "BlowTorch", "WeldingMask", "LightBulb" }) do
            add(inventory, "Base." .. tool)
        end
        add(inventory, "Base.SheetMetal")
        add(inventory, "Base.SmallSheetMetal", 2)
        add(inventory, "Base.Screws", 2)
        add(inventory, "Base.EngineParts", 5)
        setSkill(player, Perks.Mechanics, 5)
        setSkill(player, Perks.MetalWelding, 2)
        for _, recipe in ipairs({ "Basic Mechanics", "Intermediate Mechanics", "Advanced Mechanics" }) do
            player:learnRecipe(recipe)
        end
        return where
    end)

--- Each press the next vehicle of `list()`; the one before it goes, so the street doesn't fill up.
local function nextOf(list)
    local index, last = 0, nil
    return function(player)
        local scripts = list()
        if #scripts == 0 then
            error("None found: is a vehicle mod on in this save?", 0)
        end
        if player:getVehicle() ~= nil then
            error("Get out of your vehicle first", 0)
        end
        if last ~= nil then
            pcall(removeVehicle, player, last)
            last = nil
        end
        index = index % #scripts + 1
        local vehicle, where = spawn(player, scripts[index])
        last = vehicle
        pcall(ready, vehicle, 1, 1)
        return where .. " (" .. index .. " of " .. #scripts .. ")"
    end
end

kit("vehicle", "Other vehicle", "Each press the next one near you, ready to drive: pickup, van with seats, step van, sports "
    .. "car, small car, police car, trailer. The one before it goes.",
    nextOf(function()
        local scripts = {}
        for _, name in ipairs({ "PickUpTruck", "VanSeats", "StepVan", "SportsCar", "SmallCar", "CarLightsPolice", "Trailer" }) do
            scripts[#scripts + 1] = ownVehicle(name)
        end
        return scripts
    end))

kit("vehicle_mod", "Modded vehicle", "Each press the next vehicle from your mods near you, ready to drive. The one before it goes.",
    nextOf(function()
        local scripts = {}
        local all = getScriptManager():getAllVehicleScripts()
        for i = 0, all:size() - 1 do
            local script = all:get(i)
            local name = script:getName()
            if isModded(script) and not string.find(name, "Burnt", 1, true)
                and not string.find(name, "Smashed", 1, true) then
                scripts[#scripts + 1] = script
            end
        end
        return scripts
    end))

B42.commands.dev_kits = function(_player, _args)
    local list = {}
    for _, id in ipairs(order) do
        list[#list + 1] = { id = id, name = Kits[id].name, description = Kits[id].description }
    end
    return true, nil, { kits = list }
end

B42.commands.dev_kit = function(player, args)
    local chosen = Kits[tostring(args.kit)]
    if chosen == nil then
        return false, "No such kit"
    end
    if isClient() then
        return false, "Test kits are for single player"
    end
    local ok, result = pcall(chosen.give, player)
    if not ok then
        return false, "The kit failed: " .. tostring(result)
    end
    -- What to tell the player, if the kit has something to say (where the car is).
    return true, nil, result ~= nil and { message = result } or nil
end

table.insert(B42.capabilities, "dev.kits")
