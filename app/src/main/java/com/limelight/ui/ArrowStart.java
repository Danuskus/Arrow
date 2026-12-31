package com.limelight.ui;

import com.limelight.R;
import com.limelight.binding.input.virtual_controller.VirtualControllerConfigurationLoader;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Where a new control profile starts. Each one only chooses values that every profile already has, and nothing
 * remembers it afterwards. The profile is then whatever its owner makes of it.
 */
enum ArrowStart {
    FULLSCREEN(R.string.ar_start_full, R.string.ar_start_full_help),
    HANDHELD(R.string.ar_start_handheld, R.string.ar_start_handheld_help),
    DESKTOP(R.string.ar_start_desktop, R.string.ar_start_desktop_help),
    /** One of the first two, continued in the editor. */
    CUSTOM(R.string.ar_start_custom, R.string.ar_start_custom_help);

    final int title, help;

    ArrowStart(int title, int help) {
        this.title = title;
        this.help = help;
    }

    /** Whether the video sits above the controls. Desktop is prepared for its gamepad like Fullscreen. */
    boolean split(ArrowStart base) { return this == HANDHELD || this == CUSTOM && base == HANDHELD; }
    boolean gamepad() { return this != DESKTOP; }

    private static final int PANEL_W = 1280, PANEL_H = 720;
    /** Id, left, top, width and height on a 16:9 panel. */
    private static final int[][] OVERLAY = {
            {12, 60, 40, 260, 260}, {13, 980, 420, 260, 260}, {1, 40, 410, 300, 300},
            {9, 1060, 10, 100, 100}, {8, 960, 110, 100, 100}, {7, 1160, 110, 100, 100}, {6, 1060, 210, 100, 100},
            {2, 10, 310, 120, 90}, {4, 240, 310, 120, 90}, {5, 920, 310, 120, 90}, {3, 1150, 310, 120, 90},
            {14, 360, 520, 120, 90}, {15, 840, 520, 120, 90}, {65, 540, 500, 200, 120},
            {10, 360, 640, 120, 70}, {16, 580, 640, 120, 70}, {11, 800, 640, 120, 70}};

    /**
     * Where a new profile's Classic controls start, in the form the editor saves. Classic's own defaults assume a
     * wide screen: on a nearly square one View covers Menu and the trackpad covers the right stick, and upright most
     * of them are off the screen. Existing profiles count on those defaults, so they stay as they are.
     */
    static Map<String, JSONObject> overlay() {
        Map<String, JSONObject> places = new LinkedHashMap<>();
        try {
            for (int[] b : OVERLAY) places.put("" + b[0], new JSONObject().put("LEFT", b[1]).put("TOP", b[2])
                    .put("WIDTH", b[3]).put("HEIGHT", b[4]).put("PANEL_W", PANEL_W).put("PANEL_H", PANEL_H).put("ENABLED", true));
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
        return places;
    }

    static ArrowTryLayout draft(boolean split, int width, int height) {
        ArrowTryLayout draft = new ArrowTryLayout(split, false);
        if (!split) for (Map.Entry<String, JSONObject> place : overlay().entrySet()) try {
            VirtualControllerConfigurationLoader.fit(place.getValue(), width, height, false);
            draft.elements.put(place.getKey(), place.getValue());
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
        return draft;
    }
}
