package com.limelight.utils;

import android.os.Build;

/** Public device labels shown in diagnostics and the Apollo client name. */
public final class DeviceUtils {
    private DeviceUtils() {}

    public static String getSDKVersionName() {
        return Build.VERSION.RELEASE;
    }

    public static String getManufacturer() {
        return Build.MANUFACTURER;
    }

    public static String getModel() {
        return Build.MODEL == null ? "" : Build.MODEL.trim().replaceAll("\\s+", "");
    }
}
