package com.limelight.ui;

import java.util.HashMap;
import java.util.Map;

/** Pointer ownership prevents one lifted finger from releasing another finger's button. */
public final class ArrowCoverContacts {
    private final Map<Integer,Integer> pointers = new HashMap<>();
    public void move(int pointer, int zone) {
        if (zone>=0 && zone<ArrowCoverLayout.COUNT) pointers.put(pointer,zone); else pointers.remove(pointer);
    }
    boolean owns(int pointer,int zone){return Integer.valueOf(zone).equals(pointers.get(pointer));}
    public void up(int pointer) { pointers.remove(pointer); }
    public void clear() { pointers.clear(); }
    public int mask() {
        int mask=0; for (int zone:pointers.values()) mask |= 1<<zone;
        return mask;
    }
}
