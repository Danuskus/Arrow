package com.limelight;

import android.app.Application;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.media.MediaFormat;
import android.view.View;

import androidx.preference.PreferenceManager;

import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.shadows.ShadowMoonBridge;
import com.limelight.ui.ArrowProfiles;
import com.limelight.ui.StreamView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Sizes from the saved setting through the decoder to the picture on screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, shadows = ShadowMoonBridge.class)
public class ArrowResolutionTest {
    private static void measure(StreamView view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
    }

    private static void assertSize(String label, int width, int height, StreamView view) {
        assertEquals(label, width + "x" + height, view.getMeasuredWidth() + "x" + view.getMeasuredHeight());
    }

    @Test public void nativeStreamsKeepEveryRowAndColumn() {
        StreamView view = new StreamView(RuntimeEnvironment.getApplication());
        int[][] screens = {{2184, 1968}, {1968, 2184}, {2520, 1080}, {1080, 2520}, {1000, 1062}};
        for (boolean fill : new boolean[]{false, true}) {
            view.setFillDisplay(fill);
            for (int[] s : screens) {
                view.setDesiredAspectRatio((double) s[0] / s[1]);
                measure(view, s[0], s[1]);
                assertSize("fill " + fill, s[0], s[1], view);
            }
            for (int w = 1000; w < 2600; w += 14) {
                for (int h = 1000; h < 2600; h += 14) {
                    view.setDesiredAspectRatio((double) w / h);
                    measure(view, w, h);
                    assertSize("fill " + fill, w, h, view);
                }
            }
        }
        // Handheld mode uses its own aspect ratio.
        view.setViewportAspectRatio(2184.0 / 1968);
        measure(view, 2184, 1968);
        assertSize("handheld", 2184, 1968, view);
    }

    @Test public void roundedPictureNeverOutgrowsTheScreenInFit() {
        StreamView view = new StreamView(RuntimeEnvironment.getApplication());
        for (int[] video : new int[][]{{1280, 720}, {1920, 1080}, {720, 1280}, {2560, 1600}}) {
            view.setDesiredAspectRatio((double) video[0] / video[1]);
            for (int w = 700; w < 2300; w += 7) for (int h = 700; h < 2300; h += 11) {
                measure(view, w, h);
                assertTrue(view.getMeasuredWidth() <= w && view.getMeasuredHeight() <= h);
            }
        }
    }

    @Test public void decoderIsSetUpWithTheSizeThatWasSent() {
        MediaCodecDecoderRenderer renderer = mock(MediaCodecDecoderRenderer.class, CALLS_REAL_METHODS);
        ReflectionHelpers.setField(renderer, "prefs", new PreferenceConfiguration());
        for (int[] sent : new int[][]{{1280, 720}, {720, 1280}, {1968, 2184}}) {
            // No codec exists in this test, so setup stops after recording the size.
            assertTrue(renderer.setup(MoonBridge.VIDEO_FORMAT_H264, sent[0], sent[1], 60) < 0);
            MediaFormat format = ReflectionHelpers.callInstanceMethod(renderer, "createBaseMediaFormat",
                    ReflectionHelpers.ClassParameter.from(String.class, "video/avc"));
            assertEquals(sent[0], format.getInteger(MediaFormat.KEY_WIDTH));
            assertEquals(sent[1], format.getInteger(MediaFormat.KEY_HEIGHT));
            assertEquals(sent[0], renderer.getSetupWidth());
            assertEquals(sent[1], renderer.getSetupHeight());
            assertNull(renderer.getDecodedFormat());
        }
    }

    private static Game launch(String resolution, boolean auto, boolean pad) {
        Application app = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(app);
        prefs.edit().putString("list_resolution", resolution)
                .putBoolean("checkbox_auto_orientation", auto).commit();
        new ArrowProfiles(app).setPadEnabled(pad);
        // Without an app ID the activity stops after it has chosen a size and orientation.
        return Robolectric.buildActivity(Game.class).create().get();
    }

    private static void assertRequest(Game game, int width, int height, int orientation) {
        assertEquals(width + "x" + height, ReflectionHelpers.getField(game, "displayWidth") + "x" +
                ReflectionHelpers.getField(game, "displayHeight"));
        assertEquals(orientation, game.getRequestedOrientation());
    }

    @Test @Config(qualifiers = "w984dp-h1092dp-port-xhdpi")
    public void gamepadLandscapeOnAnUprightFoldAsksForLandscapeVideo() {
        assertRequest(launch("1280x720", true, true), 1280, 720, ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE);
    }

    @Test @Config(qualifiers = "w984dp-h1092dp-port-xhdpi")
    public void otherUprightFoldRequestsAreUnchanged() {
        assertRequest(launch("1280x720", true, false), 720, 1280, ActivityInfo.SCREEN_ORIENTATION_FULL_USER);
        assertRequest(launch("1280x720", false, true), 1280, 720, ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE);
        assertRequest(launch("2184x1968", true, true), 1968, 2184, ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
    }

    @Test @Config(qualifiers = "w411dp-h960dp-port-xhdpi")
    public void coverScreenPortraitStillAsksForPortraitVideo() {
        assertRequest(launch("1280x720", true, true), 720, 1280, ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT);
    }
}
