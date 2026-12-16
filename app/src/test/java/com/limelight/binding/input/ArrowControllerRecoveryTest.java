package com.limelight.binding.input;

import android.app.Activity;
import android.app.Application;
import android.os.Handler;
import android.util.SparseArray;

import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.nvstream.input.MouseButtonPacket;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.shadows.ShadowMoonBridge;
import com.limelight.ui.GameGestures;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;


import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, shadows = ShadowMoonBridge.class)
public class ArrowControllerRecoveryTest {
    private final NvConnection host = mock(NvConnection.class);
    private ControllerHandler handler;
    private SparseArray<ControllerHandler.InputDeviceContext> devices;

    @Before public void setup() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PreferenceConfiguration prefs = PreferenceConfiguration.readPreferences(activity);
        prefs.multiController = false;
        handler = new ControllerHandler(activity, host, mock(GameGestures.class), prefs);
        devices = ReflectionHelpers.getField(handler, "inputDeviceContexts");
    }

    @After public void close() {
        handler.destroy();
    }

    private ControllerHandler.InputDeviceContext connect() {
        ControllerHandler.InputDeviceContext pad = handler.new InputDeviceContext();
        pad.name = "Test gamepad";
        pad.id = 17;
        pad.controllerNumber = 0;
        pad.assignedControllerNumber = true;
        devices.put(pad.id, pad);
        return pad;
    }

    private void send(ControllerHandler.InputDeviceContext pad, int buttons) {
        pad.inputMap = buttons;
        ReflectionHelpers.callInstanceMethod(handler, "sendControllerInputPacket",
                ClassParameter.from(ControllerHandler.GenericControllerContext.class, pad));
    }

    @Test public void unplugWhileClickingReleasesBothButtonsAndStopsMotion() {
        ControllerHandler.InputDeviceContext pad = connect();
        pad.toggleMouseEmulation();
        pad.leftStickX = 22000;
        send(pad, ControllerPacket.A_FLAG | ControllerPacket.B_FLAG);
        verify(host).sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
        verify(host).sendMouseButtonDown(MouseButtonPacket.BUTTON_RIGHT);
        Handler main = ReflectionHelpers.getField(handler, "mainThreadHandler");
        assertTrue(main.hasCallbacks(pad.mouseEmulationRunnable));
        handler.onInputDeviceRemoved(17);
        handler.onInputDeviceRemoved(17);
        assertFalse(main.hasCallbacks(pad.mouseEmulationRunnable));
        assertNull(devices.get(17));
        verify(host).sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
        verify(host).sendMouseButtonUp(MouseButtonPacket.BUTTON_RIGHT);
        clearInvocations(host);
        // Even a callback already dequeued at disconnect must do nothing.
        pad.mouseEmulationRunnable.run();
        verifyNoInteractions(host);
    }

    @Test public void exitingMouseModeOrStoppingWithAHeldClickReleasesExactlyOnce() {
        ControllerHandler.InputDeviceContext pad = connect();
        pad.toggleMouseEmulation();
        send(pad, ControllerPacket.A_FLAG);
        pad.toggleMouseEmulation();
        verify(host).sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
        pad.toggleMouseEmulation();
        send(pad, ControllerPacket.A_FLAG);
        handler.stop();
        handler.stop();
        assertFalse(pad.emulatesMouse());
        verify(host, times(2)).sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
        verify(host, times(2)).sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
        verify(host, never()).sendMouseButtonUp(MouseButtonPacket.BUTTON_RIGHT);
    }

    @Test public void mouseClicksNeverCancelTouchStickOrBecomeCoverButtons() {
        ControllerHandler.InputDeviceContext pad = connect();
        handler.reportOscState(ControllerPacket.X_FLAG, (short) 1000, (short) 0,
                (short) 0, (short) 0, (byte) 0, (byte) 0);
        handler.reportArrowCoverState(true, 5);
        pad.toggleMouseEmulation();
        clearInvocations(host);
        send(pad, ControllerPacket.A_FLAG);
        verify(host).sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
        verify(host).sendControllerInput(eq((short)0), anyShort(), eq(ControllerPacket.X_FLAG | ControllerPacket.LB_FLAG),
                eq((byte)255), eq((byte)0), eq((short)1000), eq((short)0), eq((short)0), eq((short)0));
    }

    @Test public void reconnectDoesNotReplayOldHoldOrClearTouchAndCoverInputs() {
        ControllerHandler.InputDeviceContext pad = connect();
        handler.reportOscState(ControllerPacket.A_FLAG, (short) 1000, (short) 0,
                (short) 0, (short) 0, (byte) 0, (byte) 0);
        handler.reportArrowCoverState(true, 5);
        pad.leftStickX = -24000;
        send(pad, ControllerPacket.B_FLAG);
        clearInvocations(host);
        handler.onInputDeviceRemoved(pad.id);
        int held = ControllerPacket.A_FLAG | ControllerPacket.LB_FLAG;
        verify(host).sendControllerInput(eq((short)0), anyShort(), eq(held), eq((byte)255), eq((byte)0),
                eq((short)1000), eq((short)0), eq((short)0), eq((short)0));
        clearInvocations(host);
        ControllerHandler.InputDeviceContext next = connect();
        send(next, ControllerPacket.X_FLAG);
        verify(host).sendControllerInput(eq((short)0), anyShort(), eq(held | ControllerPacket.X_FLAG),
                eq((byte)255), eq((byte)0), eq((short)1000), eq((short)0), eq((short)0), eq((short)0));
        handler.reportArrowCoverState(true, 0);
        handler.reportOscState(0, (short)0, (short)0, (short)0, (short)0, (byte)0, (byte)0);
        verify(host).sendControllerInput(eq((short)0), anyShort(), eq(ControllerPacket.X_FLAG),
                eq((byte)0), eq((byte)0), eq((short)0), eq((short)0), eq((short)0), eq((short)0));
    }
}
