package dev.zomboidds.bridge.mock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fake AC/Heater and lightbar windows (see PROTOCOL.md {@code car_controls_state}), with 42.21's
 * knob marks. Each time the AC is opened it's in the next state: engine on, a window open, no key.
 */
final class MockCarControls {
    private static final int[][] TEMPERATURES = {{0, 0}, {30, 8}, {60, 15}, {90, 25}, {270, -25}, {300, -15}, {330, -8}};
    private static final int[][] LIGHTS = {{30, 2}, {90, 3}, {270, 0}, {330, 1}};

    private String open;
    private boolean on;
    private int temperature = 15;
    private int opened;
    private int siren;
    private int lights;

    void open(String kind) {
        open = kind;
        if (kind.equals("climate")) opened++;
    }

    void close() {
        open = null;
    }

    private static List<Object> marks(int[][] marks) {
        List<Object> list = new ArrayList<>();
        for (int[] mark : marks) list.add(Map.of("angle", mark[0], "value", mark[1]));
        return list;
    }

    private boolean powered() {
        return opened % 3 != 0;
    }

    Map<String, Object> state() {
        if (open == null) return Map.of("gone", true);
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("kind", open);
        if (open.equals("climate")) {
            state.put("on", on);
            state.put("powered", powered());
            state.put("temperature", temperature);
            state.put("icon", temperature < 0 ? "vehicle_temperatureCOLD" : "vehicle_temperatureHOT");
            state.put("knob", "KnobDial");
            state.put("dial", Map.of("art", "KnobBG_AC", "marks", marks(TEMPERATURES)));
            if (!powered()) state.put("info", "Start the vehicle or put keys in ignition to start heater.");
            if (opened % 3 == 2) state.put("warning", "Open vehicle windows will counteract heater.");
        } else {
            state.put("name", "Light controller");
            state.put("icon", "vehicle_lightbar");
            state.put("siren", siren);
            state.put("lights", lights);
            state.put("sirens", List.of("STANDBY", "YELP", "WAIL", "ALARM"));
            state.put("dial", Map.of("marks", marks(LIGHTS)));
        }
        return state;
    }

    private static boolean isMark(int[][] marks, int value) {
        for (int[] mark : marks) if (mark[1] == value) return true;
        return false;
    }

    /** A {@code car_controls_set}; null when done, or the reason it can't be. */
    String set(Map<String, Object> args) {
        if (open == null) return "You're not in the vehicle any more";
        int value = args.get("value") instanceof Number n ? n.intValue() : -999;
        switch (open + "." + args.get("control")) {
            case "climate.temperature" -> {
                if (!isMark(TEMPERATURES, value)) return "Not a setting of this knob";
                temperature = value;
            }
            case "climate.toggle" -> {
                if (!powered()) return "Start the vehicle or put keys in ignition to start heater.";
                on = !on;
            }
            case "lightbar.siren" -> {
                if (value < 0 || value > 3) return "Not a siren";
                siren = value;
            }
            case "lightbar.lights" -> {
                if (!isMark(LIGHTS, value)) return "Not a setting of this knob";
                lights = value;
            }
            default -> {
                return "Unknown control";
            }
        }
        return null;
    }
}
