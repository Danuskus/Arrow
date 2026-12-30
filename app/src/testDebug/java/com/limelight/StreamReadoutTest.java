package com.limelight;

import android.app.Activity;
import android.content.ClipboardManager;
import android.media.MediaFormat;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.StreamConfiguration;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.shadows.ShadowMoonBridge;
import com.limelight.ui.ArrowStreamMenu.Row;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = android.app.Application.class, shadows = ShadowMoonBridge.class,
        qualifiers = "w2184dp-h1968dp-land-mdpi")
public class StreamReadoutTest {
    private static MediaFormat format(int width, int height, int... crop) {
        MediaFormat f = MediaFormat.createVideoFormat("video/hevc", width, height);
        String[] keys = {"crop-left", "crop-top", "crop-right", "crop-bottom"};
        for (int i = 0; i < crop.length; i++) f.setInteger(keys[i], crop[i]);
        return f;
    }

    private static void frame(MediaFormat f, int width, int height, boolean cropped) {
        DecodedFrame d = DecodedFrame.from(f);
        assertEquals(width + "x" + height, d.width + "x" + d.height);
        assertEquals(cropped, d.cropped());
    }

    @Test public void decodedSizeUsesInclusiveCropAndRotation() {
        assertNull(DecodedFrame.from(null));
        assertNull(DecodedFrame.from(new MediaFormat()));
        frame(format(1280, 720), 1280, 720, false);
        frame(format(1920, 1088, 0, 0, 1919, 1079), 1920, 1080, true);
        frame(format(1296, 736, 8, 8, 1287, 727), 1280, 720, true);
        MediaFormat turned = format(1920, 1088, 0, 0, 1919, 1079);
        turned.setInteger("rotation-degrees", 90);
        frame(turned, 1080, 1920, true);
        MediaFormat whole = format(1280, 720);
        whole.setInteger("rotation-degrees", 270);
        frame(whole, 720, 1280, false);
    }

    @Test public void impossibleCropIsUnknownRatherThanGuessed() {
        for (int[] crop : new int[][]{{0, 0, 1280, 719}, {0, 0, -1, 719}, {-2, 0, 1279, 719}, {0, 0, 1279}}) {
            DecodedFrame d = DecodedFrame.from(format(1280, 720, crop));
            assertFalse(d.known());
            assertEquals(1280, d.bufferWidth);
        }
    }

    private static StreamFacts facts(int savedW, int savedH, int askedW, int askedH) {
        StreamFacts f = new StreamFacts();
        f.savedWidth = savedW; f.savedHeight = savedH; f.fps = 60;
        f.requestedWidth = f.sentWidth = f.setupWidth = askedW;
        f.requestedHeight = f.sentHeight = f.setupHeight = askedH;
        f.decoded = DecodedFrame.from(format(askedW, askedH));
        f.bitrateKbps = 10000;
        return f;
    }

    @Test public void firstDifferenceNamesTheEarliestStep() {
        StreamFacts f = facts(1280, 720, 1280, 720);
        f.drawnWidth = 2184; f.drawnHeight = 1229;
        assertTrue(f.firstDifference().contains("enlarges"));
        assertTrue(f.toString().contains("Scale: 1.706 wide, 1.707 high"));
        f.drawnHeight = 1968;
        assertTrue(f.firstDifference().contains("stretches"));
        f.drawnWidth = 1280; f.drawnHeight = 720;
        assertTrue(f.firstDifference().startsWith("None"));
        f.drawnHeight = 719;
        assertTrue(f.firstDifference().contains("shrinks"));
        f.decoded = DecodedFrame.from(format(1920, 1080));
        assertEquals("Sent to decoded.", f.firstDifference());
        f.decoded = null;
        assertEquals("Waiting for video", f.firstDifference());
        f.sentWidth = 1920;
        assertEquals("Requested to sent.", f.firstDifference());
        assertTrue(facts(1280, 720, 720, 1280).firstDifference().contains("swapped"));
    }

    @Test public void renderSizeIsLabeledAsARequestApolloCanReplace() {
        StreamFacts f = facts(1921, 1081, 1921, 1081);
        assertTrue(f.toString().contains("PC render size: Not reported. Check Windows."));
        f.virtualDisplay = true;
        f.virtualScale = 150;
        f.resumed = false;
        String text = f.toString();
        assertTrue(text, text.contains("Arrow asked for 2880 x 1620 (150%)"));
        assertTrue(text, text.contains("app scale in Apollo overrides"));
        f.resumed = true;
        assertTrue(f.toString().contains("Set when the session first started."));
        assertFalse(f.toString().contains("2880"));
    }

    @Test public void overlayIsOptInPassesTouchesAndStopsPolling() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().visible().get();
        FrameLayout root = new FrameLayout(a);
        a.setContentView(root);
        View picture = new View(a);
        root.addView(picture, new FrameLayout.LayoutParams(2184, 1229));
        PreferenceConfiguration prefs = PreferenceConfiguration.readPreferences(a);
        prefs.bitrate = 10000;
        prefs.meteredBitrate = 2500;
        NvConnection conn = mock(NvConnection.class);
        when(conn.getStreamConfiguration()).thenReturn(new StreamConfiguration.Builder()
                .setResolution(1280, 720).setBitrate(2500).build());
        when(conn.getNegotiatedWidth()).thenReturn(1280);
        when(conn.getNegotiatedHeight()).thenReturn(720);
        MediaCodecDecoderRenderer decoder = mock(MediaCodecDecoderRenderer.class);
        when(decoder.getActiveVideoFormat()).thenReturn(MoonBridge.VIDEO_FORMAT_H265);
        when(decoder.getDecodedFormat()).thenReturn(format(1280, 736, 0, 0, 1279, 719));

        StreamReadout readout = new StreamReadout(a, prefs, conn, decoder, picture, root, () -> false);
        readout.start();
        TextView view = root.findViewWithTag(StreamReadout.TAG);
        assertEquals(View.GONE, view.getVisibility());
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        verify(decoder, never()).getDecodedFormat();

        List<Row> rows = new ArrayList<>();
        int[] changed = {0};
        readout.addRows(rows, () -> changed[0]++);
        ((Runnable) ReflectionHelpers.getField(rows.get(0), "run")).run();
        assertEquals(1, changed[0]);
        assertEquals(View.VISIBLE, view.getVisibility());
        String text = view.getText().toString();
        assertTrue(text, text.contains("Decoded: 1280 x 720 (cropped from 1280 x 736 at 0, 0), HEVC"));
        assertTrue(text, text.contains("Bitrate setting: 2.50 Mbps (metered network)"));
        MotionEvent down = MotionEvent.obtain(1, 1, MotionEvent.ACTION_DOWN, 5, 5, 0);
        assertFalse(view.dispatchTouchEvent(down));
        down.recycle();

        when(decoder.getDecodedFormat()).thenReturn(format(1920, 1080));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
        assertTrue(view.getText().toString().contains("Decoded: 1920 x 1080"));

        ((Runnable) ReflectionHelpers.getField(rows.get(1), "run")).run();
        ClipboardManager clip = a.getSystemService(ClipboardManager.class);
        assertEquals(readout.read().toString(), clip.getPrimaryClip().getItemAt(0).getText().toString());

        readout.stop();
        clearInvocations(decoder);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        verify(decoder, never()).getDecodedFormat();
        a.finish();
    }
}
