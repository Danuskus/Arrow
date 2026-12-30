package com.limelight.binding.input;

import com.limelight.nvstream.input.ControllerPacket;

/** Immutable snapshot is safe to read when USB and touch callbacks arrive on different threads. */
public final class ArrowControllerOverlay {
    /** The first four mask bits retain the original cover protocol. Profiles store stable enum names. */
    public enum Key {
        LB("L1", ControllerPacket.LB_FLAG), RB("R1", ControllerPacket.RB_FLAG),
        LT("L2", 0), RT("R2", 0),
        A("A", ControllerPacket.A_FLAG), B("B", ControllerPacket.B_FLAG),
        X("X", ControllerPacket.X_FLAG), Y("Y", ControllerPacket.Y_FLAG),
        LS("L3", ControllerPacket.LS_CLK_FLAG), RS("R3", ControllerPacket.RS_CLK_FLAG),
        UP("Up", ControllerPacket.UP_FLAG), DOWN("Down", ControllerPacket.DOWN_FLAG),
        LEFT("Left", ControllerPacket.LEFT_FLAG), RIGHT("Right", ControllerPacket.RIGHT_FLAG),
        VIEW("View", ControllerPacket.BACK_FLAG), MENU("Menu", ControllerPacket.PLAY_FLAG),
        GUIDE("Guide", ControllerPacket.SPECIAL_BUTTON_FLAG), OFF("Off", 0);

        public final String label;
        private final int flag;
        Key(String label, int flag) { this.label = label; this.flag = flag; }
        public int mask() { return this == OFF ? 0 : 1 << ordinal(); }
    }
    private static final Key[] KEYS = Key.values();
    /** Names for the buttons set in a controller packet. */
    public static java.util.List<String> labels(int buttons) {
        java.util.List<String> names=new java.util.ArrayList<>();
        for (Key key : KEYS) if (key.flag!=0 && (buttons & key.flag)==key.flag) names.add(key==Key.LB || key==Key.RB ? key.name() : key.label);
        if ((buttons & ControllerPacket.TOUCHPAD_FLAG)!=0) names.add("Trackpad");
        return names;
    }
    public static final class State {
        public final boolean enabled;
        public final int buttons;
        public final int leftTrigger, rightTrigger;
        State(boolean enabled, int mask) {
            this.enabled=enabled;
            int flags = 0;
            if (enabled) {
                for (Key key : KEYS) if ((mask & key.mask()) != 0) flags |= key.flag;
            }
            buttons = flags;
            leftTrigger=enabled && (mask & Key.LT.mask())!=0 ? 255 : 0;
            rightTrigger=enabled && (mask & Key.RT.mask())!=0 ? 255 : 0;
        }
        public int buttons(int base) { return base|buttons; }
        public byte left(byte base) { return (byte)Math.max(base&255,leftTrigger); }
        public byte right(byte base) { return (byte)Math.max(base&255,rightTrigger); }
    }
    private volatile State state=new State(false,0);
    public State get() { return state; }
    public void update(boolean enabled,int heldMask) { state=new State(enabled,heldMask); }
}
