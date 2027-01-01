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
            JSONArray groups=form.getJSONArray("groups");
            assertTrue(groups.length()>0);
            HashSet<String> ids=new HashSet<>();
            for (int g=0;g<groups.length();g++) for (int i=0;i<groups.getJSONObject(g).getJSONArray("checks").length();i++) {
                JSONObject item=groups.getJSONObject(g).getJSONArray("checks").getJSONObject(i);
                assertTrue(java.util.Arrays.asList("Folded","Unfolded","Both","N/A").contains(item.getString("screen")));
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

    private static String text(Activity a,String tag){return ((android.widget.TextView)tagged(a,tag)).getText().toString();}
    private static String copied(Activity a){
        return ((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).getPrimaryClip().getItemAt(0).getText().toString();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void progressSurvivesRestartAndOneTapCopiesTheLatestAnswers() throws Exception {
        android.content.SharedPreferences older=org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("release_tests_1.1.0-a1",0);
        older.edit().putString("status_01","Pass").commit();
        ActivityController<ArrowReleaseChecklist> ctrl=Robolectric.buildActivity(ArrowReleaseChecklist.class).setup().visible();
        Activity a=ctrl.get();
        ClipboardManager clipboard=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.clearPrimaryClip();
        ArrowTestRender.render(a.findViewById(android.R.id.content),390,800,"checklist");
        tagged(a,"answer-Pass").performClick();
        tagged(a,"next").performClick();
        tagged(a,"answer-Issue").performClick();
        tagged(a,"screen-Folded").performClick();
        ((EditText)tagged(a,"note")).setText("Left column is missing");
        ctrl.recreate();
        a=ctrl.get();
        assertTrue(tagged(a,"answer-Issue").isSelected());
        assertTrue(tagged(a,"screen-Folded").isSelected());
        assertEquals("Left column is missing",((EditText)tagged(a,"note")).getText().toString());
        tagged(a,"next").performClick();
        tagged(a,"answer-Skip").performClick();
        tagged(a,"answer-Skip").performClick();
        assertFalse(tagged(a,"answer-Skip").isSelected());
        tagged(a,"answer-Skip").performClick();
        tagged(a,"results").performClick();
        ((EditText)tagged(a,"observations")).setText(" Call during rotation ");
        ctrl.recreate();
        a=ctrl.get();
        assertFalse(clipboard.hasPrimaryClip());
        assertFalse(tagged(a,"copied").isShown());
        assertEquals("Copy Arrow Stable results",text(a,"copy"));
        tagged(a,"copy").performClick();
        String report=copied(a);
        assertEquals(text(a,"report"),report);
        assertEquals("Arrow Stable · Build "+BuildConfig.VERSION_CODE+" copied. Paste it into your message.",text(a,"copied"));
        ArrowTestRender.render(a.findViewById(android.R.id.content),390,800,"results");
        ArrowTestRender.render(a.findViewById(android.R.id.content),800,360,"results-landscape");
        assertTrue(tagged(a,"copy").isShown());
        assertTrue(report,report.startsWith("Arrow Stable results\nArrow "+BuildConfig.VERSION_NAME+" · Build "+BuildConfig.VERSION_CODE+"\n"));
        assertTrue(report.contains(android.os.Build.MODEL+" · Android "+android.os.Build.VERSION.RELEASE));
        assertTrue(report.contains("1 passed · 1 issue · 1 skipped · "));
        assertTrue(report.contains("· Issue · Folded\n   Left column is missing"));
        assertTrue(report.endsWith("Anything else\nCall during rotation"));
        // An edit withdraws the confirmation. The next tap has the edit.
        ((EditText)tagged(a,"observations")).setText("Changed");
        assertFalse(tagged(a,"copied").isShown());
        assertEquals(report,copied(a));
        tagged(a,"copy").performClick();
        assertTrue(copied(a).endsWith("Anything else\nChanged"));

        tagged(a,"reset").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        tagged(a,"review-02").performClick();
        assertTrue(tagged(a,"answer-Issue").isSelected());
        tagged(a,"results").performClick();
        tagged(a,"reset").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse(tagged(a,"answer-Pass").isSelected());
        tagged(a,"results").performClick();
        tagged(a,"copy").performClick();
        assertTrue(copied(a).contains("0 passed · 0 issues · 0 skipped"));
        assertFalse(copied(a).contains("Left column"));
        assertEquals("Pass",older.getString("status_01",null));
        a.finish();
    }

    /** Android can refuse the clipboard, for example under a device policy. */
    public static class Refused extends android.content.ContextWrapper {
        Refused(Context base){super(base);}
        @Override public Object getSystemService(String name){
            if(Context.CLIPBOARD_SERVICE.equals(name))return null;
            return super.getSystemService(name);
        }
    }
    @Test public void refusedClipboardSelectsTheReportAndNeverClaimsSuccess(){
        ActivityController<ArrowReleaseChecklist> ctrl=Robolectric.buildActivity(ArrowReleaseChecklist.class).setup().visible();
        Activity a=ctrl.get();
        tagged(a,"results").performClick();
        android.content.Context base=a.getBaseContext();
        org.robolectric.util.ReflectionHelpers.setField(android.content.ContextWrapper.class,a,"mBase",new Refused(base));
        tagged(a,"copy").performClick();
        EditText report=(EditText)tagged(a,"report");
        assertEquals(0,report.getSelectionStart());assertEquals(report.length(),report.getSelectionEnd());
        assertTrue(text(a,"copied").contains("blocked copying"));
        assertFalse(text(a,"copied").contains("copied."));
        a.finish();
    }
}
