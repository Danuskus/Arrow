package com.limelight;

import android.app.Activity;
import android.app.Dialog;
import android.app.GameManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import androidx.test.core.app.ApplicationProvider;
import com.limelight.computers.ComputerManagerService;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.preferences.StreamSettings;
import com.limelight.ui.ArrowProfileMenu;
import com.limelight.ui.ArrowQuickControls;
import com.limelight.ui.ArrowToolbarSettings;
import com.limelight.utils.UiHelper;
import java.io.FileOutputStream;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Draws the same screens at the same sizes in every build, so two builds can be compared. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=33,shadows={com.limelight.shadows.ShadowMoonBridge.class,com.limelight.shadows.ShadowGameManager.class})
public class ArrowScreensTest {
    private static final Object[][] SIZES={
            {"unfolded","w832dp-h750dp-land-xhdpi",1f},{"folded","w411dp-h960dp-port-xhdpi",1f},
            {"landscape","w960dp-h411dp-land-xhdpi",1f},{"split","w400dp-h700dp-port-xhdpi",1f},
            {"large","w411dp-h960dp-port-xhdpi",1.5f}};
    private String size;

    @BeforeClass public static void quiet(){TestLogSuppressor.install();}
    @Before public void prepare(){
        Context app=ApplicationProvider.getApplicationContext();
        app.getSharedPreferences("GlPreferences",0).edit().putString("Renderer","Test").putString("Fingerprint",Build.FINGERPRINT).commit();
        org.robolectric.shadows.ShadowApplication shadow=Shadows.shadowOf((android.app.Application)app);
        shadow.setSystemService(Context.GAME_SERVICE,mock(GameManager.class));
        shadow.setComponentNameAndServiceForBindService(new android.content.ComponentName(app,ComputerManagerService.class),
                mock(ComputerManagerService.ComputerManagerBinder.class));
    }
    static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(300,java.util.concurrent.TimeUnit.MILLISECONDS);}
    static ComputerDetails pc(String name,ComputerDetails.State state,PairingManager.PairState paired,int running){
        ComputerDetails d=new ComputerDetails();
        d.name=name;d.uuid=name;d.state=state;d.pairState=paired;d.runningGameId=running;
        d.activeAddress=new ComputerDetails.AddressTuple("192.168.1.20",47989);
        return d;
    }
    static void fill(PcView v){
        for(ComputerDetails d:new ComputerDetails[]{
                pc("DESKTOP-ARIA",ComputerDetails.State.ONLINE,PairingManager.PairState.PAIRED,3),
                pc("Living room",ComputerDetails.State.ONLINE,PairingManager.PairState.NOT_PAIRED,0),
                pc("Old laptop with a long name",ComputerDetails.State.OFFLINE,PairingManager.PairState.PAIRED,0),
                pc("Studio",ComputerDetails.State.UNKNOWN,null,0)})
            ReflectionHelpers.callInstanceMethod(v,"updateComputer",ReflectionHelpers.ClassParameter.from(ComputerDetails.class,d));
        idle();
    }
    private void save(View v,String name) throws Exception {
        Bitmap b=Bitmap.createBitmap(Math.max(1,v.getWidth()),Math.max(1,v.getHeight()),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(0xff120d12);v.draw(c);
        try(FileOutputStream f=new FileOutputStream("build/screens-"+name+"-"+size+".png")){b.compress(Bitmap.CompressFormat.PNG,100,f);}
    }
    private void screen(Activity a,String name) throws Exception {
        idle();
        View v=a.findViewById(android.R.id.content);
        v.measure(exact(v.getResources().getDisplayMetrics().widthPixels),exact(v.getResources().getDisplayMetrics().heightPixels));
        v.layout(0,0,v.getMeasuredWidth(),v.getMeasuredHeight());idle();
        save(v,name);
    }
    private static int exact(int n){return View.MeasureSpec.makeMeasureSpec(n,View.MeasureSpec.EXACTLY);}
    private void dialog(String name) throws Exception {
        idle();
        Dialog d=ShadowDialog.getLatestDialog();
        View v=d.getWindow().getDecorView();
        android.util.DisplayMetrics m=v.getResources().getDisplayMetrics();
        int w=(int)Math.min(m.widthPixels*.92f,560*m.density);
        v.measure(exact(w),View.MeasureSpec.makeMeasureSpec((int)(m.heightPixels*.94f),View.MeasureSpec.AT_MOST));
        v.layout(0,0,v.getMeasuredWidth(),v.getMeasuredHeight());idle();
        save(v,name);
        d.dismiss();idle();
    }
    private interface Work {void run() throws Exception;}
    private void everySize(Work w) throws Exception {
        for(Object[] s:SIZES){
            size=(String)s[0];
            RuntimeEnvironment.setQualifiers((String)s[1]);RuntimeEnvironment.setFontScale((float)s[2]);
            w.run();
        }
        RuntimeEnvironment.setFontScale(1);
    }

    @Test public void pcList() throws Exception {
        everySize(()->{
            ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
            screen(c.get(),"pcs-empty");
            fill(c.get());screen(c.get(),"pcs");
            c.close();
        });
    }
    @Test public void settings() throws Exception {
        everySize(()->{
            ActivityController<StreamSettings> c=Robolectric.buildActivity(StreamSettings.class).setup().visible();
            screen(c.get(),"settings");
            View row=c.get().findViewById(android.R.id.content).findViewWithTag("category_connection_settings");
            row.performClick();screen(c.get(),"settings-group");
            ((EditText)c.get().findViewById(android.R.id.content).findViewWithTag("settings-search")).setText("mouse");
            screen(c.get(),"settings-search");
            c.close();
        });
    }
    @Test public void streamMenuAndToolbar() throws Exception {
        everySize(()->{
            Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            a.setTheme(R.style.StreamTheme);
            Game game=mock(Game.class);
            when(game.streamReady()).thenReturn(true);when(game.displayModeAllowed(anyInt())).thenReturn(true);
            when(game.menuState("gamepad")).thenReturn(true);
            when(game.menuBlockReason("cover")).thenReturn(R.string.ar_nocover);
            GameMenu menu=new GameMenu(game,a);
            menu.showMenu(null);idle();
            View panel=ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("menu.panel");
            save(panel,"menu-controls");
            panel.findViewWithTag("tab.session").performClick();idle();
            save(panel,"menu-session");
            View row=panel.findViewWithTag("tab.display");
            row.setFocusableInTouchMode(true);row.requestFocus();idle();
            save(panel,"menu-focus");
            menu.hideMenu();
            FrameLayout video=new FrameLayout(a);video.setBackgroundColor(0xff30303a);
            ArrowToolbarSettings bar=new ArrowToolbarSettings(a);
            for(String s:new String[]{"zoom","mouse","profiles"})bar.setVisible(s,true);
            ArrowQuickControls strip=new ArrowQuickControls(a);
            video.addView(strip,new FrameLayout.LayoutParams(-2,-2));
            a.setContentView(video);idle();
            strip.mark("gamepad",true);idle();
            save(strip,"toolbar");
            strip.openSettings();dialog("toolbar-options");
            a.finish();
        });
    }
    @Test public void profilesAndConfirmations() throws Exception {
        everySize(()->{
            Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            a.setTheme(R.style.StreamTheme);
            com.limelight.ui.ArrowTestRender.sampleProfiles(a);
            new ArrowProfileMenu(a,()->{}).show(()->{});
            View root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
            idle();
            View edit=find(root,"Edit Desk");
            dialog("profiles");
            new ArrowProfileMenu(a,()->{}).show(()->{});idle();
            find(ShadowDialog.getLatestDialog().getWindow().getDecorView(),"Edit Desk").performClick();
            assertNotNull(edit);
            dialog("profile-edit");
            UiHelper.displayQuitConfirmationDialog(a,()->{},()->{});dialog("quit");
            a.finish();
        });
    }
    /** Works in Build 28 too, where the choices are two radio buttons. */
    @Test public void newProfile() throws Exception {
        everySize(()->{
            Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            a.setTheme(R.style.StreamTheme);
            for(String start:new String[]{"HANDHELD","FULLSCREEN","DESKTOP","CUSTOM"}){
                new ArrowProfileMenu(a,()->{}).show(()->{});idle();
                View picker=ShadowDialog.getLatestDialog().getWindow().getDecorView();
                clickText(picker,"New profile");idle();
                View card=ShadowDialog.getLatestDialog().getWindow().getDecorView().findViewWithTag("start."+start);
                if(card==null && !start.equals("HANDHELD"))break;
                if(card!=null)card.performClick();
                dialog("new-"+start.toLowerCase(java.util.Locale.ROOT));
            }
            a.finish();
        });
    }
    private static boolean clickText(View v,String text){
        if(v instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView)v).getText()) && v.isClickable())return v.performClick();
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(clickText(((ViewGroup)v).getChildAt(i),text))return true;
        return false;
    }
    @Test public void editorAndTry() throws Exception {
        everySize(()->{
            Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            a.setTheme(R.style.StreamTheme);
            com.limelight.preferences.PreferenceConfiguration.readPreferences(a);
            com.limelight.ui.ArrowTestRender.sampleProfiles(a);
            android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();
            new com.limelight.ui.ArrowLayoutEditor(a,false,m.widthPixels,m.heightPixels,m.density,()->{}).show(()->{});idle();
            Dialog d=ShadowDialog.getLatestDialog();
            d.getWindow().setLayout(m.widthPixels,m.heightPixels);idle();
            View root=d.getWindow().getDecorView();
            save(root,"editor");
            root.findViewWithTag("try").performClick();idle();
            save(root,"try");
            d.dismiss();idle();
            a.finish();
        });
    }
    @Test public void lists() throws Exception {
        Context app=ApplicationProvider.getApplicationContext();
        com.limelight.profiles.ProfilesManager all=com.limelight.profiles.ProfilesManager.getInstance();
        all.load(app);
        java.util.UUID desk=java.util.UUID.randomUUID();
        for(String n:new String[]{"Desk 4K","Travel with a slow connection"})
            all.add(new com.limelight.profiles.SettingsProfile(n.startsWith("Desk")?desk:java.util.UUID.randomUUID(),n,
                    System.currentTimeMillis()-7200000,System.currentTimeMillis()-7200000,new java.util.HashMap<>()));
        all.setActive(desk);
        everySize(()->{
            ActivityController<ProfilesActivity> c=Robolectric.buildActivity(ProfilesActivity.class).setup().visible();
            screen(c.get(),"stream-profiles");c.close();
            ActivityController<AppView> v=Robolectric.buildActivity(AppView.class,new android.content.Intent(app,AppView.class)
                    .putExtra("UUID","x").putExtra("Name","DESKTOP-ARIA")).setup().visible();
            screen(v.get(),"apps");v.close();
        });
        all.setActive(null);
    }
    static View find(View v,String name){
        if(name.contentEquals(String.valueOf(v.getContentDescription())))return v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            View f=find(((ViewGroup)v).getChildAt(i),name);if(f!=null)return f;
        }
        return null;
    }
}
