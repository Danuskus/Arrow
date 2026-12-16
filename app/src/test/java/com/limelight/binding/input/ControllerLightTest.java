package com.limelight.binding.input;

import android.app.Activity;
import android.app.Application;
import android.hardware.lights.Light;
import android.hardware.lights.LightsManager;
import android.hardware.lights.LightsRequest;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.view.InputDevice;

import com.limelight.nvstream.NvConnection;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.shadows.ShadowMoonBridge;
import com.limelight.ui.GameGestures;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, shadows = ShadowMoonBridge.class)
public class ControllerLightTest {
    private final InputDevice device = mock(InputDevice.class);
    private final LightsManager manager = mock(LightsManager.class);
    private final LightsManager.LightsSession session = mock(LightsManager.LightsSession.class);
    private final Light rgb = mock(Light.class);
    private ControllerLight light;

    @Before public void setup() {
        when(device.getLightsManager()).thenReturn(manager);
        when(rgb.hasRgbControl()).thenReturn(true);
        when(manager.getLights()).thenReturn(Collections.singletonList(rgb));
        when(manager.openSession()).thenReturn(session);
        // Use a paused queue for deterministic scheduling in the unit tests.
        // The integration test below uses the handler's actual background thread.
        light = new ControllerLight(new Handler(Looper.getMainLooper()), device, (short) 0);
    }

    private void drain() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void assertColor(LightsManager.LightsSession actual, int color) {
        ArgumentCaptor<LightsRequest> request = ArgumentCaptor.forClass(LightsRequest.class);
        verify(actual).requestLights(request.capture());
        assertEquals(1, request.getValue().getLightStates().size());
        assertEquals(color, request.getValue().getLightStates().get(0).getColor());
    }

    @Test public void burstKeepsOnlyLatestColorAndCloseCancelsPendingWork() {
        assertTrue(ControllerLight.supportsRgb(device));
        for (int i = 0; i < 200; i++) light.setColor(0xff000000 | i);
        verifyNoInteractions(session);
        drain();
        assertColor(session, 0xff0000c7);
        light.setColor(0xff000000);
        light.close();
        light.close();
        light.setColor(0xffcc0088);
        drain();
        verify(session).close();
        verifyNoMoreInteractions(session);
    }

    @Test public void removalBeforeFirstUpdateDoesNotOpenSession() {
        light.setColor(0xff111111);
        light.close();
        drain();
        verify(manager, never()).openSession();
    }

    @Test @Config(sdk = 33)
    public void olderAndroidDoesNotTrustEveryLedToBeRgb() {
        when(device.getVendorId()).thenReturn(0x045e);
        assertFalse(ControllerLight.supportsRgb(device));
        when(device.getVendorId()).thenReturn(0x054c);
        assertTrue(ControllerLight.supportsRgb(device));
        when(rgb.hasRgbControl()).thenReturn(false);
        assertFalse(ControllerLight.supportsRgb(device));
    }

    @Test public void vanishedOrMonochromeLightsNeverOpenASession() {
        when(rgb.hasRgbControl()).thenReturn(false);
        assertFalse(ControllerLight.supportsRgb(device));
        light.setColor(0xff010203);
        drain();
        when(manager.getLights()).thenThrow(new IllegalStateException("gone"));
        assertFalse(ControllerLight.supportsRgb(device));
        light.setColor(0xff040506);
        drain();
        verify(manager, never()).openSession();
    }

    @Test public void openFailureIsContainedUntilADeviceRefresh() {
        when(manager.openSession()).thenThrow(new IllegalStateException("gone"));
        light.setColor(0xff432143);
        drain();
        light.setColor(0xff432144);
        drain();
        verify(manager).openSession();
        light.close();
        drain();
    }

    @Test public void refreshClosesOldSessionAndReappliesBlackToNewDevice() {
        light.setColor(0xff000000);
        drain();
        InputDevice next = mock(InputDevice.class);
        LightsManager replacement = mock(LightsManager.class);
        LightsManager.LightsSession nextSession = mock(LightsManager.LightsSession.class);
        when(next.getLightsManager()).thenReturn(replacement);
        when(replacement.getLights()).thenReturn(Collections.singletonList(rgb));
        when(replacement.openSession()).thenReturn(nextSession);
        light.rebind(next);
        drain();
        assertColor(session, 0xff000000);
        verify(session).close();
        assertColor(nextSession, 0xff000000);
        light.close();
        drain();
        verify(nextSession).close();
    }

    @Test public void disconnectDuringWriteAndFailedCloseNeverBlockRemovalOrReconnect() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ControllerHandler handler = new ControllerHandler(activity, mock(NvConnection.class),
                mock(GameGestures.class), PreferenceConfiguration.readPreferences(activity));
        SparseArray<ControllerHandler.InputDeviceContext> devices =
                ReflectionHelpers.getField(handler, "inputDeviceContexts");
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        CountDownLatch closed = new CountDownLatch(1);
        AtomicReference<Thread> writer = new AtomicReference<>();
        doAnswer(call -> {
            writer.set(Thread.currentThread());
            started.countDown();
            if (!resume.await(5, TimeUnit.SECONDS)) throw new AssertionError("Blocked input thread");
            throw new IllegalStateException("removed during write");
        }).when(session).requestLights(any());
        doAnswer(call -> {
            closed.countDown();
            throw new IllegalStateException("already closed");
        }).when(session).close();
        try {
            ControllerHandler.InputDeviceContext pad = handler.new InputDeviceContext();
            pad.id = 17;
            pad.name = "RGB test controller";
            pad.controllerNumber = 1;
            pad.hasRgbLed = true;
            pad.inputDevice = device;
            devices.put(pad.id, pad);
            pad.attachLight();
            handler.handleSetControllerLED((short)0, (byte)1, (byte)1, (byte)1);
            handler.handleSetControllerLED((short)1, (byte)2, (byte)3, (byte)4);
            assertTrue(started.await(5, TimeUnit.SECONDS));
            assertNotSame(Thread.currentThread(), writer.get());
            handler.handleSetControllerLED((short)1, (byte)5, (byte)6, (byte)7);
            handler.onInputDeviceRemoved(17);
            assertNull(devices.get(17));
            resume.countDown();
            assertTrue(closed.await(5, TimeUnit.SECONDS));
            Handler worker = ReflectionHelpers.getField(handler, "backgroundThreadHandler");
            CountDownLatch finished = new CountDownLatch(1);
            worker.post(finished::countDown);
            assertTrue(finished.await(5, TimeUnit.SECONDS));
            assertColor(session, 0xff020304);
            verify(session).close();

            LightsManager.LightsSession replacement = mock(LightsManager.LightsSession.class);
            when(manager.openSession()).thenReturn(replacement);
            ControllerHandler.InputDeviceContext next = handler.new InputDeviceContext();
            next.id = 17;
            next.controllerNumber = 1;
            next.inputDevice = device;
            next.hasRgbLed = true;
            devices.put(next.id, next);
            next.attachLight();
            handler.handleSetControllerLED((short)1, (byte)0xf0, (byte)0xaa, (byte)0x88);
            CountDownLatch second = new CountDownLatch(1);
            worker.post(second::countDown);
            assertTrue(second.await(5, TimeUnit.SECONDS));
            assertColor(replacement, 0xfff0aa88);
            handler.stop();
            handler.handleSetControllerLED((short)1, (byte)0, (byte)0, (byte)0);
            verify(replacement, timeout(3000)).close();
            verifyNoMoreInteractions(replacement);
        } finally {
            resume.countDown();
            handler.destroy();
        }
    }
}
