package com.limelight.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One PC key or modifier chord. No scripts or macros. */
public final class ArrowShortcut {
    public final String label;
    public final String chord;
    private final short[] keys;
    public final int symbol;
    public ArrowShortcut(String label, String chord) { this(label,chord,0); }
    public ArrowShortcut(String label, String chord, int symbol) {
        if (symbol < 0 || symbol > ArrowActions.SYMBOLS.length) throw new IllegalArgumentException("Unknown symbol");
        this.symbol = symbol;
        this.label = label.trim();
        if (this.label.isEmpty() || this.label.length() > 16 || this.label.matches("(?s).*\\p{Cntrl}.*")) throw new IllegalArgumentException("Use a label of 1–16 characters.");
        this.chord = chord.trim();
        this.keys = parse(chord);
    }
    public short[] keys() { return keys.clone(); }
    public static short[] parse(String text) {
        if (text == null || text.length() > 80) throw new IllegalArgumentException("Enter a key or shortcut, such as Ctrl+Shift+Esc.");
        Map<String, Short> modifiers = new LinkedHashMap<>();
        Short main = null;
        for (String part : text.toUpperCase(Locale.ROOT).split("\\+", -1)) {
            String key = part.trim();
            switch (key) {
                case "CONTROL": case "CTRL": modifiers.put("CTRL", (short)162); continue;
                case "ALT": modifiers.put("ALT", (short)164); continue;
                case "SHIFT": modifiers.put("SHIFT", (short)160); continue;
                case "WINDOWS": case "WIN": case "META": modifiers.put("WIN", (short)91); continue;
            }
            if (main != null) throw new IllegalArgumentException("Use one main key plus optional Ctrl, Alt, Shift or Win.");
            if (key.matches("[A-Z0-9]")) main = (short)key.charAt(0);
            else if (key.matches("F([1-9]|1[0-9]|2[0-4])")) main = (short)(111 + Integer.parseInt(key.substring(1)));
            else {
                switch (key) {
                    case "ESC": case "ESCAPE": main = 27; break;
                    case "TAB": main = 9; break;
                    case "ENTER": case "RETURN": main = 13; break;
                    case "SPACE": main = 32; break;
                    case "BACKSPACE": main = 8; break;
                    case "DELETE": case "DEL": main = 46; break;
                    case "INSERT": case "INS": main = 45; break;
                    case "HOME": main = 36; break;
                    case "END": main = 35; break;
                    case "PAGEUP": case "PGUP": main = 33; break;
                    case "PAGEDOWN": case "PGDN": main = 34; break;
                    case "LEFT": main = 37; break;
                    case "UP": main = 38; break;
                    case "RIGHT": main = 39; break;
                    case "DOWN": main = 40; break;
                    case "PRINTSCREEN": case "PRTSC": main = 44; break;
                    case "PAUSE": main = 19; break;
                    case "CAPSLOCK": main = 20; break;
                    default: throw new IllegalArgumentException("Unknown key: " + key + ". Try Esc, Tab, Space, F1–F24, arrows, or a letter/number.");
                }
            }
        }
        List<Short> result = new ArrayList<>(modifiers.values());
        if (main != null) result.add(main);
        short[] keys = new short[result.size()];
        for (int i=0;i<keys.length;i++) keys[i] = result.get(i);
        return keys;
    }
}
