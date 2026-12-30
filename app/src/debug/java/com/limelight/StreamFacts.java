package com.limelight;

import java.util.Locale;

/** One reading of the picture's path from the saved setting to the phone screen. */
final class StreamFacts {
    String profile = "";
    int savedWidth, savedHeight;
    float fps;
    int requestedWidth, requestedHeight;
    int sentWidth, sentHeight;
    Boolean resumed;
    int setupWidth, setupHeight;
    DecodedFrame decoded;
    String codec = "";
    float drawnWidth, drawnHeight, drawnX, drawnY;
    String layout = "";
    int areaWidth, areaHeight;
    int appScreenWidth, appScreenHeight, panelWidth, panelHeight;
    int bitrateKbps;
    boolean meteredBitrate;
    boolean virtualDisplay;
    int virtualScale = 100;

    private static final String UNKNOWN = "Not available";

    private static String size(int width, int height) {
        return width > 0 && height > 0 ? width + " x " + height : UNKNOWN;
    }
    private static String number(float value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.US, "%.2f", value);
    }
    private static boolean same(float a, float b) { return Math.abs(a - b) < 0.05f; }

    private boolean videoKnown() { return decoded != null && decoded.known(); }
    private boolean drawnKnown() { return drawnWidth > 0 && drawnHeight > 0; }

    private String decodedText() {
        if (decoded == null) return "Waiting for video";
        String buffer = size(decoded.bufferWidth, decoded.bufferHeight);
        if (!decoded.known()) return UNKNOWN + " (unreadable crop in a " + buffer + " buffer)";
        String text = size(decoded.width, decoded.height);
        if (decoded.cropped()) text += " (cropped from " + buffer + " at " + decoded.left + ", " + decoded.top + ")";
        if (decoded.rotation != 0) text += " (turned " + decoded.rotation + " degrees)";
        return text;
    }

    private String scaleText() {
        if (!videoKnown() || !drawnKnown()) return UNKNOWN;
        return String.format(Locale.US, "%.3f wide, %.3f high", drawnWidth / decoded.width, drawnHeight / decoded.height);
    }

    /** The first step whose size changes. Agreement here says nothing about scaling done by the PC. */
    String firstDifference() {
        if (savedWidth != requestedWidth || savedHeight != requestedHeight) {
            return savedWidth == requestedHeight && savedHeight == requestedWidth ?
                    "Saved to requested. Arrow swapped width and height for portrait." :
                    "Saved to requested.";
        }
        if (sentWidth <= 0 || sentHeight <= 0) return "Waiting for the PC";
        if (requestedWidth != sentWidth || requestedHeight != sentHeight) return "Requested to sent.";
        if (decoded == null) return "Waiting for video";
        if (!decoded.known()) return "Unknown. The decoder's crop is unreadable.";
        if (sentWidth != decoded.width || sentHeight != decoded.height) return "Sent to decoded.";
        if (!drawnKnown()) return "Waiting for the picture";
        if (same(drawnWidth, decoded.width) && same(drawnHeight, decoded.height)) {
            return "None. Arrow draws the video pixel for pixel.";
        }
        float wide = drawnWidth / decoded.width, high = drawnHeight / decoded.height;
        // Rounding to whole pixels can move one edge slightly. More than that is a stretch.
        if (Math.abs(drawnWidth - decoded.width * high) > 2 && Math.abs(drawnHeight - decoded.height * wide) > 2) {
            return "Decoded to drawn. The phone stretches the picture.";
        }
        return "Decoded to drawn. The phone " + (wide * high > 1 ? "enlarges" : "shrinks") + " the picture.";
    }

    private String screenText() {
        String text = size(panelWidth, panelHeight);
        if (panelWidth <= 0 || appScreenWidth <= 0) return text;
        boolean match = Math.max(panelWidth, panelHeight) == Math.max(appScreenWidth, appScreenHeight) &&
                Math.min(panelWidth, panelHeight) == Math.min(appScreenWidth, appScreenHeight);
        return match ? text : text + ". Android lays out apps at " + size(appScreenWidth, appScreenHeight);
    }

    /**
     * What Arrow asks Apollo to render before it is scaled into the stream. Apollo never reports the
     * result. An app's own scale in Apollo replaces Arrow's, and a resumed session keeps its first size.
     */
    private String renderText() {
        String unsure = "Not reported. ";
        if (!virtualDisplay) return unsure + "Check Windows.";
        if (Boolean.TRUE.equals(resumed)) return unsure + "Set when the session first started.";
        // Apollo rounds a scaled size down to even numbers.
        int width = sentWidth, height = sentHeight;
        if (virtualScale != 100) {
            width = (int) (width * (virtualScale / 100f)) & ~1;
            height = (int) (height * (virtualScale / 100f)) & ~1;
        }
        return unsure + "Arrow asked for " + size(width, height) + " (" + virtualScale +
                "%). An app scale in Apollo overrides this.";
    }

    @Override public String toString() {
        return "Stream profile: " + (profile.isEmpty() ? "None, using Settings" : profile) +
                "\nSaved: " + size(savedWidth, savedHeight) + " at " + number(fps) + " FPS" +
                "\nRequested: " + size(requestedWidth, requestedHeight) +
                "\nSent to PC: " + size(sentWidth, sentHeight) +
                (resumed == null ? "" : resumed ? " (resumed session)" : " (new session)") +
                "\nDecoder setup: " + size(setupWidth, setupHeight) +
                "\nDecoded: " + decodedText() + (codec.isEmpty() ? "" : ", " + codec) +
                "\nDrawn: " + (drawnKnown() ? number(drawnWidth) + " x " + number(drawnHeight) +
                " at " + number(drawnX) + ", " + number(drawnY) : UNKNOWN) + (layout.isEmpty() ? "" : ", " + layout) +
                "\nScale: " + scaleText() +
                "\nPhone area: " + size(areaWidth, areaHeight) +
                "\nPhone screen: " + screenText() +
                "\nBitrate setting: " + (bitrateKbps > 0 ? number(bitrateKbps / 1000f) + " Mbps" : UNKNOWN) +
                (meteredBitrate ? " (metered network)" : "") +
                "\nVirtual display requested: " + (virtualDisplay ? "Yes" : "No") +
                "\nPC render size: " + renderText() +
                "\nFirst difference: " + firstDifference();
    }
}
