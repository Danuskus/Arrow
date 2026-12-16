package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import com.limelight.BuildConfig;
import com.limelight.R;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Scanner;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w390dp-h800dp-port-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class,com.limelight.shadows.ShadowGameManager.class})
public class ArrowReleaseChecklistTest {
    private static View tagged(Activity a, String tag) {
        View v=a.getWindow().getDecorView().findViewWithTag(tag);
        assertNotNull(tag,v);
        return v;
    }

    @Test public void releaseHasMatchingVersionUniqueStepsAndExpectations() throws Exception {
        Activity a=Robolectric.buildActivity(ArrowReleaseChecklist.class).setup().get();
        try(InputStream file=a.getAssets().open("arrow-tests.json"); Scanner s=new Scanner(file,"UTF-8").useDelimiter("\\A")) {
            JSONObject form=new JSONObject(s.next());
            assertEquals(BuildConfig.VERSION_NAME,form.getString("version"));
            JSONArray checks=form.getJSONArray("checks");
            assertTrue(checks.length()>0);
            HashSet<String> ids=new HashSet<>();
            for (int i=0;i<checks.length();i++) {
                JSONObject item=checks.getJSONObject(i);
                assertTrue(ids.add(item.getString("id")));
                assertFalse(item.getString("title").isEmpty());
                assertTrue(item.getJSONArray("steps").length()>0);
                assertFalse(item.getString("expect").isEmpty());
            }
        }
        assertEquals(ArrowStyle.TILE,a.getColor(R.color.ar_plum));
        assertEquals(ArrowStyle.ACCENT,a.getColor(R.color.profileAccent));
        assertEquals(ArrowStyle.TEXT,a.getColor(R.color.ar_text));
        assertEquals(ArrowStyle.MUTED,a.getColor(R.color.ar_muted));
        assertEquals(ArrowStyle.BG,a.getColor(R.color.ar_background));
        assertEquals(ArrowStyle.SURFACE,a.getColor(R.color.ar_surface));
        assertEquals(ArrowStyle.SELECTED,a.getColor(R.color.ar_selected));
        a.finish();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void localProgressSurvivesRestartReviewCopiesOnlyOnTapAndResetConfirms() throws Exception {
        ActivityController<ArrowReleaseChecklist> ctrl=Robolectric.buildActivity(ArrowReleaseChecklist.class).setup().visible();
        Activity a=ctrl.get();
        ClipboardManager clipboard=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.clearPrimaryClip();
        tagged(a,"answer-Pass").performClick();
        tagged(a,"next").performClick();
        tagged(a,"answer-Issue").performClick();
        ((EditText)tagged(a,"note")).setText("Left column is missing");
        ctrl.recreate();
        a=ctrl.get();
        assertTrue(tagged(a,"answer-Issue").isSelected());
        assertEquals("Left column is missing",((EditText)tagged(a,"note")).getText().toString());
        tagged(a,"next").performClick();
        ArrowTestRender.render(a.findViewById(android.R.id.content),390,800,"checklist");
        tagged(a,"answer-Skip").performClick();
        tagged(a,"results").performClick();
        ((EditText)tagged(a,"observations")).setText(" Call during rotation ");
        ctrl.recreate();
        a=ctrl.get();
        assertEquals(" Call during rotation ",((EditText)tagged(a,"observations")).getText().toString());
        assertFalse(clipboard.hasPrimaryClip());
        assertFalse(tagged(a,"copied").isShown());
        tagged(a,"copy").performClick();
        String report=clipboard.getPrimaryClip().getItemAt(0).getText().toString();
        assertTrue(tagged(a,"copied").isShown());
        ArrowTestRender.render(a.findViewById(android.R.id.content),390,800,"results");
        assertTrue(report.startsWith("ARROW "+BuildConfig.VERSION_NAME+"  |  TEST RESULTS\n"));
        assertTrue(report.endsWith("Unexpected observations\nCall during rotation"));
        tagged(a,"copy").performClick();
        assertEquals(report,clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        assertTrue(report.contains("Left column is missing"));
        assertTrue(report.contains("1 passed · 1 issue · 1 skipped"));
        assertTrue(report.contains("Pending"));
        tagged(a,"reset").performClick();
        AlertDialog alert=ShadowAlertDialog.getLatestAlertDialog();
        alert.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        tagged(a,"review-02").performClick();
        assertTrue(tagged(a,"answer-Issue").isSelected());
        tagged(a,"results").performClick();
        tagged(a,"reset").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(tagged(a,"answer-Pass").isSelected());
        tagged(a,"next").performClick();
        assertEquals("",((EditText)tagged(a,"note")).getText().toString());
        tagged(a,"results").performClick();
        assertEquals("",((EditText)tagged(a,"observations")).getText().toString());
        tagged(a,"copy").performClick();
        assertFalse(clipboard.getPrimaryClip().getItemAt(0).getText().toString().contains("Unexpected observations"));
        a.finish();
    }
}
