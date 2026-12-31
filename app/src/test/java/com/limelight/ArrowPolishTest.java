package com.limelight;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import android.widget.TextView;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.limelight.computers.ComputerManagerService;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.preferences.StreamSettings;
import com.limelight.ui.ArrowPcState;
import com.limelight.ui.ArrowProfileMenu;
import com.limelight.ui.ArrowTestRender;
import com.limelight.utils.LocalNetwork;
import com.limelight.utils.UiHelper;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** What the calmer screens promise: words for every state, a place that survives a fold, and reach without touch. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=33,qualifiers="w411dp-h700dp-port-xhdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class,com.limelight.shadows.ShadowGameManager.class})
public class ArrowPolishTest {
    private static final ComputerDetails.State ON=ComputerDetails.State.ONLINE;
    private static final PairingManager.PairState PAIRED=PairingManager.PairState.PAIRED;

    @Before public void prepare(){
        TestLogSuppressor.install();
        new ArrowScreensTest().prepare();
        LocalNetwork.initialize(ApplicationProvider.getApplicationContext());
    }
    @After public void reset(){
        RuntimeEnvironment.setFontScale(1);
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true);
    }
    private static void idle(){ArrowScreensTest.idle();}
    private static void keys(){InstrumentationRegistry.getInstrumentation().setInTouchMode(false);}
    private static GridView grid(PcView v){return v.findViewById(R.id.fragmentView);}
    private static void press(View v,int code){
        v.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        v.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));idle();
    }
    private static void add(PcView v,ComputerDetails d){
        ReflectionHelpers.callInstanceMethod(v,"updateComputer",ReflectionHelpers.ClassParameter.from(ComputerDetails.class,d));
    }

    @Test public void everyPcStateHasWordsAndAnHonestAction(){
        Object[][] cases={
                {ON,PAIRED,0,ArrowPcState.READY},{ON,PAIRED,4,ArrowPcState.RUNNING},
                {ON,PairingManager.PairState.NOT_PAIRED,0,ArrowPcState.UNPAIRED},{ON,null,0,ArrowPcState.UNPAIRED},
                {ComputerDetails.State.OFFLINE,PAIRED,4,ArrowPcState.OFFLINE},
                {ComputerDetails.State.UNKNOWN,PAIRED,0,ArrowPcState.CHECKING},{null,null,0,ArrowPcState.CHECKING}};
        for(Object[] c:cases)
            assertEquals(c[3],ArrowPcState.of(ArrowScreensTest.pc("a",(ComputerDetails.State)c[0],(PairingManager.PairState)c[1],(int)c[2])));
    }

    @Test @Config(qualifiers="w832dp-h900dp-land-mdpi")
    public void longPcNamesLeaveRoomForTheNextRowAtLargeText(){
        RuntimeEnvironment.setFontScale(1.5f);
        ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView v=c.get();
        add(v,ArrowScreensTest.pc("A very long desktop computer name",ON,PAIRED,1));
        add(v,ArrowScreensTest.pc("B",ON,PAIRED,0));
        add(v,ArrowScreensTest.pc("C",ON,PAIRED,0));
        idle();
        GridView list=grid(v);
        assertEquals(2,list.getNumColumns());
        View first=list.getChildAt(0),next=list.getChildAt(2);
        assertTrue("first bottom "+first.getBottom()+", next top "+next.getTop(),
                next.getTop()>=first.getBottom()+list.getVerticalSpacing());
        c.close();
    }

    @Test public void cardsDoWhatTheySay(){
        ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView v=c.get();
        ArrowScreensTest.fill(v);
        ReflectionHelpers.setField(v,"managerBinder",mock(ComputerManagerService.ComputerManagerBinder.class));
        GridView list=grid(v);
        int[] menus={0};
        list.setOnCreateContextMenuListener((menu,view,info)->menus[0]++);
        String[] said={"DESKTOP-ARIA, Online · App running. Open","Living room, Online · Not paired. Pair",
                "Old laptop with a long name, Offline. Options","Studio, Checking…. Options"};
        for(int i=0;i<4;i++)assertEquals(said[i],list.getChildAt(i).getContentDescription().toString());

        list.performItemClick(list.getChildAt(0),0,0);idle();
        assertEquals(AppView.class.getName(),Shadows.shadowOf(v).getNextStartedActivity().getComponent().getClassName());
        for(int i=2;i<4;i++){
            list.performItemClick(list.getChildAt(i),i,i);idle();
            assertEquals("no PC is contacted while it can't answer",i-1,menus[0]);
            assertNull(Shadows.shadowOf(v).getNextStartedActivity());
        }
        // The dots open the same menu for a PC whose tap does something else.
        View more=list.getChildAt(0).findViewById(R.id.pc_more);
        assertEquals("More options for DESKTOP-ARIA",more.getContentDescription().toString());
        assertTrue(more.performClick());idle();
        assertEquals(3,menus[0]);
        assertNull(Shadows.shadowOf(v).getNextStartedActivity());
        c.close();
    }
    @Test public void aKeyboardOrControllerReachesTheSameMenu(){
        keys();
        ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView v=c.get();
        ArrowScreensTest.fill(v);
        ReflectionHelpers.setField(v,"managerBinder",mock(ComputerManagerService.ComputerManagerBinder.class));
        GridView list=grid(v);
        int[] menus={0};
        list.setOnCreateContextMenuListener((menu,view,info)->menus[0]++);
        list.requestFocus();list.setSelection(0);idle();
        press(list,KeyEvent.KEYCODE_MENU);press(list,KeyEvent.KEYCODE_BUTTON_X);
        assertEquals(2,menus[0]);
        assertNull(Shadows.shadowOf(v).getNextStartedActivity());
        press(list,KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals("center still opens the PC",AppView.class.getName(),
                Shadows.shadowOf(v).getNextStartedActivity().getComponent().getClassName());
        c.close();
    }

    private static PcView many(ActivityController<PcView> c){
        for(int i=10;i<30;i++)add(c.get(),ArrowScreensTest.pc("PC "+i,ON,PAIRED,0));
        idle();
        return c.get();
    }
    private static Configuration turned(PcView v){
        Configuration next=new Configuration(v.getResources().getConfiguration());
        next.orientation=Configuration.ORIENTATION_LANDSCAPE;
        return next;
    }
    @Test public void foldingKeepsTheScrolledPc(){
        ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView v=many(c);
        grid(v).setSelection(9);idle();
        assertEquals(9,grid(v).getFirstVisiblePosition());
        GridView old=grid(v);
        v.onConfigurationChanged(turned(v));idle();
        assertNotSame("the list is rebuilt",old,grid(v));
        assertEquals(9,grid(v).getFirstVisiblePosition());
        // A PC that joins above must not move the place.
        add(v,ArrowScreensTest.pc("A new one",ON,PAIRED,0));idle();
        grid(v).setSelection(5);idle();
        String at=((PcView.ComputerObject)grid(v).getItemAtPosition(grid(v).getFirstVisiblePosition())).details.name;
        v.onConfigurationChanged(turned(v));idle();
        assertEquals(at,((PcView.ComputerObject)grid(v).getItemAtPosition(grid(v).getFirstVisiblePosition())).details.name);
        c.close();
    }
    @Test public void foldingKeepsTheFocusedPc(){
        keys();
        ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView v=many(c);
        grid(v).requestFocus();grid(v).setSelection(12);idle();
        v.onConfigurationChanged(turned(v));idle();
        assertTrue(grid(v).isFocused());
        assertEquals(12,grid(v).getSelectedItemPosition());
        c.close();
    }

    @Test public void localNetworkChipShowsTheSettingAndLeadsToIt(){
        Context app=ApplicationProvider.getApplicationContext();
        ActivityController<PcView> c=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView v=c.get();
        TextView chip=v.findViewById(R.id.localOnly);
        assertEquals("Local network only · Off",chip.getText().toString());assertFalse(chip.isSelected());
        chip.performClick();
        assertFalse("looking never switches it",LocalNetwork.enabled());
        Intent next=Shadows.shadowOf(v).getNextStartedActivity();
        assertEquals(StreamSettings.class.getName(),next.getComponent().getClassName());
        ActivityController<StreamSettings> s=Robolectric.buildActivity(StreamSettings.class,next).setup().visible();
        layout(s.get());
        assertTrue(fragment(s.get()).findPreference(LocalNetwork.KEY).isShown());
        assertFalse(fragment(s.get()).findPreference("video_format").isShown());
        s.get().onBackPressed();
        assertFalse("Back shows the groups first",s.get().isFinishing());
        s.close();
        PreferenceManager.getDefaultSharedPreferences(app).edit().putBoolean(LocalNetwork.KEY,true).commit();
        c.pause().resume();
        assertEquals("Local network only · On",chip.getText().toString());assertTrue(chip.isSelected());
        c.close();
    }

    private static StreamSettings.SettingsFragment fragment(StreamSettings a){
        a.getSupportFragmentManager().executePendingTransactions();
        return (StreamSettings.SettingsFragment)a.getSupportFragmentManager().findFragmentById(R.id.stream_settings);
    }
    private static void layout(StreamSettings a){
        android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();
        layout(a,m.widthPixels,m.heightPixels);
    }
    private static void layout(StreamSettings a,int w,int h){
        View host=a.findViewById(R.id.stream_settings);
        fragment(a);
        // The window keeps its size here, so the page inside it changes. Android's own layout pass does the rest.
        host.getLayoutParams().width=w;host.getLayoutParams().height=h;
        for(int i=0;i<3;i++){host.requestLayout();idle();}
        assertEquals(w,host.getWidth());
    }
    private static String first(StreamSettings a){
        RecyclerView list=fragment(a).getListView();
        LinearLayoutManager m=(LinearLayoutManager)list.getLayoutManager();
        View row=m.findViewByPosition(m.findFirstVisibleItemPosition());
        return ((TextView)row.findViewById(android.R.id.title)).getText()+"@"+row.getTop();
    }

    @Test @Config(qualifiers="w832dp-h700dp-land-mdpi")
    public void settingsKeepThePageAndPlaceAcrossAFold(){
        ActivityController<StreamSettings> c=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings a=c.get();
        layout(a,832,700);
        // Nobody picked Video. It was simply open, and reading it is enough.
        fragment(a).getListView().scrollBy(0,420);idle();
        String place=first(a).split("@")[0];
        assertNotEquals("Video",place);
        layout(a,411,900);
        View panel=fragment(a).requireView();
        assertFalse(panel.findViewWithTag("category_video_settings").isShown());
        assertEquals(place,first(a).split("@")[0]);
        layout(a,832,700);
        assertEquals(place,first(a).split("@")[0]);
        // The phone's two screens differ in size, which rebuilds the whole page.
        ReflectionHelpers.callInstanceMethod(a,"reloadSettings");
        layout(a,411,900);
        assertNotSame(panel,fragment(a).requireView());
        assertEquals(place,first(a).split("@")[0]);
        // Another page starts at its top.
        a.onBackPressed();
        fragment(a).requireView().findViewWithTag("category_controls_settings").performClick();
        layout(a,411,900);
        assertEquals("Controls",first(a).split("@")[0]);
        c.close();
    }

    @Test @Config(qualifiers="w411dp-h900dp-port-mdpi")
    public void keysMoveIntoAPageAndBackToItsRow(){
        keys();
        ActivityController<StreamSettings> c=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings a=c.get();
        layout(a,411,900);
        View panel=fragment(a).requireView(),row=panel.findViewWithTag("category_connection_settings");
        assertTrue(row.requestFocus());
        press(row,KeyEvent.KEYCODE_DPAD_CENTER);
        layout(a,411,900);
        assertTrue("focus is in the page",fragment(a).getListView().hasFocus());
        a.onBackPressed();layout(a,411,900);
        assertTrue("and returns to the row it came from",row.isFocused());
        c.close();
    }

    private Dialog menu(Activity a,int width){
        Game game=mock(Game.class);
        when(game.streamReady()).thenReturn(true);when(game.displayModeAllowed(anyInt())).thenReturn(true);
        when(game.menuBlockReason("cover")).thenReturn(R.string.ar_nocover);
        new GameMenu(game,a).showMenu(null);idle();
        Dialog d=ShadowDialog.getLatestDialog();
        d.getWindow().setLayout(width,1300);idle();
        return d;
    }
    @Test public void menuKeepsItsTabNamesInLargeTextAndTellsTheWaysOutApart(){
        for(float scale:new float[]{1,1.5f}){
            RuntimeEnvironment.setFontScale(scale);
            Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            a.setTheme(R.style.StreamTheme);
            View root=menu(a,822).getWindow().getDecorView();
            for(String tab:new String[]{"controls","typing","display","session"}){
                ViewGroup t=root.findViewWithTag("tab."+tab);
                TextView name=(TextView)t.getChildAt(1);
                assertTrue(tab,name.isShown());
                assertEquals(tab+" is cut off",0,name.getLayout().getEllipsisCount(0));
                assertTrue(tab+" doesn't fit its height",name.getBottom()<=t.getHeight());
            }
            assertEquals("Disconnect. The app keeps running on the PC.",root.findViewWithTag("disconnect").getContentDescription().toString());
            assertEquals("Quit session. Closes the app on the PC.",root.findViewWithTag("quit").getContentDescription().toString());
            // Why something can't be used is worth reading.
            ViewGroup cover=root.findViewWithTag("row.cover");
            assertFalse(cover.isEnabled());assertEquals(1f,cover.getAlpha(),0);
            assertEquals(1f,((ViewGroup)cover.getChildAt(1)).getChildAt(1).getAlpha(),0);
            a.finish();
        }
    }

    /** Pixels that change when a view gets the focus of a keyboard or gamepad. */
    private static int outline(View v){
        Bitmap[] b=new Bitmap[2];
        for(int i=0;i<2;i++){
            if(i==1){v.setFocusableInTouchMode(true);assertTrue(v.requestFocus());}
            v.jumpDrawablesToCurrentState();
            b[i]=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
            v.getBackground().setBounds(0,0,v.getWidth(),v.getHeight());
            v.getBackground().draw(new Canvas(b[i]));
        }
        int n=0;
        for(int x=0;x<b[0].getWidth();x++)for(int y=0;y<b[0].getHeight();y++)if(b[0].getPixel(x,y)!=b[1].getPixel(x,y))n++;
        return n;
    }
    @Test public void focusIsVisibleOnEveryKindOfButton(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        a.setTheme(R.style.StreamTheme);
        View root=menu(a,822).getWindow().getDecorView();
        for(String tag:new String[]{"tab.controls","tab.display","row.gamepad","row.mouse","resume","disconnect","quit","close"})
            assertTrue(tag+" shows no focus",outline(root.findViewWithTag(tag))>200);
        a.finish();
    }

    @Test public void startupStarAndProfileInUseAreSeparate(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        a.setTheme(R.style.StreamTheme);
        ArrowTestRender.sampleProfiles(a);
        new ArrowProfileMenu(a,()->{}).show(()->{});idle();
        View root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
        TextView used=(TextView)ArrowScreensTest.find(root,"Use Desk, in use");
        TextView startup=(TextView)ArrowScreensTest.find(root,"Use My controls, startup profile");
        assertNull(used.getCompoundDrawablesRelative()[2]);assertTrue(used.isSelected());
        assertEquals("Desk  ·  In use",used.getText().toString());
        assertNotNull(startup.getCompoundDrawablesRelative()[2]);assertFalse(startup.isSelected());
        a.finish();
    }

    @Test public void confirmationsNameWhatTheyDo(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        a.setTheme(R.style.StreamTheme);
        int[] ran={0,0};
        UiHelper.displayQuitConfirmationDialog(a,()->ran[0]++,()->ran[1]++);idle();
        AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
        assertEquals("Quit session",d.getButton(-1).getText().toString());
        assertEquals("Cancel",d.getButton(-2).getText().toString());
        assertNotEquals("the one that ends something looks different",d.getButton(-1).getCurrentTextColor(),d.getButton(-2).getCurrentTextColor());
        d.getButton(-2).performClick();idle();
        assertArrayEquals(new int[]{0,1},ran);
        UiHelper.displayDeletePcConfirmationDialog(a,ArrowScreensTest.pc("Den",ON,PAIRED,0),()->ran[0]++,null);idle();
        d=ShadowAlertDialog.getLatestAlertDialog();
        assertEquals("Delete PC",d.getButton(-1).getText().toString());
        d.getButton(-1).performClick();idle();
        assertArrayEquals(new int[]{1,1},ran);
        a.finish();
    }

    /** Everything that can be pressed is named, large enough, and whole. */
    private static void audit(View v,View root,String where,List<String> bad){
        if(v.getVisibility()!=View.VISIBLE)return;
        float dp=v.getResources().getDisplayMetrics().density;
        if(v.isClickable() && v.hasOnClickListeners() && v.getWidth()>0){
            Rect r=new Rect(0,0,v.getWidth(),v.getHeight());
            ((ViewGroup)root).offsetDescendantRectToMyCoords(v,r);
            String name=v.getContentDescription()!=null?v.getContentDescription().toString():v instanceof TextView?((TextView)v).getText().toString():"";
            if(name.isEmpty() && v!=root)bad.add(where+": nameless "+v);
            if(v.getHeight()<43.5f*dp || v.getWidth()<39.5f*dp)bad.add(where+": small "+name+" "+v.getWidth()/dp+"x"+v.getHeight()/dp);
            if(r.left<0 || r.right>root.getWidth())bad.add(where+": outside "+name);
        }
        if(v instanceof TextView && ((TextView)v).getLayout()!=null && ((TextView)v).getText().length()>0){
            TextView t=(TextView)v;
            int need=t.getLayout().getHeight()+t.getCompoundPaddingTop()+t.getCompoundPaddingBottom();
            if(t.getMaxLines()>5 && need>t.getHeight()+1)bad.add(where+": cut text "+t.getText());
        }
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)audit(((ViewGroup)v).getChildAt(i),root,where,bad);
    }
    @Test public void nothingIsNamelessTinyOrCutAtAnySize(){
        List<String> bad=new ArrayList<>();
        Object[][] sizes={{"w832dp-h750dp-land-xhdpi",1f},{"w411dp-h960dp-port-xhdpi",1f},{"w960dp-h411dp-land-xhdpi",1f},
                {"w400dp-h700dp-port-xhdpi",1f},{"w320dp-h560dp-port-xhdpi",1f},{"w411dp-h960dp-port-xhdpi",1.5f},{"w320dp-h560dp-port-xhdpi",1.5f}};
        for(Object[] s:sizes){
            RuntimeEnvironment.setQualifiers((String)s[0]);RuntimeEnvironment.setFontScale((float)s[1]);
            String at=s[0]+" x"+s[1];
            ActivityController<PcView> pcs=Robolectric.buildActivity(PcView.class).setup().visible();
            ArrowScreensTest.fill(pcs.get());
            View root=pcs.get().findViewById(android.R.id.content);
            audit(root,root,at+" PCs",bad);
            pcs.close();
            Activity a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            a.setTheme(R.style.StreamTheme);
            Dialog d=menu(a,-1);
            root=d.getWindow().getDecorView().findViewWithTag("menu.panel");
            for(String tab:new String[]{"controls","typing","display","session"}){
                root.findViewWithTag("tab."+tab).performClick();idle();
                audit(root,root,at+" menu "+tab,bad);
            }
            d.dismiss();idle();
            ArrowTestRender.sampleProfiles(a);
            new ArrowProfileMenu(a,()->{}).show(()->{});idle();
            root=ShadowDialog.getLatestDialog().getWindow().getDecorView();
            audit(root,root,at+" profiles",bad);
            a.finish();
        }
        assertEquals(String.join("\n",bad),0,bad.size());
    }
}
