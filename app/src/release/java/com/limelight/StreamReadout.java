package com.limelight;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.nvstream.NvConnection;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.ArrowStreamMenu.Row;

import java.util.List;

/** The public app has no resolution readout. */
final class StreamReadout {
    interface Layout { boolean active(); }

    StreamReadout(Activity activity, PreferenceConfiguration prefs, NvConnection connection,
                  MediaCodecDecoderRenderer decoder, View picture, ViewGroup root, Layout handheld) {}
    void start() {}
    void stop() {}
    void addRows(List<Row> rows, Runnable changed) {}
}
