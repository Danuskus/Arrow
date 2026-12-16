package com.limelight.ui;

import androidx.preference.PreferenceCategory;

/** The public app uses the standard Diagnostics group with no tester actions. */
public final class BuildDiagnostics {
    private BuildDiagnostics() {}

    public static void addActions(PreferenceCategory group) {
        // All public diagnostic tools are defined in the shared preferences XML.
    }
}
