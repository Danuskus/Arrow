package com.limelight;

import android.media.MediaFormat;

/** The picture a decoder reports. Its buffer can be larger than the visible part, or turned on its side. */
final class DecodedFrame {
    final int bufferWidth, bufferHeight;
    final int left, top;
    /** Visible size after crop and rotation. Zero when the decoder's crop makes no sense. */
    final int width, height;
    final int rotation;

    private DecodedFrame(int bufferWidth, int bufferHeight, int left, int top, int width, int height, int rotation) {
        this.bufferWidth = bufferWidth;
        this.bufferHeight = bufferHeight;
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        this.rotation = rotation;
    }

    boolean known() { return width > 0 && height > 0; }
    boolean cropped() {
        return known() && (left != 0 || top != 0 ||
                (sideways() ? height : width) != bufferWidth || (sideways() ? width : height) != bufferHeight);
    }
    boolean sideways() { return rotation == 90 || rotation == 270; }

    /** Returns null until the decoder has reported a size. */
    static DecodedFrame from(MediaFormat format) {
        if (format == null || !format.containsKey(MediaFormat.KEY_WIDTH) || !format.containsKey(MediaFormat.KEY_HEIGHT)) {
            return null;
        }
        int bufferWidth = format.getInteger(MediaFormat.KEY_WIDTH);
        int bufferHeight = format.getInteger(MediaFormat.KEY_HEIGHT);
        int left = 0, top = 0, right = bufferWidth - 1, bottom = bufferHeight - 1;
        // The named constants need API 33. The keys themselves have always been there.
        String[] keys = {"crop-left", "crop-top", "crop-right", "crop-bottom"};
        int present = 0;
        for (String key : keys) if (format.containsKey(key)) present++;
        if (present == keys.length) {
            left = format.getInteger(keys[0]);
            top = format.getInteger(keys[1]);
            right = format.getInteger(keys[2]);
            bottom = format.getInteger(keys[3]);
        }
        // Crop edges are inclusive, so a 1280 pixel row ends at 1279.
        int width = right - left + 1, height = bottom - top + 1;
        if ((present != 0 && present != keys.length) || left < 0 || top < 0 || width <= 0 || height <= 0 ||
                right >= bufferWidth || bottom >= bufferHeight) {
            width = height = 0;
        }
        int rotation = format.containsKey("rotation-degrees") ? format.getInteger("rotation-degrees") : 0;
        rotation = ((rotation % 360) + 360) % 360;
        boolean sideways = rotation == 90 || rotation == 270;
        return new DecodedFrame(bufferWidth, bufferHeight, left, top,
                sideways ? height : width, sideways ? width : height, rotation);
    }
}
