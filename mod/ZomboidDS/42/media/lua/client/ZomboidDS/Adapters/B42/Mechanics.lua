--- The game's Vehicle Mechanics window (42.23 ISVehicleMechanics) as the app's panel: the car's parts
--- with their condition, the game's car picture, a part's details and its right-click menu, the job
--- the player is doing and how the last one went.
---
--- The game's own window object does the work, never shown: a stand-in that falls back on it for
--- everything else records what it draws (renderPartDetail) and the menu it builds
--- (doPartContextMenu), so other mods' changes to that window come along.
local Util = require("ZomboidDS/Adapters/B42/Util")
local B42Menu = require("ZomboidDS/Adapters/B42Menu")
local Here = require("ZomboidDS/Adapters/B42/Here")
local try, round = Util.try, Util.round

local Mechanics = {}

--- playerNum -> { vehicle, hood, seen, result } while the app's panel stands in for the window.
local open = {}

--- playerNum -> the last closed one's { vehicle, hood, closing }: its car keeps its card on Here.
local last = {}

local MAX_DISTANCE = 6 -- tiles, as ISVehicleMechanics:update
local STALE_MS = 5000 -- the app stopped asking: its panel is no longer there

-- Opening and closing ---------------------------------------------------------------------

local function windowOf(playerNum)
    return getPlayerMechanicsUI and getPlayerMechanicsUI(playerNum) or nil
end

--- Closes the panel as the window's setVisible(false) does: the car back to sleep, and the hood
--- closed again if the player opened it for this and still stands there.
local function closePanel(playerNum)
    local entry = open[playerNum]
    if entry == nil then return end
    open[playerNum] = nil
    local ui = windowOf(playerNum)
    if ui ~= nil then
        ui.isReallyVisible, ui.close, ui.startFlashGreen, ui.startFlashRed = nil, nil, nil, nil -- the class's again
        ui.usedHood = nil
    end
    try(entry.vehicle, "setActiveInBullet", false)
    try(entry.vehicle, "setMechanicUIOpen", false)
    if entry.hood ~= nil and try(entry.vehicle, "isInArea", try(entry.hood, "getArea"), entry.player) then
        entry.closing = ISCloseVehicleDoor:new(entry.player, entry.vehicle, entry.hood)
        ISTimedActionQueue.add(entry.closing)
    end
    last[playerNum] = { vehicle = entry.vehicle, hood = entry.hood, closing = entry.closing }
    Here.lookAgainSoon()
end

--- While the panel is open the game's window object answers as if it were open: the game asks it
--- whether to close instead of open (Mechanics or the hood again), and tells it how a job went.
--- `again`: reopened during a job, so the hood stays as it is.
local function openPanel(player, vehicle, hood, again)
    local playerNum = player:getPlayerNum()
    closePanel(playerNum)
    local entry = { player = player, vehicle = vehicle, hood = hood, seen = getTimestampMs(), results = 0 }
    open[playerNum] = entry
    local ui = windowOf(playerNum)
    ui.vehicle = vehicle
    ui.usedHood = hood
    ui.isReallyVisible = function()
        if open[playerNum] == entry and getTimestampMs() - entry.seen > STALE_MS then
            closePanel(playerNum)
        end
        return open[playerNum] == entry
    end
    ui.close = function() closePanel(playerNum) end
    local function flash(result)
        return function()
            entry.result = result
            entry.results = entry.results + 1
        end
    end
    ui.startFlashGreen = flash("success")
    ui.startFlashRed = flash("failure")
    try(vehicle, "setActiveInBullet", true)
    try(vehicle, "setMechanicUIOpen", true)
    if hood ~= nil and not again then
        ISTimedActionQueue.add(ISOpenVehicleDoor:new(player, vehicle, hood))
    end
end

--- Whether the player is still at the vehicle, on foot, and it's still there.
local function isAt(player, vehicle)
    local square = try(vehicle, "getSquare")
    return square ~= nil and (try(try(square, "getMovingObjects"), "indexOf", vehicle) or -1) >= 0
        and player:getVehicle() == nil and player:DistTo(vehicle:getX(), vehicle:getY()) <= MAX_DISTANCE
