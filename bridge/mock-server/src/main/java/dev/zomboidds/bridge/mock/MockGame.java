package dev.zomboidds.bridge.mock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.ToNumberPolicy;
import dev.zomboidds.bridge.Log;
import dev.zomboidds.bridge.port.BridgeContext;
import dev.zomboidds.bridge.protocol.Command;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * A tiny fake game. Like the real one, all state lives on a single "game thread" that ticks at
 * 10 Hz, drains commands and publishes whatever changed. That way the threading model the app sees
 * matches the real bridge.
 */
final class MockGame {

    private static final Gson GSON = new GsonBuilder().setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE).create();

    private final BridgeContext bridge;
    private final ScheduledExecutorService gameThread = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "mock-game");
        t.setDaemon(true);
        return t;
    });

    // State below is only touched on gameThread.
    private final Map<String, Object> inventory;
    private final Map<String, Object> player = fixtureData("player.json");
    private final Map<String, Object> vehicle = fixtureData("vehicle_driving.json");
    private final MockItemMenu menu = new MockItemMenu();
    /** From containers.json; the "inventory" entry's items live in {@link #inventory}. */
    private final List<Map<String, Object>> containers = containersFixture();
    /** Containers that are left behind when you walk away ("w"): not on the player, not the floor. */
    private final List<Map<String, Object>> furniture = new ArrayList<>();
    private boolean driving;
    private long nextItemId = 20000;
    private long tick;
    private boolean inventoryDirty = true;
    private boolean playerDirty = true;
    private boolean containersDirty = true;
    /** The game's speed button, 0 pause ... 4 wait (see PROTOCOL.md "time"). */
    private int speed = 1;
    private boolean timeDirty = true;
    private boolean watchingHere;
    private boolean hereDirty;
    private int lastWalk;
    /** Walk through the kitchen ({@code walk=on}); off for tests, which want a menu that holds still. */
    boolean walking;
    /** The Command deck (deck.json); modes flip when run. */
    private final Map<String, Object> deck = fixtureData("deck.json");
    private boolean deckDirty = true;

    /** The fake Inspect window (tailor_garments.json). */
    private final MockTailoring tailoring = new MockTailoring(fixtureData("tailor_garments.json"));

    /** The fake TVs and radios (console t, r, k, c open one, like the game's Device Options). */
    private final MockDevices devices = new MockDevices();
    private final MockOvens ovens = new MockOvens();
    private final MockCarControls carControls = new MockCarControls();
    @SuppressWarnings("unchecked")
    private final MockMechanics mechanics = new MockMechanics((Map<String, Object>) fixtureData("mechanics_state.json").get("data"));
    private final MockGameWindows windows = new MockGameWindows();
    /** The newspaper or flyer just read ("n", "y"), or null. */
    private Map<String, Object> printOpen;

    MockGame(BridgeContext bridge, String inventoryFixture) {
        menu.onMechanics = () -> openMechanics(true);
        this.bridge = bridge;
        this.inventory = fixtureData(inventoryFixture);
        // The full inventory is a busy character: worn and carried bags besides the school bag.
        if (inventoryFixture.equals("inventory_full.json")) {
            String[][] bags = {
                {"c21", "Fanny Pack (Front)", "Item_FannyPack"}, {"c22", "Fanny Pack (Back)", "Item_FannyPack"},
                {"c23", "Hiking Bag", "Item_BigHikingBag"}, {"c24", "Duffel Bag", "Item_Duffelbag"},
            };
            int at = 2;
            for (String[] b : bags) {
                Map<String, Object> bag = new LinkedHashMap<>();
                bag.put("id", b[0]);
                bag.put("kind", "bag");
                bag.put("name", b[1]);
                bag.put("icon", b[2]);
                bag.put("weight", 0.5);
                bag.put("capacity", 18.0);
                bag.put("items", new ArrayList<>());
                containers.add(at++, bag);
            }
        }
        // Inspect on a garment: the game sends the app to its garment panel. The inventory fixtures'
        // clothes aren't among the tailoring ones, so they all show the Leather Jacket.
        menu.inspect = item -> bridge.state().publish("show", Map.of("panel", "garment", "item", 30003));
    }

    /** The fake crafting window: the list, and each recipe's details by id (see PROTOCOL.md "Crafting"). */
    @SuppressWarnings("unchecked")
    private Map<String, Object> crafting() {
        Map<String, Object> list = (Map<String, Object>) fixtureData("craft_list_result.json").get("data");
        Map<String, Object> byId = new LinkedHashMap<>();
        byId.put("list", list);
        for (Object entry : (List<Object>) list.get("recipes")) {
            Map<String, Object> recipe = (Map<String, Object>) entry;
            boolean can = Boolean.TRUE.equals(recipe.get("canCraft"));
            Map<String, Object> details = new LinkedHashMap<>(recipe);
            details.put("seconds", 4);
            details.put("max", can ? 4 : 0);
            details.put("inputs", List.of(Map.of("name", "T-shirt", "icon", "Item_TshirtGeneric", "need", 1, "have", can ? 4 : 0, "ok", can)));
            details.put("outputs", List.of(Map.of("name", recipe.get("name"), "icon", String.valueOf(recipe.get("icon")), "amount", 1)));
            details.put("skills", List.of());
            if ("Base.LogSled".equals(recipe.get("id"))) {
                // All there, but no table or counter next to you.
                details.put("inputs", List.of(Map.of("name", "Log", "icon", "Item_Log", "need", 2, "have", 3, "ok", true)));
                details.put("blockers", List.of("surface"));
            }
            byId.put((String) recipe.get("id"), details);
        }
        Map<String, Object> axe = (Map<String, Object>) fixtureData("craft_recipe_result.json").get("data");
        byId.put((String) axe.get("id"), axe);
        return byId;
    }

    /** The fake build window: the list, and each recipe's details by id (see PROTOCOL.md "Building"). */
    @SuppressWarnings("unchecked")
    private Map<String, Object> building() {
        Map<String, Object> list = (Map<String, Object>) fixtureData("build_list_result.json").get("data");
        Map<String, Object> byId = new LinkedHashMap<>();
        byId.put("list", list);
        for (Object entry : (List<Object>) list.get("recipes")) {
            Map<String, Object> recipe = (Map<String, Object>) entry;
            boolean can = Boolean.TRUE.equals(recipe.get("canBuild"));
            Map<String, Object> details = new LinkedHashMap<>(recipe);
            details.put("seconds", 5);
            details.put("inputs", List.of(
                    Map.of("name", "Hammer", "icon", "Item_Hammer", "need", 1, "have", 1, "ok", true, "keep", true, "others", 4),
                    Map.of("name", "Plank", "icon", "Item_Plank", "need", 4, "have", can ? 38 : 2, "ok", can),
                    Map.of("name", "Nails", "icon", "Item_Nails", "need", 4, "have", 212, "ok", true)));
            Object skill = recipe.get("skill");
            if (skill instanceof Map<?, ?> need) {
                details.put("skills", List.of(Map.of("name", need.get("name"), "level", need.get("level"), "have", can ? need.get("level") : 3)));
            } else {
                details.put("skills", List.of());
            }
            byId.put((String) recipe.get("id"), details);
        }
        Map<String, Object> door = (Map<String, Object>) fixtureData("build_recipe_result.json").get("data");
        byId.put((String) door.get("id"), door);
        return byId;
    }

    void start() {
        gameThread.execute(() -> {
            bridge.state().publish("session", fixtureData("session.json"));
            bridge.state().publish("health", fixtureData("health.json"));
            bridge.state().publish("moodles", fixtureData("moodles.json"));
            bridge.state().publish("character", fixtureData("character.json"));
            bridge.state().publish("skills", fixtureData("skills.json"));
            bridge.state().publish("temperature", fixtureData("temperature.json"));
        });
        gameThread.scheduleAtFixedRate(this::tick, 0, 100, TimeUnit.MILLISECONDS);
    }

    /** Blocks, reading keyboard commands that change the fake game. */
    void runConsole() throws IOException, InterruptedException {
        printHelp();
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            String cmd = line.trim().toLowerCase();
            switch (cmd) {
                case "v" -> gameThread.execute(() -> { driving = !driving; Log.info("driving: " + driving); });
                case "d" -> gameThread.execute(() -> adjustHealth(-15));
                case "h" -> gameThread.execute(() -> adjustHealth(+15));
                case "i" -> gameThread.execute(this::addRandomItem);
                case "w" -> gameThread.execute(this::walk);
                case "t", "r", "k", "c" -> {
                    String key = cmd;
                    gameThread.execute(() -> {
                        if (devices.open(key)) bridge.state().publish("show", Map.of("panel", "device"));
                    });
                }
                case "o", "m" -> {
                    String key = cmd;
                    gameThread.execute(() -> {
                        if (ovens.open(key)) bridge.state().publish("show", Map.of("panel", "oven"));
                    });
                }
                case "j", "l" -> {
                    String kind = cmd.equals("j") ? "climate" : "lightbar";
                    gameThread.execute(() -> {
                        driving = true;
                        carControls.open(kind);
                        bridge.state().publish("show", Map.of("panel", "car_controls"));
                    });
                }
                case "e", "b" -> {
                    boolean picture = cmd.equals("e");
                    gameThread.execute(() -> openMechanics(picture));
                }
                case "a" -> gameThread.execute(() -> {
                    walking = false;
                    menu.walkStep = 0;
                    hereDirty = true;
                });
                case "s", "x" -> {
                    String key = cmd;
                    gameThread.execute(() -> bridge.state().publish("show", Map.of("panel", "question", "id", windows.ask(key))));
                }
                case "g", "p", "f" -> {
                    String key = cmd;
                    gameThread.execute(() -> {
                        if (windows.openInfo(key)) bridge.state().publish("show", Map.of("panel", "info"));
                    });
                }
                case "n", "y" -> {
                    String key = cmd;
                    gameThread.execute(() -> {
                        printOpen = (Map<String, Object>) ((Map<String, Object>) resourceJson("print_pages.json")).get(key);
                        bridge.state().publish("show", Map.of("panel", "print"));
                    });
                }
                case "q" -> { return; }
                case "" -> { }
                default -> printHelp();
            }
        }
        // No console (e.g. started from an IDE without stdin): keep serving until killed.
        Thread.currentThread().join();
    }

    private void openMechanics(boolean picture) {
        mechanics.open(picture);
        bridge.state().publish("show", Map.of("panel", "mechanics"));
    }

    private static void printHelp() {
        System.out.println("""
                Mock game running. Commands:
                  v  enter/leave vehicle     d  take damage     h  heal
                  i  add an item             w  walk away from / back to the furniture
                  t  TV's Device Options     r  radio     k  walkie-talkie     c  CD player
                  o  oven's Settings         m  microwave's Settings
                  e  Vehicle Mechanics       b  the same, a car without a picture
                  a  stand at a car (Here)
                  j  AC/Heater (each time another state)     l  lightbar
                  s  sleep question          x  delete question
                  g  generator info          p  plant info     f  campfire info
                  n  newspaper read          y  flyer read
                  q  quit""");
    }

    // --- game thread ---

    private void tick() {
        try {
            tick++;
            for (Command command : bridge.commands().drain(8)) {
                execute(command);
            }
            if (inventoryDirty) {
                // Publish copies: the sender thread serializes them while we keep mutating.
                bridge.state().publish("inventory", withActions(deepCopy(inventory)));
                inventoryDirty = false;
            }
            if (containersDirty) {
                bridge.state().publish("containers", Map.of("containers", containerSnapshot()));
                containersDirty = false;
            }
            // Walk on through the kitchen every few seconds, so "Here" changes as in the game.
            int walk = (int) (System.currentTimeMillis() / 4000);
            if (walking && watchingHere && walk != lastWalk) {
                lastWalk = walk;
                menu.walkStep++;
                hereDirty = true;
            }
            if (hereDirty) {
                Map<String, Object> here = new LinkedHashMap<>();
                here.put("watching", watchingHere);
                if (watchingHere) {
                    here.putAll(menu.openWorld());
                }
                bridge.state().publish("here", here);
                hereDirty = false;
            }
            if (deckDirty) {
                bridge.state().publish("deck", deepCopy(deck));
                deckDirty = false;
            }
            if (timeDirty) {
                bridge.state().publish("time", Map.of("speed", speed, "canChange", true));
                timeDirty = false;
            }
            if (playerDirty) {
                bridge.state().publish("player", deepCopy(player));
                playerDirty = false;
            }
            publishVehicle();
        } catch (RuntimeException e) {
            Log.error("mock tick failed", e);
        }
    }

    private void publishVehicle() {
        if (driving) {
            double speed = 45 + 35 * Math.sin(tick / 25.0);
            vehicle.put("speedKmh", Math.round(speed * 10) / 10.0);
            vehicle.put("fuel", Math.max(0, 0.8 - tick / 20000.0));
            bridge.state().publish("vehicle", new LinkedHashMap<>(vehicle));
        } else if (tick % 10 == 0) {
            bridge.state().publish("vehicle", Map.of("inVehicle", false));
        }
    }

    private void execute(Command command) {
        Object[] data = new Object[1];
        String error = switch (command.name()) {
            case "equip" -> equip(command);
            case "wear" -> setEquipped(command, "worn");
            case "unequip" -> setEquipped(command, null);
            case "drop" -> drop(command);
            case "item_menu" -> {
                // Like the adapter: items you carry and items in containers within reach; several
                // picked together (`itemIds`) get the first one's menu, acting on all of them.
                List<?> ids = command.args().get("itemIds") instanceof List<?> list ? list : List.of(command.args().getOrDefault("itemId", ""));
                List<Map<String, Object>> picked = new ArrayList<>();
                for (Object id : ids) {
                    Map<String, Object> item = id instanceof Number n ? findAnywhere(n.longValue()) : null;
                    if (item == null) {
                        break;
                    }
                    picked.add(item);
                }
                if (picked.isEmpty() || picked.size() < ids.size()) {
                    yield "item not found";
                }
                data[0] = menu.open(picked.get(0), () -> {
                    items().removeAll(picked);
                    containers.forEach(c -> itemsOf(c).removeAll(picked));
                    inventoryDirty = true;
                    containersDirty = true;
                });
                yield null;
            }
            case "watch_here" -> {
                watchingHere = !Boolean.FALSE.equals(command.args().get("on"));
                hereDirty = true;
                yield null;
            }
            case "health_menu" -> {
                if (speed == 0) {
                    yield "The game is paused"; // like the game: no treatment menu while paused
                }
                data[0] = menu.openHealth();
                yield null;
            }
            case "style_menu" -> {
                if (speed == 0) {
                    yield "The game is paused";
                }
                data[0] = menu.openStyle("beard".equals(command.args().get("kind")));
                yield null;
            }
            case "world_menu" -> {
                data[0] = menu.openWorld();
                yield null;
            }
            case "menu_select" -> {
                String failed = menu.select(command.args().get("menuId"), command.args().get("optionId"));
                hereDirty = true; // like the adapter: what's here may have changed
                yield failed;
            }
            case "transfer" -> transfer(command);
            case "select_container" -> {
                Map<String, Object> target = reachableContainer(command.args().get("id"));
                if (target == null || Boolean.TRUE.equals(target.get("locked"))) {
                    yield "That container is out of reach";
                }
                containers.forEach(c -> c.remove("selected"));
                target.put("selected", true);
                containersDirty = true;
                yield null;
            }
            case "craft_list" -> {
                data[0] = crafting().get("list");
                yield null;
            }
            case "craft_recipe" -> {
                Object details = crafting().get(String.valueOf(command.args().get("recipe")));
                if (details == null) {
                    yield "That recipe isn't available";
                }
                data[0] = details;
                yield null;
            }
            case "craft" -> {
                Object details = crafting().get(String.valueOf(command.args().get("recipe")));
                if (!(details instanceof Map<?, ?> recipe) || !Boolean.TRUE.equals(recipe.get("canCraft"))) {
                    yield "You can't make that right now";
                }
                yield null;
            }
            case "build_list" -> {
                data[0] = building().get("list");
                yield null;
            }
            case "build_recipe" -> {
                Object details = building().get(String.valueOf(command.args().get("recipe")));
                if (details == null) {
                    yield "That recipe isn't available";
                }
                data[0] = details;
                yield null;
            }
            case "build_place" -> {
                Object details = building().get(String.valueOf(command.args().get("recipe")));
                if (!(details instanceof Map<?, ?> recipe)) {
                    yield "That recipe isn't available";
                }
                // Like the game: the cursor comes up, blocked when something is short.
                Map<String, Object> placing = new LinkedHashMap<>();
                placing.put("id", recipe.get("id"));
                placing.put("name", recipe.get("name"));
                placing.put("icon", recipe.get("icon"));
                if (!Boolean.TRUE.equals(recipe.get("canBuild"))) {
                    placing.put("blocked", true);
                    placing.put("missing", List.of("Plank"));
                }
                bridge.state().publish("building", Map.of("placing", placing));
                yield null;
            }
            case "tailor_list" -> {
                data[0] = tailoring.list();
                yield null;
            }
            case "tailor_garment" -> {
                Object id = command.args().get("itemId");
                Map<String, Object> garment = id instanceof Number n ? tailoring.garment(n.longValue()) : null;
                if (garment == null) {
                    yield "That's not something you can inspect";
                }
                data[0] = garment;
                yield null;
            }
            case "tailor_menu" -> {
                Object id = command.args().get("itemId");
                Object result = id instanceof Number n ? tailoring.menu(n.longValue(), String.valueOf(command.args().get("part")), menu) : "item not found";
                if (result instanceof String refused) {
                    yield refused;
                }
                data[0] = result;
                yield null;
            }
            case "device_state" -> {
                Map<String, Object> state = devices.state();
                if (state == null) {
                    yield "No device open";
                }
                data[0] = state;
                yield null;
            }
            case "device_control" -> devices.control(command.args());
            case "device_close" -> {
                devices.close();
                yield null;
            }
            case "print_state" -> {
                if (printOpen == null) {
                    yield "Nothing to read open";
                }
                data[0] = printOpen;
                yield null;
            }
            case "print_map" -> printOpen == null || !(printOpen.get("places") instanceof Number n) || n.intValue() < 1
                    ? "No place on this one" : null;
            case "print_close" -> {
                printOpen = null;
                yield null;
            }
            case "question_state" -> {
                data[0] = windows.question(command.args().get("id"));
                yield null;
            }
            case "question_answer" -> windows.answer(command.args());
            case "info_state" -> {
                data[0] = windows.info();
                yield null;
            }
            case "info_close" -> {
                windows.closeInfo();
                yield null;
            }
            case "exercise_state" -> {
                data[0] = windows.exercise();
                yield null;
            }
            case "exercise_start" -> windows.startExercise(command.args());
            case "exercise_stop" -> {
                windows.stopExercise();
                yield null;
            }
            case "oven_state" -> {
                Map<String, Object> state = ovens.state();
                if (state == null) {
                    yield "No oven open";
                }
                data[0] = state;
                yield null;
            }
            case "oven_control" -> ovens.control(command.args());
            case "oven_close" -> {
                ovens.close();
                yield null;
            }
            case "car_controls_state" -> {
                if (!driving) carControls.close();
                data[0] = carControls.state();
                yield null;
            }
            case "car_controls_set" -> carControls.set(command.args());
            case "car_controls_close" -> {
                carControls.close();
                yield null;
            }
            case "mechanics_state" -> {
                if (driving) mechanics.close(); // as the adapter: the app shows the dashboard
                Map<String, Object> state = mechanics.state();
                data[0] = state == null ? Map.of("gone", true) : state;
                yield null;
            }
            case "mechanics_part" -> {
                Map<String, Object> part = mechanics.part(String.valueOf(command.args().get("part")), speed == 0, menu);
                data[0] = part;
                yield part == null ? "No such part" : null;
            }
            case "mechanics_close" -> {
                mechanics.close();
                yield null;
            }
            case "build_stop" -> {
                bridge.state().publish("building", List.of()); // an empty Lua table
                yield null;
            }
            case "set_speed" -> {
                Object value = command.args().get("speed");
                if (!(value instanceof Number n) || n.intValue() < 0 || n.intValue() > 4) {
                    yield "unknown speed " + value;
                }
                speed = n.intValue();
                timeDirty = true;
                yield null;
            }
            case "deck_run" -> runDeckCommand(String.valueOf(command.args().get("id")), command.args());
            case "transfer_all" -> transferAll(command);
            default -> "unknown command '" + command.name() + "'";
        };
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", command.id());
        result.put("ok", error == null);
        result.put("error", error);
        if (data[0] != null) {
            result.put("data", data[0]);
        }
        bridge.state().publish("command_result", result);
        Log.info("command " + command.name() + " " + command.args() + " -> " + (error == null ? "ok" : error));
    }

    /** Like the game's key bindings: modes switch on and off, the rest just "happens" (logged). */
    @SuppressWarnings("unchecked")
    private String runDeckCommand(String id, Map<String, Object> args) {
        if (id.equals("drop_held")) {
            for (Object entry : (List<Object>) deck.get("commands")) {
                Map<String, Object> c = (Map<String, Object>) entry;
                if (!"drop_held".equals(c.get("id"))) continue;
                // Dropping remembers a bag on the floor; picking it up again forgets it.
                if (c.remove("pickUp") == null) {
                    c.put("pickUp", new java.util.ArrayList<>(List.of(Map.of("name", "Duffel Bag", "icon", "Item_Duffelbag"))));
                }
                deckDirty = true;
            }
            return null;
        }
        if (id.equals("emotes")) {
            for (Object group : (List<Object>) deck.get("emotes")) {
                for (Object emote : (List<Object>) ((Map<String, Object>) group).get("emotes")) {
                    if (((Map<String, Object>) emote).get("id").equals(args.get("emote"))) return null;
                }
            }
            return "That changed in the game; try again";
        }
        if (id.equals("weapons") && args.get("putAway") instanceof String hand) {
            Map<String, Object> hands = (Map<String, Object>) deck.get("hands");
            if (hands.remove(hand) == null) {
                return "That changed in the game; try again";
            }
            hands.remove("bothHands");
            deckDirty = true;
            return null;
        }
        if (id.equals("weapons")) {
            int slot = args.get("slot") instanceof Number n ? n.intValue() : -1;
            Map<String, Object> target = null;
            for (Object entry : (List<Object>) deck.get("hotbar")) {
                Map<String, Object> s = (Map<String, Object>) entry;
                if (s.get("slot") instanceof Number n && n.intValue() == slot) target = s;
            }
            if (target == null || target.get("item") == null) {
                return "That changed in the game; try again";
            }
            boolean wasInHand = Boolean.TRUE.equals(target.get("inHand"));
            for (Object entry : (List<Object>) deck.get("hotbar")) {
                ((Map<String, Object>) entry).put("inHand", false);
            }
            target.put("inHand", !wasInHand); // drawing the one in hand puts it away
            deckDirty = true;
            return null;
        }
        if (id.equals("alarm")) {
            Object hour = args.get("hour"), minute = args.get("minute");
            if (!(hour instanceof Number h) || !(minute instanceof Number mi) || h.intValue() > 23 || mi.intValue() > 59) {
                return "That changed in the game; try again";
            }
            Map<String, Object> alarm = (Map<String, Object>) deck.get("alarmClock");
            alarm.put("hour", h.intValue());
            alarm.put("minute", mi.intValue());
            alarm.put("on", !Boolean.FALSE.equals(args.get("on")));
            ((Map<String, Object>) deck.get("clock")).put("alarm", String.format("%02d:%02d", h.intValue(), mi.intValue()));
            deckDirty = true;
            return null;
        }
        for (Object entry : (List<Object>) deck.get("commands")) {
            Map<String, Object> deckCommand = (Map<String, Object>) entry;
            if (!id.equals(deckCommand.get("id"))) {
                continue;
            }
            if (!Boolean.TRUE.equals(deckCommand.get("available"))) {
                return "Can't do that right now";
            }
            if (deckCommand.get("on") instanceof Boolean on) {
                deckCommand.put("on", !on);
                deckDirty = true;
            }
            return null;
        }
        return "unknown deck command '" + id + "'";
    }

    private String equip(Command command) {
        String slot = String.valueOf(command.args().getOrDefault("slot", "primary"));
        if (!List.of("primary", "secondary", "both").contains(slot)) {
            return "bad slot '" + slot + "'";
        }
        // Whatever held the requested hand(s) is unequipped first.
        for (Map<String, Object> other : items()) {
            Object held = other.get("equipped");
            boolean inHands = held != null && !"worn".equals(held);
            if (inHands && ("both".equals(slot) || "both".equals(held) || slot.equals(held))) {
                other.remove("equipped");
            }
        }
        return setEquipped(command, slot);
    }

    private String setEquipped(Command command, String slot) {
        Map<String, Object> item = find(command);
        if (item == null) {
            return "item not found";
        }
        if (slot == null) {
            item.remove("equipped");
        } else {
            item.put("equipped", slot);
        }
        inventoryDirty = true;
        return null;
    }

    private String drop(Command command) {
        Map<String, Object> item = find(command);
        if (item == null) {
            return "item not found";
        }
        item.remove("equipped");
        moveItem(item, containerOfKind("floor"));
        return null;
    }

    // --- containers (like the B42 adapter: see PROTOCOL.md "containers" and "transfer") ---

    private String transfer(Command command) {
        Map<String, Object> destination = reachableContainer(command.args().get("to"));
        if (destination == null) {
            return "That container is out of reach";
        }
        if (Boolean.TRUE.equals(destination.get("locked"))) {
            return "That container is locked";
        }
        Object id = command.args().get("itemId");
        Map<String, Object> item = id instanceof Number n ? findAnywhere(n.longValue()) : null;
        if (item == null) {
            return "item not found";
        }
        if (itemsOf(destination).contains(item)) {
            return "It's already there";
        }
        item.remove("equipped");
        moveItem(item, destination);
        return null;
    }

    private String transferAll(Command command) {
        Map<String, Object> from = reachableContainer(command.args().get("from"));
        Map<String, Object> to = reachableContainer(command.args().get("to"));
        if (from == null || Boolean.TRUE.equals(from.get("locked"))) {
            return "That container is out of reach";
        }
        if (to == null) {
            return "That container is out of reach";
        }
        if (Boolean.TRUE.equals(to.get("locked"))) {
            return "That container is locked";
        }
        // Like the game's Transfer All: equipped items stay on you.
        List<Map<String, Object>> moving = itemsOf(from).stream().filter(item -> item.get("equipped") == null).toList();
        if (moving.isEmpty()) {
            return "Nothing to move";
        }
        moving.forEach(item -> moveItem(item, to));
        return null;
    }

    private void moveItem(Map<String, Object> item, Map<String, Object> destination) {
        items().remove(item);
        containers.forEach(c -> itemsOf(c).remove(item));
        itemsOf(destination).add(item);
        inventoryDirty = true;
        containersDirty = true;
    }

    private Map<String, Object> findAnywhere(long id) {
        for (Map<String, Object> container : containers) {
            if (Boolean.TRUE.equals(container.get("locked"))) {
                continue;
            }
            for (Map<String, Object> item : itemsOf(container)) {
                if (((Number) item.get("id")).longValue() == id) {
                    return item;
                }
            }
        }
        return null;
    }

    private Map<String, Object> reachableContainer(Object id) {
        return containers.stream().filter(c -> c.get("id").equals(id)).findFirst().orElse(null);
    }

    private Map<String, Object> containerOfKind(String kind) {
        return containers.stream().filter(c -> kind.equals(c.get("kind"))).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> itemsOf(Map<String, Object> container) {
        if ("inventory".equals(container.get("kind"))) {
            return items();
        }
        return (List<Map<String, Object>>) container.computeIfAbsent("items", k -> new ArrayList<>());
    }

    /** Leaves the furniture behind, or comes back to it. */
    private void walk() {
        if (furniture.isEmpty()) {
            containers.stream().filter(c -> "nearby".equals(c.get("kind"))).forEach(furniture::add);
            containers.removeAll(furniture);
            Log.info("walked away from " + furniture.stream().map(c -> c.get("name")).toList());
        } else {
            containers.addAll(containers.size() - 1, furniture); // back in front of the floor
            furniture.clear();
            Log.info("back at the furniture");
        }
        containersDirty = true;
    }

    /** The containers message: weights from the items, no item list for the inventory or locked ones. */
    private List<Map<String, Object>> containerSnapshot() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> container : containers) {
            Map<String, Object> entry = deepCopy(container);
            if (Boolean.TRUE.equals(container.get("locked"))) {
                list.add(entry); // as in the fixture: can't be looked into, weight as the game reports it
                continue;
            }
            double weight = itemsOf(container).stream().mapToDouble(i -> ((Number) i.getOrDefault("weight", 0)).doubleValue()).sum();
            entry.put("weight", Math.round(weight * 100) / 100.0);
            if ("inventory".equals(container.get("kind"))) {
                entry.remove("items");
            } else {
                entry.put("items", itemsOf(container).stream().map(item -> {
                    Map<String, Object> copy = deepCopy(item);
                    copy.put("actions", List.of()); // like the adapter: quick actions only in the inventory
                    return copy;
                }).toList());
            }
            list.add(entry);
        }
        return list;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> containersFixture() {
        List<Map<String, Object>> containers = new ArrayList<>((List<Map<String, Object>>) fixtureData("containers.json").get("containers"));
        // An empty microwave beside the oven (MockOvens' "m"): a microwave is a container in the game too.
        Map<String, Object> microwave = new LinkedHashMap<>();
        microwave.put("id", "c7");
        microwave.put("kind", "nearby");
        microwave.put("name", "Microwave");
        microwave.put("icon", "Container_Microwave");
        microwave.put("weight", 0.0);
        microwave.put("capacity", 10.0);
        microwave.put("items", new ArrayList<>());
        containers.add(microwave);
        return containers;
    }

    private void adjustHealth(double delta) {
        double health = ((Number) player.get("health")).doubleValue();
        player.put("health", Math.max(0, Math.min(100, health + delta)));
        player.put("bleeding", delta < 0);
        playerDirty = true;
    }

    private void addRandomItem() {
        String[][] pool = {
                {"Base.Hammer", "Hammer", "Weapon", "Item_Hammer"},
                {"Base.Pills", "Painkillers", "FirstAid", "Item_Pills"},
                {"Base.Crisps", "Chips", "Food", "Item_Crisps"},
        };
        String[] pick = pool[(int) (nextItemId % pool.length)];
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", nextItemId++);
        item.put("type", pick[0]);
        item.put("name", pick[1]);
        item.put("category", pick[2]);
        item.put("icon", pick[3]);
        item.put("weight", 0.5);
        items().add(item);
        inventoryDirty = true;
    }

    private Map<String, Object> find(Command command) {
        Object id = command.args().get("itemId");
        if (!(id instanceof Number n)) {
            return null;
        }
        return items().stream()
                .filter(item -> Objects.equals(((Number) item.get("id")).longValue(), n.longValue()))
                .findFirst().orElse(null);
    }

    /** Mirrors the B42 adapter's rules closely enough for app development (see PROTOCOL.md). */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> withActions(Map<String, Object> inventory) {
        for (Map<String, Object> item : (List<Map<String, Object>>) inventory.get("items")) {
            List<String> actions = new ArrayList<>();
            if (item.get("equipped") != null) {
                actions.add("unequip");
            } else if ("Clothing".equals(item.get("category"))) {
                actions.add("wear");
            } else {
                actions.add("equip.primary");
                actions.add("equip.secondary");
            }
            actions.add("drop");
            item.put("actions", actions);
        }
        return inventory;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> items() {
        return (List<Map<String, Object>>) inventory.get("items");
    }

    /** Reads the {@code data} of a fixture envelope as mutable maps and lists. */
    @SuppressWarnings("unchecked")
    /** A JSON file from the mock's resources, as it is. */
    private static Object resourceJson(String name) {
        try (InputStream in = MockGame.class.getResourceAsStream("/" + name)) {
            return GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Object.class);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Object> fixtureData(String name) {
        try (InputStream in = MockGame.class.getResourceAsStream("/" + name)) {
            if (in == null) {
                throw new IllegalStateException("fixture " + name + " missing from classpath");
            }
            Map<String, Object> envelope = GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Map.class);
            return deepCopy((Map<String, Object>) envelope.get("data"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepCopy(Map<String, Object> map) {
        Map<String, Object> copy = new LinkedHashMap<>();
        map.forEach((k, v) -> copy.put(k, v instanceof Map ? deepCopy((Map<String, Object>) v)
                : v instanceof List<?> list ? new ArrayList<>(list.stream()
                        .map(e -> e instanceof Map ? deepCopy((Map<String, Object>) e) : e).toList())
                : v));
        return copy;
    }
}
