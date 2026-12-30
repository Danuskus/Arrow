package com.limelight.utils;

import android.view.MotionEvent;

/** Gives each owner of a multi-touch gesture an event with only its own fingers. */
public final class PointerSplit {
    private PointerSplit() {}

    /**
     * The part of an event that concerns some fingers, with the actions they would see on their own.
     *
     * @param mask one bit per pointer ID
     * @return the event itself when every finger is included, a copy to recycle, or null when nothing concerns them
     */
    public static MotionEvent of(MotionEvent event, int mask) {
        int count = event.getPointerCount(), kept = 0;
        int[] from = new int[count];
        for (int i = 0; i < count; i++) {
            if ((mask & 1 << event.getPointerId(i)) != 0) from[kept++] = i;
        }
        if (kept == 0) return null;
        if (kept == count) return event;

        int action = event.getActionMasked();
        boolean down = action == MotionEvent.ACTION_POINTER_DOWN, up = action == MotionEvent.ACTION_POINTER_UP;
        if (down || up) {
            int index = -1;
            for (int i = 0; i < kept; i++) if (from[i] == event.getActionIndex()) index = i;
            if (index < 0) return null;
            if (kept == 1) action = down ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP;
            else action |= index << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
        }

        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[kept];
        for (int i = 0; i < kept; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            event.getPointerProperties(from[i], properties[i]);
        }
        // Copy in screen coordinates and shift the copy back, so its raw position stays right too.
        float dx = event.getRawX() - event.getX(), dy = event.getRawY() - event.getY();
        event.offsetLocation(dx, dy);
        MotionEvent part = null;
        try {
            int history = event.getHistorySize();
            for (int h = 0; h <= history; h++) {
                MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[kept];
                for (int i = 0; i < kept; i++) {
                    coords[i] = new MotionEvent.PointerCoords();
                    if (h < history) event.getHistoricalPointerCoords(from[i], h, coords[i]);
                    else event.getPointerCoords(from[i], coords[i]);
                }
                long time = h < history ? event.getHistoricalEventTime(h) : event.getEventTime();
                if (part == null) {
                    part = MotionEvent.obtain(event.getDownTime(), time, action, kept, properties, coords,
                            event.getMetaState(), event.getButtonState(), event.getXPrecision(), event.getYPrecision(),
                            event.getDeviceId(), event.getEdgeFlags(), event.getSource(), event.getFlags());
                } else part.addBatch(time, coords, event.getMetaState());
            }
        } finally {
            event.offsetLocation(-dx, -dy);
        }
        part.offsetLocation(-dx, -dy);
        return part;
    }
}
