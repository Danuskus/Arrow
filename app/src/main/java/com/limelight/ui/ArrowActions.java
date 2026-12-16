package com.limelight.ui;

import com.limelight.R;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Stable action IDs used by the overlay, the toolbar and saved profiles. */
public final class ArrowActions {
    private ArrowActions() {}
    private static final Map<String, int[]> builtins = new LinkedHashMap<>();
    static {
        builtins.put("gamepad", new int[]{R.string.ar_gamepad, R.drawable.ar_gamepad});
        builtins.put("cover", new int[]{R.string.ar_cover, R.drawable.ar_cover});
        builtins.put("profiles", new int[]{R.string.ar_profiles, R.drawable.ar_profiles});
        builtins.put("controller_options", new int[]{R.string.ar_controller_options, R.drawable.ar_edit});
        builtins.put("cover_editor", new int[]{R.string.ar_cover_editor, R.drawable.ar_rear_edit});
        builtins.put("mouse", new int[]{R.string.ar_mouse, R.drawable.ar_mouse});
        builtins.put("sensitivity", new int[]{R.string.ar_sensitivity, R.drawable.ar_sensitivity});
        builtins.put("cursor", new int[]{R.string.ar_cursor, R.drawable.ar_cursor});
        builtins.put("keyboard", new int[]{R.string.ar_keyboard, R.drawable.ar_keyboard});
        builtins.put("full", new int[]{R.string.ar_full, R.drawable.ar_full});
        builtins.put("keys", new int[]{R.string.ar_keys, R.drawable.ar_keys});
        builtins.put("upload", new int[]{R.string.ar_upload, R.drawable.ar_clipboard_up});
        builtins.put("fetch", new int[]{R.string.ar_fetch, R.drawable.ar_clipboard_down});
        builtins.put("shortcuts", new int[]{R.string.ar_shortcuts, R.drawable.ar_bolt});
        builtins.put("zoom", new int[]{R.string.ar_zoom, R.drawable.ar_zoom});
        builtins.put("rotate", new int[]{R.string.ar_rotate, R.drawable.ar_rotate});
        builtins.put("performance", new int[]{R.string.ar_performance, R.drawable.ar_performance});
        builtins.put("monitors", new int[]{R.string.ar_monitors, R.drawable.ar_display});
        builtins.put("task", new int[]{R.string.ar_task, R.drawable.ar_task});
        builtins.put("cover_status", new int[]{R.string.ar_cover_status, R.drawable.ar_stats});
    }
    public static java.util.Set<String> ids() {return Collections.unmodifiableSet(builtins.keySet());}
    public static int title(String id) {return builtins.get(id)[0];}
    public static int icon(String id) {return builtins.get(id)[1];}
    static final int[] SYMBOLS = {R.drawable.ar_bolt, R.drawable.ar_star, R.drawable.ar_diamond, R.drawable.ar_flag, R.drawable.ar_target, R.drawable.ar_stack, R.drawable.ar_map, R.drawable.ar_heart, R.drawable.ar_timer, R.drawable.ar_escape, R.drawable.ar_swap, R.drawable.ar_keys};
    static final int[] MONITORS = {R.drawable.ar_monitor_1, R.drawable.ar_monitor_2, R.drawable.ar_monitor_3, R.drawable.ar_monitor_4, R.drawable.ar_monitor_5, R.drawable.ar_monitor_6, R.drawable.ar_monitor_7, R.drawable.ar_monitor_8, R.drawable.ar_monitor_9, R.drawable.ar_monitor_10, R.drawable.ar_monitor_11, R.drawable.ar_monitor_12};
    public static int number(String id){
        if(!id.startsWith("monitor") || id.equals("monitors"))return 0;
        for(int i=1;i<=MONITORS.length;i++)if(id.equals("monitor"+i))return i;
        return 0;
    }
    public static int displayIcon(int i){return MONITORS[i-1];}
    public static ArrowShortcut monitor(int i) { return new ArrowShortcut("Mon "+i, "Ctrl+Alt+Shift+F"+i); }
    public static int symbol(ArrowShortcut shortcut,int index) {
        if (shortcut.symbol > 0) return SYMBOLS[shortcut.symbol - 1];
        short[] keys = shortcut.keys();
        if (keys.length==4 && keys[3]>=112 && keys[3]<=123 && Arrays.equals(keys,monitor(keys[3]-111).keys()))
            return MONITORS[keys[3]-112];
        if (Arrays.equals(keys,new short[]{162,160,27})) return R.drawable.ar_task;
        if (Arrays.equals(keys,new short[]{164,9})) return R.drawable.ar_swap;
        if (Arrays.equals(keys,new short[]{27})) return R.drawable.ar_escape;
        return SYMBOLS[index % SYMBOLS.length];
    }
}
