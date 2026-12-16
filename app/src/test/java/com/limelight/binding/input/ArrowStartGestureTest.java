package com.limelight.binding.input;

import android.app.Activity;
import android.app.Application;
import android.view.InputDevice;
import android.view.KeyEvent;

import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.shadows.ShadowMoonBridge;
import com.limelight.ui.GameGestures;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, shadows = ShadowMoonBridge.class)
public class ArrowStartGestureTest {
    private final NvConnection connection = mock(NvConnection.class);
    private final GameGestures gestures = mock(GameGestures.class);
    private ControllerHandler handler;
    private GameInputDevice device;
    private PreferenceConfiguration prefs;

    @Before public void setup() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        prefs = PreferenceConfiguration.readPreferences(activity);
        prefs.controllerMenu = prefs.mouseEmulation = true;
        prefs.enableBackMenu = false;
        handler = new ControllerHandler(activity, connection, gestures, prefs);
        device = ReflectionHelpers.getField(handler, "defaultContext");
    }

    @After public void destroy() {
        handler.destroy();
    }

    private static KeyEvent start(long down, long time, int action, int repeat, int flags) {
        return new KeyEvent(down, time, action, KeyEvent.KEYCODE_BUTTON_START, repeat, 0,
                0, 0, flags, InputDevice.SOURCE_GAMEPAD);
    }

    private void press(long down, long up) {
        assertTrue(handler.handleButtonDown(start(down, down, KeyEvent.ACTION_DOWN, 0, 0)));
        assertTrue(handler.handleButtonUp(start(down, up, KeyEvent.ACTION_UP, 0, 0)));
    }

    private void verifyPacket(InOrder order, int buttons) {
        order.verify(connection).sendControllerInput(anyShort(), anyShort(), eq(buttons),
                anyByte(), anyByte(), anyShort(), anyShort(), anyShort(), anyShort());
    }

    @Test public void menuWorksWithoutMouseOrBackAndReleasesStartBeforeShowing() {
        prefs.mouseEmulation = false;
        press(1000, 1900);
        assertFalse(device.emulatesMouse());
        verify(gestures, never()).showGameMenu(any());
        clearInvocations(connection);
        press(3000, 3050);
        press(3250, 4000);
        InOrder order = inOrder(connection, gestures);
        verifyPacket(order, ControllerPacket.PLAY_FLAG);
        verifyPacket(order, 0);
        verifyPacket(order, ControllerPacket.PLAY_FLAG);
        verifyPacket(order, 0);
        order.verify(gestures).showGameMenu(device);
        assertFalse(device.emulatesMouse());
    }

    @Test public void disabledMenuNeverFallsThroughToMouseOrBack() {
        prefs.controllerMenu = false;
        prefs.enableBackMenu = true;
        press(1000, 1100);
        press(1200, 2200);
        assertFalse(device.emulatesMouse());
        press(3000, 3800);
        assertTrue(device.emulatesMouse());
        press(3900, 4800); // A previous hold is not a tap.
        assertFalse(device.emulatesMouse());
        verify(gestures, never()).showGameMenu(any());
    }

    @Test public void bothOffStillSendOrdinaryStart() {
        prefs.controllerMenu = prefs.mouseEmulation = false;
        press(1000, 1080);
        press(1120, 2500);
        press(3500, 4500);
        assertFalse(device.emulatesMouse());
        verify(gestures, never()).showGameMenu(any());
        InOrder order = inOrder(connection);
        for (int i = 0; i < 3; i++) {
            verifyPacket(order, ControllerPacket.PLAY_FLAG);
            verifyPacket(order, 0);
        }
    }

    @Test public void expiredTapUsesSingleHoldAndRepeatDoesNotResetClock() {
        press(1000, 1060);
        handler.handleButtonDown(start(1261, 1261, KeyEvent.ACTION_DOWN, 0, 0));
        handler.handleButtonDown(start(1261, 1840, KeyEvent.ACTION_DOWN, 1, 0));
        handler.handleButtonUp(start(1261, 2011, KeyEvent.ACTION_UP, 0, 0));
        assertTrue(device.emulatesMouse());
        verify(gestures, never()).showGameMenu(any());
    }

    @Test public void focusLossCanceledKeysAndStrayUpsCannotTriggerAHold() {
        press(1000, 1100);
        handler.handleButtonDown(start(1200, 1200, KeyEvent.ACTION_DOWN, 0, 0));
        handler.cancelStartGestures();
        handler.handleButtonUp(start(1200, 2100, KeyEvent.ACTION_UP, 0, 0));
        handler.handleButtonDown(start(2400, 2400, KeyEvent.ACTION_DOWN, 0, 0));
        handler.handleButtonUp(start(2400, 3200, KeyEvent.ACTION_UP, 0, KeyEvent.FLAG_CANCELED));
        handler.handleButtonUp(start(2400, 3300, KeyEvent.ACTION_UP, 0, 0));
        assertFalse(device.emulatesMouse());
        verify(gestures, never()).showGameMenu(any());
        press(4000, 4100);
        press(4200, 5100);
        verify(gestures).showGameMenu(device);
        assertFalse(device.emulatesMouse());
    }
}
