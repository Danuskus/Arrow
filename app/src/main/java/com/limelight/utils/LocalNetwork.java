package com.limelight.utils;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;

/** Device-wide policy for new host requests, independent of stream profiles.
 * Numeric hosts only in local mode so DNS cannot change the destination between
 * the Java control plane, OkHttp and native streaming. */
public final class LocalNetwork {
    public static final String KEY = "arrow_local_only";
    private static volatile SharedPreferences prefs;

    private LocalNetwork() {}

    public static void initialize(Context context) {
        prefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    public static boolean enabled() {
        SharedPreferences current = prefs;
        return current != null && current.getBoolean(KEY, false);
    }

    public static boolean permits(String host) {
        return !enabled() || isLocalLiteral(host);
    }

    public static void requirePermitted(String host) throws IOException {
        if (!permits(host)) throw new IOException("Local network only. Use the PC's private IP address.");
    }

    static boolean isLocalLiteral(String raw) {
        if (raw == null || raw.isEmpty() || raw.length() > 64) return false;
        String host = raw;
        if (host.startsWith("[") && host.endsWith("]") && host.indexOf(':') >= 0) {
            host = host.substring(1, host.length() - 1);
        }
        if (host.indexOf(':') < 0) {
            // Reject octal, integer and shorthand forms parsed differently by some stacks.
            String[] fields = host.split("\\.", -1);
            if (fields.length != 4) return false;
            for (String part : fields) {
                if (!part.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(part) > 255) return false;
            }
            int a = Integer.parseInt(fields[0]), b = Integer.parseInt(fields[1]);
            return a == 10 || a == 172 && b >= 16 && b <= 31 ||
                    a == 192 && b == 168 || a == 169 && b == 254;
        }
        // Never pass names, scoped interface names or mixed forms to a resolver.
        if (!host.matches("[0-9a-fA-F:]+")) return false;
        try {
            InetAddress addr = InetAddress.getByName(host);
            byte[] bytes = addr.getAddress();
            return bytes.length == 16 && (addr.isLinkLocalAddress() || (bytes[0] & 0xfe) == 0xfc);
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
