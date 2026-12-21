package dev.zomboidds.bridge.mock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A fake car for the Mechanics panel (see PROTOCOL.md {@code mechanics_state}): the fixture's worn
 * Chevalier Nyala, whose rear right tire and brake are missing. Any part comes off, tires and brakes
 * go back on (every other install fails, to show Failure), and one car has no picture, like one from
 * a mod. Jobs take three seconds.
 */
final class MockMechanics {
    private static final long JOB_MS = 3000;

    private record Job(String name, long startedMs, Runnable done) {
    }

    private final Map<String, Object> car;
    private final List<Map<String, Object>> parts = new ArrayList<>();
    private final List<Map<String, Object>> pictureParts;
    private boolean open;
    private boolean pictured;
    private Job job;
    private int installs;
    private int results;
    private String result;

    MockMechanics(Map<String, Object> car) {
        this.car = car;
        for (Map<String, Object> category : maps(car.get("categories"))) {
            parts.addAll(maps(category.get("parts")));
        }
        this.pictureParts = maps(maps(List.of(car.get("picture"))).get(0).get("parts"));
    }

    void open(boolean withPicture) {
        open = true;
        pictured = withPicture;
    }

    void close() {
        open = false;
    }

    /** The {@code mechanics_state} data, or null with no car open. */
    Map<String, Object> state() {
        if (!open) return null;
        finish();
        Map<String, Object> state = new LinkedHashMap<>(car);
        if (!pictured) {
            state.remove("picture");
            state.put("name", "Modded RV");
        }
        double sum = parts.stream().mapToDouble(p -> ((Number) p.get("condition")).doubleValue()).sum();
        state.put("condition", Math.round(sum / parts.size() * 100) / 100.0);
        if (job != null) {
            state.put("job", Map.of("name", job.name(), "progress", Math.min(1.0, (System.currentTimeMillis() - job.startedMs()) / (double) JOB_MS)));
        }
        if (result != null) state.put("result", result);
        state.put("results", results);
        return state;
    }