end

--- The open panel's car, or nil once it's gone, the player walked off (ISVehicleMechanics:update) or
--- got in: then the app shows the dashboard.
local function current(player)
    local entry = open[player:getPlayerNum()]
    if entry == nil then return nil end
    if not isAt(player, entry.vehicle) then
        closePanel(player:getPlayerNum())
        return nil
    end
    entry.seen = getTimestampMs()
    return entry
end

--- The game's window with `extra` on top: what isn't in it comes from the window itself.
local function standIn(entry, extra)
    local ui = windowOf(entry.player:getPlayerNum())
    extra.chr, extra.playerNum, extra.vehicle = entry.player, entry.player:getPlayerNum(), entry.vehicle
    return setmetatable(extra, { __index = ui })
end

-- The game's colours and tooltips ------------------------------------------------------------

--- Where a colour is between the game's bad (0) and good (1) highlight colours (the player can pick
--- them); nil for one that isn't in between, like white.
local function tone(r, g, b)
    local bad, good = getCore():getBadHighlitedColor(), getCore():getGoodHighlitedColor()
    local from = { bad:getR(), bad:getG(), bad:getB() }
    local to = { good:getR(), good:getG(), good:getB() }
    local colour = { r, g, b }
    local along, length = 0, 0
    for i = 1, 3 do
        along = along + (colour[i] - from[i]) * (to[i] - from[i])
        length = length + (to[i] - from[i]) * (to[i] - from[i])
    end
    if length == 0 then return nil end
    local t = along / length
    local off = 0
    for i = 1, 3 do
        local d = colour[i] - (from[i] + t * (to[i] - from[i]))
        off = off + d * d
    end
    if off > 0.06 then return nil end
    return round(math.max(0, math.min(1, t)), 2)
end

