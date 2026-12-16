package com.limelight.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;

import com.limelight.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w390dp-h800dp-port-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class,com.limelight.shadows.ShadowGameManager.class})
public class ArrowTutorialTest {
    private ActivityController<ArrowTutorialActivity> open() {
        return Robolectric.buildActivity(ArrowTutorialActivity.class).setup().visible();
    }

    private View view(Activity a,String tag) {
        View v=a.getWindow().getDecorView().findViewWithTag("tour-"+tag);
        assertNotNull(tag,v);
        return v;
    }
    private void click(Activity a,String tag) {
        assertTrue(view(a,tag).performClick());
        idle();
    }
    private void idle() {Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private void touch(View v,int action,float x,float y) {
        MotionEvent e=MotionEvent.obtain(100,120,action,x,y,0);
        try {assertTrue(v.dispatchTouchEvent(e));} finally {e.recycle();}
    }
    private void render(Activity a,int w,int h,String name) throws Exception {
        ArrowTestRender.render(a.findViewById(android.R.id.content),w,h,name);
        for (String id : new String[]{"skip","next"}) {
            View v=view(a,id);
            int[] loc=new int[2];v.getLocationInWindow(loc);
            assertTrue(v.isShown());
            assertTrue(loc[0]>=0 && loc[0]+v.getWidth()<=w);
            assertTrue(loc[1]>=0 && loc[1]+v.getHeight()<=h);
        }
    }
    @Test public void freshLauncherOnlyAndRepeatedOffersDoNotStack() throws Exception {
        Activity first=Robolectric.buildActivity(Activity.class).setup().get();
        Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        first.setIntent(launch);
        PackageInfo info=first.getPackageManager().getPackageInfo(first.getPackageName(),0);
        info.firstInstallTime=1100;
        info.lastUpdateTime=2200;
        Shadows.shadowOf(first.getPackageManager()).installPackage(info);
        assertFalse(ArrowTutorialActivity.shouldOffer(first,""));
        info.lastUpdateTime=1100;
        Shadows.shadowOf(first.getPackageManager()).installPackage(info);
        assertFalse(ArrowTutorialActivity.shouldOffer(first,"existing"));
        first.setIntent(new Intent(Intent.ACTION_VIEW));
        assertFalse(ArrowTutorialActivity.shouldOffer(first,""));
        first.setIntent(new Intent(launch).putExtra("hostname","stub"));
        assertFalse(ArrowTutorialActivity.shouldOffer(first,""));
        first.setIntent(launch);
        assertTrue(ArrowTutorialActivity.shouldOffer(first,""));
        ArrowTutorialActivity.offer(first);
        ArrowTutorialActivity.offer(first);
        assertFalse(ArrowTutorialActivity.shouldOffer(first,""));
        assertEquals(ArrowTutorialActivity.class.getName(),Shadows.shadowOf(first).getNextStartedActivity().getComponent().getClassName());
        assertNull(Shadows.shadowOf(first).getNextStartedActivity());
        first.finish();
    }

    @Test public void existingControlProfilesProtectRestoredInstalls() {
        Activity first=Robolectric.buildActivity(Activity.class).setup().get();
        first.setIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER));
        new ArrowProfiles(first);
        assertFalse(ArrowTutorialActivity.shouldOffer(first,""));
        first.finish();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void rendersEveryPageAndReplaysAfterSkipAndCompletion() throws Exception {
        ActivityController<ArrowTutorialActivity> ctrl=open();
        Activity a=ctrl.get();
        SharedPreferences history=a.getSharedPreferences("arrow_tutorial",0);
        int[] titles={R.string.tour_welcome,R.string.tour_toolbar,R.string.tour_profiles,
                R.string.tour_displays,R.string.tour_end};
        String[] names={"tutorial","practice","personalize","displays","leaving"};
        for(int i=0;i<5;i++) {
            assertEquals(a.getString(titles[i]),((TextView)view(a,"heading")).getText());
            render(a,390,800,names[i]);
            if(i==3) assertEquals(View.GONE,view(a,"cover").getVisibility());
            click(a,"next");
        }
        assertTrue(a.isFinishing());
        assertEquals("complete",history.getString("visit",null));
        ctrl.close();
        ctrl=open();
        a=ctrl.get();
        assertEquals(a.getString(titles[0]),((TextView)view(a,"heading")).getText());
        click(a,"next");
        click(a,"skip");
        assertTrue(a.isFinishing());
        assertEquals("skipped",history.getString("visit",null));
        ctrl.close();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void realGripGesturesStayLocalAcrossRecreationAndExampleNavigation() throws Exception {
        ActivityController<ArrowTutorialActivity> ctrl=open();
        ArrowTutorialActivity a=ctrl.get();
        SharedPreferences live=a.getSharedPreferences("arrow_quick_controls",0);
        live.edit().putBoolean("collapsed",true).putFloat("x",.32f).putFloat("y",.8f).commit();
        Map<String,?> original=new HashMap<>(live.getAll());
        assertFalse(ArrowProfiles.hasSavedProfiles(a));
        click(a,"next");
        render(a,390,800,"practice-start");
        View handle=a.findViewById(R.id.arrow_control_handle);
        View bar=(View)handle.getParent();
        float x=bar.getX();
        touch(handle,0,12,12);
        touch(handle,2,62,30);
        touch(handle,1,62,30);
        idle();
        assertEquals(x+50,bar.getX(),1);
        touch(handle,0,12,12);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getLongPressTimeout()+10));
        touch(handle,1,12,12);
        idle();
        assertFalse(a.findViewById(R.id.arrow_menu).isShown());
        ctrl.recreate();
        a=ctrl.get();
        render(a,390,800,"practice-collapsed");
        assertFalse(a.findViewById(R.id.arrow_menu).isShown());
        handle=a.findViewById(R.id.arrow_control_handle);
        touch(handle,0,12,12);
        touch(handle,1,12,12);
        idle();
        assertTrue(a.findViewById(R.id.arrow_menu).isShown());
        assertEquals(x+50,((View)handle.getParent()).getX(),1);
        a.findViewById(R.id.arrow_menu).performClick();
        for(int i=0;i<4;i++) {
            click(a,"tab-"+i);
            assertTrue(view(a,"tab-"+i).isSelected());
        }
        ctrl.recreate();
        a=ctrl.get();
        assertTrue(view(a,"tab-3").isSelected());
        render(a,390,800,"practice-menu");
        a.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(a.findViewById(R.id.arrow_settings).isShown());
        a.findViewById(R.id.arrow_settings).performClick();
        assertTrue(view(a,"example").isShown());
        click(a,"close");
        click(a,"next");
        click(a,"back");
        assertEquals(original,live.getAll());
        assertFalse(ArrowProfiles.hasSavedProfiles(a));
        assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        ctrl.close();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers="w320dp-h600dp-port-mdpi")
    public void largerTypeAndCoverTipStillLeaveSkipAndNextOnScreen() throws Exception {
        org.robolectric.RuntimeEnvironment.setFontScale(1.45f);
        ActivityController<ArrowTutorialActivity> ctrl=open();
        ArrowTutorialActivity a=ctrl.get();
        for(int i=0;i<5;i++) {
            if(i==3) {
                ArrowTutorialPage page=org.robolectric.util.ReflectionHelpers.getField(a,"page");
                page.showCover(true);
                assertEquals(View.VISIBLE,view(a,"cover").getVisibility());
            }
            render(a,320,600,"tour-large-"+i);
            click(a,"next");
        }
        ctrl.close();
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers="w820dp-h390dp-land-mdpi")
    public void wideAndNarrowWindowsKeepAllNavigationReachable() throws Exception {
        ActivityController<ArrowTutorialActivity> ctrl=open();
        ArrowTutorialActivity a=ctrl.get();
        render(a,820,360,"tutorial-wide");
        click(a,"next");
        render(a,820,360,"practice-wide");
        render(a,320,440,"practice-small");
        View handle=a.findViewById(R.id.arrow_control_handle);
        assertTrue(handle.getWidth()>=48);
        touch(handle,0,16,16);
        ((View)handle.getParent()).onWindowFocusChanged(false);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertTrue(a.findViewById(R.id.arrow_menu).isShown());
        click(a,"back");
        a.getOnBackPressedDispatcher().onBackPressed();
        assertTrue(a.isFinishing());
        ctrl.close();
    }
}