    /** The {@code mechanics_part} data, or null for a part it doesn't have. */
    Map<String, Object> part(String id, boolean paused, MockItemMenu menu) {
        finish();
        Map<String, Object> part = parts.stream().filter(p -> id.equals(p.get("id"))).findFirst().orElse(null);
        if (!open || part == null) return null;
        boolean missing = Boolean.TRUE.equals(part.get("missing"));
        String name = (String) part.get("name");
        String kind = id.startsWith("Tire") ? "Tire" : id.startsWith("Brake") ? "Brake" : null;
        String item = kind != null ? kind + " - Regular" : name;

        List<Object> details = new ArrayList<>();
        details.add(line("Item: " + (missing ? "Missing" : item), missing ? 0.0 : null));
        if (!missing) {
            details.add(line("Weight: 15", null));
            if ("Tire".equals(kind)) {
                details.add(line("Tire Pressure: 12 / 35", 1.0));
                details.add(line("Wheel Friction: 1.4", null));
            } else if ("Brake".equals(kind)) {
                details.add(line("Total Braking Force: 48", null));
            } else if (part.get("left") != null) {
                details.add(line("Remaining: " + ((Number) part.get("left")).intValue() + "%", 1.0));
            } else if (id.startsWith("Door")) {
                details.add(line("Open: No", null));
                details.add(line("Locked: Yes", null));
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("details", details);
        if ("Tire".equals(kind)) {
            data.put("info", List.of(line("Low condition tires have less friction on the road.", null),
                    line("A critical lack of condition or pressure can also make the tire burst.", null)));
        }
        data.put("options", List.of());
        if (paused) {
            data.put("reason", "The game is paused");
            return data;
        }

        List<Object> options = new ArrayList<>();
        Map<String, Supplier<String>> actions = new LinkedHashMap<>();
        if (missing) {
            List<Object> need = List.of(line(item + " 1/1", 1.0), line("Jack 1/1", 1.0), line("Lug Wrench 1/1", 1.0),
                    line("Recipe: Basic Mechanics", 1.0), line("Recommended skill: Mechanics 2/3", 0.5),
                    line("Chance of success: 65%", 0.65), line("Chance of damage: 35%", 0.0));
            List<Object> have = new ArrayList<>();
            int i = 0;
            for (int condition : new int[]{62, 35}) {
                String choice = "1.1." + (++i);
                Map<String, Object> option = option(choice, item + " (" + condition + "%)", true, need);
                option.put("icon", part.get("icon"));
                have.add(option);
                actions.put(choice, () -> start("Installing " + name, () -> install(part, condition)));
            }
            Map<String, Object> regular = option("1.1", item, true, null);
            regular.put("children", have);
            List<Object> kinds = new ArrayList<>(List.of(regular));
            for (String other : new String[]{"Old", "Performance"}) {
                List<Object> lacking = new ArrayList<>(need);
                lacking.set(0, line(kind + " - " + other + " 0/1", 0.0));
                Map<String, Object> option = option("1." + (kinds.size() + 1), kind + " - " + other, false, lacking);
                option.put("icon", part.get("icon"));
                kinds.add(option);
            }
            Map<String, Object> install = option("1", "Install", true, null);
            install.put("children", kinds);
            options.add(install);
        } else if ("Engine".equals(id)) {
            options.add(option("1", "Take Engine Parts", false, List.of(line("Mechanics 2/4", 0.0), line("Wrench 1/1", 1.0),
                    line("This will set engine condition to 0.", 0.0))));
            options.add(option("2", "Repair Engine", false, List.of(line("Mechanics 2/4", 0.0), line("Wrench 1/1", 1.0),
                    line("Spare Engine Parts 0/1", 0.0))));
        } else {
            if ("EngineDoor".equals(id)) {
                List<Object> fixes = List.of(
                        option("1.1", "1 Metal Sheet", true, List.of(line("Potential Repair: 40%", 0.4), line("Chance of success: 81%", 0.81),
                                line("Blowtorch 3/3", 1.0), line("Metal Sheet 2/1", 1.0))),
                        option("1.2", "2 Small Metal Sheet", false, List.of(line("Potential Repair: 25%", 0.25), line("Chance of success: 76%", 0.76),
                                line("Blowtorch 3/3", 1.0), line("Small Metal Sheet 0/2", 0.0))));
                Map<String, Object> repair = option("1", "Repair", true, null);
                repair.put("children", fixes);
                options.add(repair);
                actions.put("1.1", () -> start("Repairing " + name, () -> condition(part, 80, false)));
            }
            options.add(option("2", "Uninstall", true, kind == null ? List.of(line("Screwdriver 1/1", 1.0))
                    : List.of(line("Jack 1/1", 1.0), line("Lug Wrench 1/1", 1.0), line("Recommended skill: Mechanics 2/1", 1.0))));
            actions.put("2", () -> start("Uninstalling " + name, () -> {
                condition(part, 0, true);
                done(true);
            }));
            if ("Tire".equals(kind)) {
                options.add(option("3", "Inflate Tire", false, List.of(line("Tire Pump 0/1", 0.0))));
                options.add(option("4", "Deflate Tire", true, null));
                actions.put("4", () -> start("Deflating Tire", () -> { }));
            }
        }
        data.putAll(menu.register(options, actions));
        return data;
    }

    private String start(String name, Runnable done) {
        finish();
        if (job != null) return "Already working"; // the game would queue it; one at a time is enough here
        job = new Job(name, System.currentTimeMillis(), done);
        return null;
    }

    private void finish() {
        if (job == null || System.currentTimeMillis() - job.startedMs() < JOB_MS) return;
        Job finished = job;
        job = null;
        finished.done().run();
    }

    private void install(Map<String, Object> part, int condition) {
        boolean works = ++installs % 2 == 0;
        if (works) condition(part, condition, false);
        done(works);
    }

    private void done(boolean success) {
        result = success ? "success" : "failure";
        results++;
    }

    /** In the list and in the picture. */
    private void condition(Map<String, Object> part, int condition, boolean missing) {
        List<Map<String, Object>> both = new ArrayList<>(List.of(part));
        pictureParts.stream().filter(p -> part.get("id").equals(p.get("id"))).forEach(both::add);
        for (Map<String, Object> p : both) {
            p.put("condition", condition);
            if (missing) p.put("missing", true);
            else p.remove("missing");
        }
    }

    private static Map<String, Object> line(String text, Double tone) {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("text", text);
        if (tone != null) line.put("tone", tone);
        return line;
    }

    private static Map<String, Object> option(String id, String name, boolean enabled, List<Object> lines) {
        Map<String, Object> option = MockItemMenu.option(id, name, enabled, null, null);
        if (lines != null) option.put("lines", lines);
        return option;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> maps(Object list) {
        return (List<Map<String, Object>>) list;
    }
}
