package com.limelight.ui;

import android.content.Intent;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import com.limelight.R;

/** Only development builds have a local release checklist. */
public final class BuildDiagnostics {
    private BuildDiagnostics() {}

    public static void addActions(PreferenceCategory group) {
        if (group.findPreference("arrow_checklist") != null) return;
        Preference checklist = new Preference(group.getContext());
        checklist.setKey("arrow_checklist");
        checklist.setPersistent(false);
        checklist.setTitle(R.string.arrow_checklist);
        checklist.setSummary(R.string.arrow_checklist_hint);
        checklist.setOrder(-1);
        checklist.setIconSpaceReserved(false);
        checklist.setIntent(new Intent(group.getContext(),ArrowReleaseChecklist.class));
        group.addPreference(checklist);
    }
}
