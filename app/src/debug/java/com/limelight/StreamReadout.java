package com.limelight;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.StreamConfiguration;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;
import com.limelight.ui.ArrowStreamMenu.Row;

import java.util.List;

/**
 * Tester build only. Shows the stream's sizes over the picture and stays on this phone.
 * It reads values that already exist about once a second, and only while it is visible.
 */
final class StreamReadout {
    interface Layout { boolean active(); }

    static final String TAG = "stream.readout";
    private static final long REFRESH_MS = 1000;

    private final Activity activity;
    private final PreferenceConfiguration prefs;
    private final NvConnection connection;
    private final MediaCodecDecoderRenderer decoder;
    private final View picture;
    private final ViewGroup root;
    private final Layout handheld;
    private final String profile;
    private final SharedPreferences saved;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::refresh;
    private final TextView view;
    private boolean running;

    StreamReadout(Activity activity, PreferenceConfiguration prefs, NvConnection connection,
                  MediaCodecDecoderRenderer decoder, View picture, ViewGroup root, Layout handheld) {
        this.activity = activity;
        this.prefs = prefs;
        this.connection = connection;
        this.decoder = decoder;
        this.picture = picture;
        this.root = root;
        this.handheld = handheld;
        // Settings are read once, when the stream starts.
        profile = ProfilesManager.getInstance().getActiveName();
        saved = activity.getSharedPreferences("arrow_stream_readout", Context.MODE_PRIVATE);
        view = new TextView(activity);
        view.setTag(TAG);
        view.setTextColor(Color.WHITE);
        view.setBackgroundColor(0xcc000000);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        int pad = Math.round(8 * activity.getResources().getDisplayMetrics().density);
        view.setPadding(pad, pad, pad, pad);
        view.setMaxWidth(Math.round(360 * activity.getResources().getDisplayMetrics().density));
        // Touches still reach the PC through the text.
        view.setClickable(false);
        view.setFocusable(false);
        view.setVisibility(View.GONE);
        FrameLayout.LayoutParams box = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        root.addView(view, box);
    }

    void start() {
        running = true;
        refresh();
    }

    void stop() {
        running = false;
        handler.removeCallbacks(tick);
    }

    boolean enabled() { return saved.getBoolean("visible", false); }

    void addRows(List<Row> rows, Runnable changed) {
        rows.add(new Row("readout", activity.getString(R.string.ar_readout), R.drawable.ar_stats, () -> {
            saved.edit().putBoolean("visible", !enabled()).apply();
            refresh();
            changed.run();
        }).state(enabled()));
        rows.add(new Row("readout_copy", activity.getString(R.string.ar_readout_copy), R.drawable.ar_clipboard_down, () -> {
            ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("Arrow resolution readout", read().toString()));
            Toast.makeText(activity, R.string.ar_readout_copied, Toast.LENGTH_SHORT).show();
        }));
    }

    private void refresh() {
        handler.removeCallbacks(tick);
        boolean show = running && enabled() &&
                !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode());
        view.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            // Folding can move the camera cutout to a different edge.
            WindowInsetsCompat window = ViewCompat.getRootWindowInsets(root);
            Insets cutout = window == null ? Insets.NONE : window.getInsets(WindowInsetsCompat.Type.displayCutout());
            FrameLayout.LayoutParams box = (FrameLayout.LayoutParams) view.getLayoutParams();
            if (box.topMargin != cutout.top || box.rightMargin != cutout.right) {
                box.topMargin = cutout.top;
                box.rightMargin = cutout.right;
                view.setLayoutParams(box);
            }
            String text = read().toString();
            if (!text.contentEquals(view.getText())) view.setText(text);
        }
        // Keep checking while enabled so the readout returns after picture in picture.
        if (running && enabled()) handler.postDelayed(tick, REFRESH_MS);
    }

    StreamFacts read() {
        StreamFacts facts = new StreamFacts();
        StreamConfiguration config = connection.getStreamConfiguration();
        facts.profile = profile;
        facts.savedWidth = prefs.width;
        facts.savedHeight = prefs.height;
        facts.fps = prefs.fps;
        facts.requestedWidth = config.getWidth();
        facts.requestedHeight = config.getHeight();
        facts.sentWidth = connection.getNegotiatedWidth();
        facts.sentHeight = connection.getNegotiatedHeight();
        facts.resumed = connection.getResumed();
        facts.bitrateKbps = config.getBitrate();
        facts.meteredBitrate = config.getBitrate() != prefs.bitrate && config.getBitrate() == prefs.meteredBitrate;
        facts.virtualDisplay = config.getVirtualDisplay();
        facts.virtualScale = config.getResolutionScaleFactor();

        facts.setupWidth = decoder.getSetupWidth();
        facts.setupHeight = decoder.getSetupHeight();
        facts.decoded = DecodedFrame.from(decoder.getDecodedFormat());
        facts.codec = codec(decoder.getActiveVideoFormat());

        facts.drawnWidth = picture.getWidth() * picture.getScaleX();
        facts.drawnHeight = picture.getHeight() * picture.getScaleY();
        // Zoom uses the top left corner as its pivot, so X and Y stay the picture's corner.
        facts.drawnX = picture.getX();
        facts.drawnY = picture.getY();
        facts.layout = handheld.active() ? "handheld layout" :
                prefs.videoScaleMode.name().toLowerCase(java.util.Locale.ROOT) + " layout";
        if (picture.getScaleX() != 1) facts.layout += " with zoom";

        WindowInsetsCompat window = ViewCompat.getRootWindowInsets(root);
        Insets bars = window == null ? Insets.NONE : window.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
        facts.areaWidth = root.getWidth() - bars.left - bars.right;
        facts.areaHeight = root.getHeight() - bars.top - bars.bottom;
        Display display = activity.getWindowManager().getDefaultDisplay();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            facts.panelWidth = display.getMode().getPhysicalWidth();
            facts.panelHeight = display.getMode().getPhysicalHeight();
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.graphics.Rect app = activity.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
            facts.appScreenWidth = app.width();
            facts.appScreenHeight = app.height();
        }
        return facts;
    }

    private static String codec(int format) {
        String name;
        if ((format & MoonBridge.VIDEO_FORMAT_MASK_H264) != 0) name = "H.264";
        else if ((format & MoonBridge.VIDEO_FORMAT_MASK_H265) != 0) name = "HEVC";
        else if ((format & MoonBridge.VIDEO_FORMAT_MASK_AV1) != 0) name = "AV1";
        else return "";
        return (format & MoonBridge.VIDEO_FORMAT_MASK_10BIT) != 0 ? name + " HDR" : name;
    }
}