--- A tooltip's rich text as lines with their colour: <LINE> starts one, <GHC> (good), <BHC> (bad) and
--- <RGB:r,g,b> colour what follows. Without its "Needs:" heading.
local function tooltipLines(text)
    local lines = {}
    if type(text) ~= "string" then return lines end
    local needs, damage = getText("Tooltip_craft_Needs"), getText("Tooltip_chanceFailure")
    local colour, words = nil, ""
    local lineColour = nil
    local function finish()
        local line = string.gsub(words, "%s+", " ")
        line = string.gsub(line, "^ ", "")
        line = string.gsub(line, " $", "")
        if line ~= "" and string.gsub(line, "%s*:$", "") ~= needs then
            -- The game's own colours for this line mix good with good, so it's always green.
            if string.sub(line, 1, string.len(damage)) == damage then lineColour = 0 end
            -- A recommended skill the player doesn't have yet is green in the game as well: in between.
            local have, want = string.match(line, "(%d+)/(%d+)$")
            if lineColour == 1 and have ~= nil and tonumber(have) < tonumber(want) then lineColour = 0.5 end
            lines[#lines + 1] = { text = line, tone = lineColour }
        end
        words, lineColour = "", nil
    end
    local at = 1
    while at <= string.len(text) do
        local from, to, tag = string.find(text, "<([^>]*)>", at)
        local piece = string.sub(text, at, (from or 0) - 1) -- without a tag: to the end (-1)
        if string.find(piece, "%S") then
            words = words .. " " .. piece
            lineColour = lineColour or colour
        end
        if from == nil then break end
        if tag == "LINE" or tag == "BR" then
            finish()
        elseif tag == "GHC" then
            colour = 1
        elseif tag == "BHC" then
            colour = 0
        elseif string.sub(tag, 1, 4) == "RGB:" then
            local r, g, b = string.match(tag, "RGB:([^,]+),([^,]+),([^,]+)")
            r, g, b = tonumber(r), tonumber(g), tonumber(b)
            colour = r and g and b and tone(r, g, b) or nil
        end
        at = to + 1
    end
    finish()
    return lines
end

-- The car ---------------------------------------------------------------------------------

--- The window's list has no order of its own (it goes over a table); this is the app's.
local CATEGORIES = { "engine", "gastank", "tire", "brakes", "suspension", "door", "lights", "bodywork", "trunk", "seat", "dashboard" }

local function isMissing(part)
    return part:getInventoryItem() == nil and part:getTable("install") ~= nil
end

--- Parts that are no item, so without an icon: the game's own pictures of them (Spare Engine Parts,
--- the dashboard's heating light, the lightbar on the vehicle wheel).
local PART_ICONS = { Engine = "Item_EngineParts", Heater = "icon_heating_light", lightbar = "vehicle_lightbar" }

--- The icon of the part's item, or of the first item that fits when it's missing.
local function itemIcon(part)
    local item = part:getInventoryItem()
    if item ~= nil then
        local name = Util.textureFileName(try(try(item, "getTex"), "getName"))
        if name ~= nil and name ~= "" then return name end
        local icon = try(try(item, "getScriptItem"), "getIcon")
        return icon and ("Item_" .. icon) or nil
    end
    local types = part:getItemType()
    if types == nil or types:isEmpty() then return nil end
    local script = Util.call(getItem, types:get(0))
    return Util.textureFileName(try(try(script, "getNormalTexture"), "getName"))
end

--- The part's icon; the trunk and glove box, no items either, have the one of their container. Nil for
--- one without any (a mod's own part).
local function iconOf(part)
    local id = part:getId()
    return PART_ICONS[id] or itemIcon(part)
        or (ContainerButtonIcons and Util.textureFileName(try(ContainerButtonIcons[id], "getName"))) or nil
end

--- What's left in the battery or the tank, 0-100, as the window's list says behind their names.
local function remaining(part)
    local id = part:getId()
    if id == "Battery" and part:getInventoryItem() ~= nil then
        return math.floor((try(part:getInventoryItem(), "getCurrentUsesFloat") or 0) * 100)
    elseif id == "GasTank" and not isMissing(part) and (part:getContainerCapacity() or 0) > 0 then
        return math.floor(part:getContainerContentAmount() / part:getContainerCapacity() * 100)
    end
    return nil
end

local function describePart(part)
    local missing = isMissing(part)
    return {
        id = part:getId(),
        name = getText("IGUI_VehiclePart" .. part:getId()),
        icon = iconOf(part),
        condition = missing and 0 or part:getCondition(),
        missing = missing or nil,
        left = remaining(part),
    }
end

local function categories(vehicle)
    local byId, order = {}, {}
    for i = 0, vehicle:getPartCount() - 1 do
        local part = vehicle:getPartByIndex(i)
        local id = part:getCategory() or "Other"
        if id ~= "nodisplay" then
            if byId[id] == nil then
                byId[id] = { id = id, name = getText("IGUI_VehiclePartCat" .. id), parts = {} }
                order[#order + 1] = id
            end
            local parts = byId[id].parts
            parts[#parts + 1] = describePart(part)
        end
    end
    local list, added = {}, {}
    local function add(id)
        if byId[id] ~= nil and not added[id] then
            added[id] = true
            list[#list + 1] = byId[id]
        end
    end
    for _, id in ipairs(CATEGORIES) do add(id) end
    for _, id in ipairs(order) do
        if id ~= "Other" then add(id) end -- a mod's own
    end
    add("Other")
    return list
end

--- The game's picture of this car (ISVehicleMechanics:renderCarOverlay): the outline, and per part
--- its white images to colour by condition and where a tap means that part, in the picture's own
--- pixels (the game's boxes are in its window's). nil when the game has none for it.
local function picture(vehicle)
    local overlay = ISCarMechanicsOverlay
    if overlay == nil then return nil end
    local name = try(try(vehicle, "getScript"), "getCarMechanicsOverlay") or vehicle:getScriptName()
    local car = overlay.CarList[name]
    if car == nil or car.imgPrefix == nil then return nil end
    local x, y = car.x or 0, car.y or 0
    local parts = {}
    for i = 0, vehicle:getPartCount() - 1 do
        local part = vehicle:getPartByIndex(i)
        local id = part:getId()
        local props = overlay.PartList[id]
        if props ~= nil then
            local drawn = car.PartList and car.PartList[id] or props
            local images = {}
            if type(drawn.img) == "table" then
                for _, img in ipairs(drawn.img) do images[#images + 1] = car.imgPrefix .. img end
            elseif drawn.img ~= nil then
                images[1] = car.imgPrefix .. drawn.img
            end
            local box = props.vehicles and props.vehicles[car.imgPrefix] or props
            local missing = isMissing(part)
            parts[#parts + 1] = {
                id = id, images = images,
                condition = missing and 0 or part:getCondition(),
                missing = missing or nil,
                box = box.x and box.y and box.x2 and box.y2
                    and { box.x - x, box.y - y, box.x2 - x, box.y2 - y } or nil,
            }
        end
    end
    return { base = car.imgPrefix .. "base", parts = parts }
end

--- The name as the window's title says it, a burnt car as "Burnt <name>".
local function carName(script)
    local plain = try(script, "getName") or ""
    local name = getText("IGUI_VehicleName" .. (try(script, "getCarModelName") or plain))
    if string.find(plain, "Burnt") then
        local unburnt = string.gsub(plain, "Burnt", "")
        name = getText("IGUI_VehicleNameBurntCar", getTextOrNull("IGUI_VehicleName" .. unburnt) or name)
    end
    return name
end

--- The job the window's bar shows: the action the player is doing, if it has a name.
local function job(player)
    local queue = Util.call(ISTimedActionQueue.getTimedActionQueue, player)
    local action = queue and queue.queue and queue.queue[1]
    if action == nil or action.jobType == nil or action.jobType == "" then return nil end
    return { name = action.jobType, progress = round(math.max(0, math.min(1, try(action, "getJobDelta") or 0)), 2) }
end

function Mechanics.state(player)
    local entry = current(player)
    if entry == nil then
        return true, nil, { gone = true }
    end
    local vehicle = entry.vehicle
    local script = vehicle:getScript()
    local window = standIn(entry, {})
    window:recalculGeneralCondition()
    local hasEngine = vehicle:getPartById("Engine") ~= nil
    return true, nil, {
        name = carName(script),
        type = getText("IGUI_VehicleType_" .. tostring(try(script, "getMechanicType"))),
        condition = window.generalCondition,
        weight = round(try(vehicle, "getMass"), 0),
        power = hasEngine and round((try(vehicle, "getEnginePower") or 0) / 10, 0) or nil,
        categories = categories(vehicle),
        picture = picture(vehicle),
        job = job(player),
        -- How the last job ended ("success", "failure"), and which one it was: a new number flashes.
        result = entry.result,
        results = entry.results,
    }
end

-- A part ----------------------------------------------------------------------------------

--- What the window writes beside the car for the selected part (item, weight, capacity, open, ...).
local function details(entry, part)
    local lines = {}
    local function nothing() end
    local window = standIn(entry, {
        drawText = function(_, text, _x, _y, r, g, b)
            lines[#lines + 1] = { text = tostring(text), tone = tone(r or 1, g or 1, b or 1) }
        end,
        drawTextRight = nothing, drawTextCentre = nothing, drawRect = nothing, drawRectBorder = nothing,
        drawProgressBar = nothing, drawTexture = nothing, drawTextureScaled = nothing,
    })
    local ok, err = pcall(function() window:renderPartDetail(part) end)
    if not ok then print("[ZomboidDS] Mechanics: could not read the details: " .. tostring(err)) end
    return lines
end

function Mechanics.part(player, id)
    local entry = current(player)
    if entry == nil then
        return false, "You're no longer at the vehicle"
    end
    local part = entry.vehicle:getPartById(id)
    if part == nil then
        return false, "No such part"
    end
    local result = { id = id, details = details(entry, part), options = {} }
    local info = tooltipLines(getTextOrNull("IGUI_Vehicle_CondInfo" .. id))
    if #info > 0 then result.info = info end
    local window = standIn(entry, { getAbsoluteX = function() return 0 end, getAbsoluteY = function() return 0 end })
    local ok, reason, menu = B42Menu.openPart(player, window, part, tooltipLines, function()
        return open[player:getPlayerNum()] == entry
    end)
    if ok then
        result.menuId = menu.menuId
        -- Part Info is only a tooltip (the info above), not something to do.
        local partInfo = getText("ContextMenu_PartInfo")
        for _, option in ipairs(menu.options) do
            if option.name ~= partInfo then
                result.options[#result.options + 1] = option
            end
        end
    else
        result.reason = reason
    end
    return true, nil, result
end

Mechanics.commands = {
    mechanics_state = function(player, _args)
        return Mechanics.state(player)
    end,
    --- A part's details and its menu; an option is chosen with menu_select.
    mechanics_part = function(player, args)
        return Mechanics.part(player, tostring(args.part))
    end,
    mechanics_close = function(player, _args)
        closePanel(player:getPlayerNum())
        return true
    end,
}

--- The car the player last had Mechanics open for, until they walk away from it or get in.
local function workedOn(player)
    local entry = last[player:getPlayerNum()]
    if entry == nil then return nil end
    if not isAt(player, entry.vehicle) then
        last[player:getPlayerNum()] = nil
        return nil
    end
    return entry.vehicle
end

--- Opens the panel for `vehicle` again without the walk to the hood, if they closed it during a job on
--- that car that still runs (it could have stayed open all along). False when it doesn't.
local function reopen(player, vehicle, onShow)
    local playerNum = player:getPlayerNum()
    local entry = last[playerNum]
    if workedOn(player) ~= vehicle or open[playerNum] ~= nil then return false end
    local queue = Util.call(ISTimedActionQueue.getTimedActionQueue, player)
    local working = false
    for _, action in ipairs(queue and queue.queue or {}) do
        working = working or (action.vehicle == vehicle and (action.part ~= nil or action.vehiclePart ~= nil))
            and action ~= entry.closing and action.Type ~= "ISCloseVehicleDoor" and action.Type ~= "ISOpenVehicleDoor"
    end
    if not working or windowOf(playerNum) == nil or not onShow(playerNum, { panel = "mechanics" }) then return false end
    if entry.closing ~= nil then
        try(queue, "removeFromQueue", entry.closing) -- still to come, after the job
    end
    openPanel(player, vehicle, entry.hood, true)
    return true
end

--- The game's Mechanics window opens the app's panel instead, while the app is there.
function Mechanics.redirect(onShow)
    B42Menu.mechanics = {
        workedOn = workedOn,
        reopen = function(player, vehicle)
            local ok, reopened = pcall(reopen, player, vehicle, onShow)
            if not ok then print("[ZomboidDS] Mechanics: could not reopen: " .. tostring(reopened)) end
            return ok and reopened
        end,
    }
    if ISOpenMechanicsUIAction == nil or ISOpenMechanicsUIAction.perform == nil or ISOpenMechanicsUIAction.zomboidDSRedirect then
        return
    end
    ISOpenMechanicsUIAction.zomboidDSRedirect = true
    local original = ISOpenMechanicsUIAction.perform
    ISOpenMechanicsUIAction.perform = function(self, ...)
        local ok, handled = pcall(function()
            local playerNum = self.character:getPlayerNum()
            if windowOf(playerNum) == nil or not onShow(playerNum, { panel = "mechanics" }) then
                return false
            end
            openPanel(self.character, self.vehicle, self.usedHood)
            return true
        end)
        if ok and handled then
            -- The action itself still finishes, as the game's perform does after opening its window.
            return ISBaseTimedAction.perform(self)
        end
        if not ok then
            print("[ZomboidDS] Mechanics: " .. tostring(handled))
            pcall(closePanel, self.character:getPlayerNum())
        end
        return original(self, ...)
    end
end

return Mechanics
