package com.limelight.binding.input;

import android.hardware.lights.Light;
import android.hardware.lights.LightState;
import android.hardware.lights.LightsManager;
import android.hardware.lights.LightsRequest;
import android.os.Build;
import android.os.Handler;
import android.view.InputDevice;

import androidx.annotation.RequiresApi;

import com.limelight.LimeLog;

/**
 * One RGB light session per Android input device. Host callbacks only enqueue
 * colors. The controller worker owns every session operation, including close.
 */
@RequiresApi(Build.VERSION_CODES.S)
final class ControllerLight implements Runnable {
    final short player;
    private final Handler worker;
    private InputDevice device;
    private int color;
    private boolean queued;
    private volatile boolean closed;

    // Accessed only on the controller worker.
    private InputDevice sessionDevice;
    private LightsManager.LightsSession session;
    private InputDevice failedDevice;

    ControllerLight(Handler worker, InputDevice device, short player) {
        this.worker = worker;
        this.device = device;
        this.player = player;
    }

    static boolean supportsRgb(InputDevice device) {
        // Android 12 and 13 report RGB for non-RGB lights too. Use the same
        // conservative Sony vendor check as Moonlight on those versions.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && device.getVendorId() != 0x054c) {
            return false;
        }
        try {
            for (Light light : device.getLightsManager().getLights()) {
                if (light.hasRgbControl()) return true;
            }
        } catch (RuntimeException unavailable) {
            LimeLog.warning("Controller lights unavailable: " + unavailable.getMessage());
        }
        return false;
    }

    synchronized void setColor(int argb) {
        if (closed) return;
        color = argb;
        if (!queued) queued = worker.post(this);
    }

    synchronized void rebind(InputDevice replacement) {
        device = replacement;
        // Zero means the host has not requested a color yet. Black is opaque.
        if (color != 0) setColor(color);
    }

    synchronized void close() {
        if (closed) return;
        closed = true;
        worker.removeCallbacks(this);
        worker.post(this::closeSession);
    }

    @Override public void run() {
        final InputDevice target;
        final int argb;
        synchronized (this) {
            queued = false;
            if (closed) return;
            target = device;
            argb = color;
        }

        // Never hold the input lock during an Android lights service call.
        if (target == failedDevice) return;
        if (target != sessionDevice) closeSession();
        try {
            LightsManager manager = target.getLightsManager();
            LightState state = new LightState.Builder().setColor(argb).build();
            LightsRequest.Builder request = new LightsRequest.Builder();
            boolean any = false;
            for (Light light : manager.getLights()) {
                if (light.hasRgbControl()) {
                    request.addLight(light, state);
                    any = true;
                }
            }
            if (!any || closed) {
                closeSession();
                return;
            }
            if (session == null) {
                session = manager.openSession();
                sessionDevice = target;
            }
            if (!closed) session.requestLights(request.build());
        } catch (RuntimeException unavailable) {
            // Stop retrying a broken device on every frame. A new device can try again.
            failedDevice = target;
            closeSession();
            LimeLog.warning("Controller light update failed: " + unavailable.getMessage());
        }
    }

    private void closeSession() {
        LightsManager.LightsSession previous = session;
        session = null;
        sessionDevice = null;
        if (previous == null) return;
        try {
            previous.close();
        } catch (RuntimeException unavailable) {
            LimeLog.warning("Controller light session ended: " + unavailable.getMessage());
        }
    }
}
