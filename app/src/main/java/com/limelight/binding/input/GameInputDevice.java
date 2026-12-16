package com.limelight.binding.input;

/** Device-specific controls available when the gamepad opens the stream menu. */
public interface GameInputDevice {
    boolean emulatesMouse();
    void toggleMouseEmulation();
}
