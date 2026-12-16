package com.limelight.profiles;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.view.WindowInsets;
import androidx.preference.SwitchPreferenceCompat;
import com.limelight.preferences.PreferenceConfiguration;
import org.robolectric.annotation.GraphicsMode;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;
import java.time.Duration;
import android.view.ViewGroup;
import android.widget.EditText;
import com.limelight.ui.ArrowTestRender;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import android.content.SharedPreferences;
import android.os.Build;
import android.content.Context;
import android.app.GameManager;

import com.limelight.PcView;
import com.limelight.BuildConfig;
import com.limelight.preferences.StreamSettings;
import com.limelight.ui.ArrowProfileFiles;
import com.limelight.ProfilesActivity;
import com.limelight.R;
import com.limelight.AppView;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.junit.BeforeClass;
import com.limelight.TestLogSuppressor;

import static org.junit.Assert.*;
import static org.mockito.Mockito.mock;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class ProfilesNavigationTest {

    @BeforeClass
    public static void suppressInvalidIdLogs() {
        TestLogSuppressor.install();
    }

    private void prepareEnvironment() {
        // Ensure GL renderer prefs exist so PcView skips GLSurface initialization
        SharedPreferences glPrefs = ApplicationProvider.getApplicationContext()
                .getSharedPreferences("GlPreferences", 0);
        glPrefs.edit()
                .putString("Renderer", "TestRenderer")
                .putString("Fingerprint", Build.FINGERPRINT)
                .commit();

        // Provide fake GameManager service to avoid ServiceNotFoundException
        org.robolectric.shadows.ShadowApplication shadowApp = org.robolectric.Shadows.shadowOf((android.app.Application) ApplicationProvider.getApplicationContext());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            shadowApp.setSystemService(Context.GAME_SERVICE, mock(GameManager.class));
        } else {
            // On older APIs, the service doesn't exist, but our code might still try to access it.
            // The cast will fail if it's just `new Object()`, but it shouldn't be called anyway.
            shadowApp.setSystemService(Context.GAME_SERVICE, null);
        }

        // Provide stub ComputerManagerService binder for bindService()
        Context ctx = ApplicationProvider.getApplicationContext();
        android.content.ComponentName cn = new android.content.ComponentName(ctx, com.limelight.computers.ComputerManagerService.class);

        // We only need a mock binder, not the real service
        com.limelight.computers.ComputerManagerService.ComputerManagerBinder binder = mock(com.limelight.computers.ComputerManagerService.ComputerManagerBinder.class);
        org.robolectric.Shadows.shadowOf((android.app.Application) ctx)
                .setComponentNameAndServiceForBindService(cn, binder);

        // Apply an AppCompat theme required by ProfilesActivity
        // ApplicationProvider.getApplicationContext().setTheme(R.style.SettingsTheme);
    }

    @Test public void coldLauncherOffersTourAfterRendererIsReadyOnlyOnce() throws Exception {
        prepareEnvironment();
        Context ctx=ApplicationProvider.getApplicationContext();
        ctx.getSharedPreferences("GlPreferences",0).edit().clear().commit();
        android.content.pm.PackageInfo info=ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0);
        info.lastUpdateTime=info.firstInstallTime=1000;
        Shadows.shadowOf(ctx.getPackageManager()).installPackage(info);
        Intent main=new Intent(ctx,PcView.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        ActivityController<PcView> controller=Robolectric.buildActivity(PcView.class,main).setup();
        PcView pc=controller.get();
        // Supply the renderer-ready callback. Robolectric has no EGL rendering thread.
        if (!(boolean)org.robolectric.util.ReflectionHelpers.getField(pc,"completeOnCreateCalled"))
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(pc,"completeOnCreate");
        Intent offered=Shadows.shadowOf(pc).getNextStartedActivity();
        assertNotNull(offered);
        assertEquals(com.limelight.ui.ArrowTutorialActivity.class.getName(),offered.getComponent().getClassName());
        controller.pause().resume();
        assertNull(Shadows.shadowOf(pc).getNextStartedActivity());
        controller.close();
    }

    @Test
    public void pcListGearOpensArrowSettings() {
        prepareEnvironment();
        ActivityController<PcView> controller = Robolectric.buildActivity(PcView.class).setup().visible();
        PcView pc = controller.get();
        android.view.View gear = pc.findViewById(R.id.settingsButton);
        assertTrue(gear.isShown());
        assertEquals(pc.getString(R.string.ar_open_settings), gear.getContentDescription());
        gear.performClick();
        Intent next = Shadows.shadowOf(pc).getNextStartedActivity();
        assertEquals(StreamSettings.class.getName(), next.getComponent().getClassName());
        controller.pause().stop().destroy();
    }

    private static void touch(View button,int action,long start) {
        MotionEvent event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,
                button.getWidth()/2f,button.getHeight()/2f,0);
        try {
            assertTrue(button.dispatchTouchEvent(event));
        } finally {
            event.recycle();
        }
    }

    private static void advance(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static TextView hold(PcView pc, int id, int label) {
        View button=pc.findViewById(id);
        assertTrue(button.isShown());
        assertTrue(button.getWidth()>0);
        android.graphics.Rect visible=new android.graphics.Rect();
        assertTrue("Icon must be on the screen",button.getGlobalVisibleRect(visible));
        assertEquals(button.getWidth(),visible.width());
        long start=SystemClock.uptimeMillis();
        touch(button,MotionEvent.ACTION_DOWN,start);
        advance(ViewConfiguration.getLongPressTimeout()+150);
        TextView hint=pc.findViewById(R.id.arrow_button_hint);
        assertNotNull("A press highlight alone does not describe this action",hint);
        assertEquals(pc.getString(label),hint.getText());
        touch(button,MotionEvent.ACTION_UP,start);
        advance(250);
        assertSame(hint,pc.findViewById(R.id.arrow_button_hint));
        assertTrue(hint.isShown());
        assertFalse(hint.isClickable());
        assertFalse(hint.isFocusable());
        assertNull(Shadows.shadowOf(pc).getNextStartedActivity());
        return hint;
    }

    private static void inside(View host,View hint) {
        assertTrue(hint.getWidth()>0);
        assertTrue(hint.getHeight()>0);
        assertTrue(hint.getLeft()>=host.getPaddingLeft());
        assertTrue(hint.getRight()<=host.getWidth()-host.getPaddingRight());
        assertTrue(hint.getTop()>=host.getPaddingTop());
        assertTrue(hint.getBottom()<=host.getHeight()-host.getPaddingBottom());
    }

    @Test @Config(qualifiers="w390dp-h800dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void holdsShowReadableLabelsAfterLiftAndTapsStillNavigate() throws Exception {
        prepareEnvironment();
        ActivityController<PcView> ctrl=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView pc=ctrl.get();
        View host=pc.findViewById(android.R.id.content);
        advance(500);
        TextView gear=hold(pc,R.id.settingsButton,R.string.ar_open_settings);
        ArrowTestRender.render(host,390,800,"hint-gear");
        inside(host,gear);
        TextView plus=hold(pc,R.id.manuallyAddPc,R.string.ar_add_pc);
        assertNull(gear.getParent());
        ArrowTestRender.render(host,390,800,"hint-add");
        inside(host,plus);
        // Measure actual detach time. A nested idle in Android rendering can advance
        // the simulated clock past the requested interval.
        long visibleAt=SystemClock.uptimeMillis();
        long[] removedAt={0};
        plus.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                removedAt[0]=SystemClock.uptimeMillis();
            }
        });
        advance(3300);
        assertTrue("The previous timer must not dismiss the new hint",removedAt[0]-visibleAt>=2000);
        assertTrue(removedAt[0]-visibleAt<=3300);
        assertNull(pc.findViewById(R.id.arrow_button_hint));
        inside(host,hold(pc,R.id.helpButton,R.string.ar_setup_help));
        inside(host,hold(pc,R.id.profilesButton,R.string.profile_manager_choose_profile));
        View button=pc.findViewById(R.id.settingsButton);
        long start=SystemClock.uptimeMillis();
        touch(button,MotionEvent.ACTION_DOWN,start);
        advance(40);
        touch(button,MotionEvent.ACTION_UP,start);
        advance(100);
        assertEquals(StreamSettings.class.getName(),
                Shadows.shadowOf(pc).getNextStartedActivity().getComponent().getClassName());
        ctrl.close();
    }

    @Test @Config(qualifiers="w820dp-h390dp-land-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void landscapeLabelsReplaceOneAnotherAndCancelIsSilent() throws Exception {
        prepareEnvironment();
        ActivityController<PcView> ctrl=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView pc=ctrl.get();
        View host=pc.findViewById(android.R.id.content);
        advance(500);
        View add=pc.findViewById(R.id.manuallyAddPc);
        long start=SystemClock.uptimeMillis();
        touch(add,MotionEvent.ACTION_DOWN,start);
        touch(add,MotionEvent.ACTION_CANCEL,start);
        advance(ViewConfiguration.getLongPressTimeout()+200);
        assertNull(pc.findViewById(R.id.arrow_button_hint));
        assertNull(Shadows.shadowOf(pc).getNextStartedActivity());
        inside(host,hold(pc,R.id.manuallyAddPc,R.string.ar_add_pc));
        TextView profile=hold(pc,R.id.profilesButton,R.string.profile_manager_choose_profile);
        ArrowTestRender.render(host,820,390,"hint-landscape");
        inside(host,profile);
        assertTrue(profile.getBottom()<pc.findViewById(R.id.profilesButton).getTop());
        assertTrue(add.performClick());
        assertEquals(com.limelight.preferences.AddComputerManually.class.getName(),
                Shadows.shadowOf(pc).getNextStartedActivity().getComponent().getClassName());
        ctrl.close();
    }

    @Test @Config(qualifiers="w320dp-h600dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void longProfileLabelWrapsInsideNarrowWindowWithLargeText() throws Exception {
        prepareEnvironment();
        org.robolectric.RuntimeEnvironment.setFontScale(1.45f);
        ActivityController<PcView> ctrl=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView pc=ctrl.get();
        View host=pc.findViewById(android.R.id.content);
        advance(500);
        TextView label=hold(pc,R.id.profilesButton,R.string.profile_manager_choose_profile);
        ArrowTestRender.render(host,320,600,"hint-narrow");
        inside(host,label);
        assertEquals(label.getText().length(),label.getLayout().getLineEnd(label.getLineCount()-1));
        ctrl.close();
    }

    @Test
    public void clickingProfileButton_launchesProfilesActivity() {
        prepareEnvironment();
        ActivityController<PcView> controller = Robolectric.buildActivity(PcView.class).setup();
        PcView pcView = controller.get();

        ExtendedFloatingActionButton btn = pcView.findViewById(R.id.profilesButton);
        assertNotNull("profilesButton not found", btn);

        btn.performClick();

        Intent next = Shadows.shadowOf(pcView).getNextStartedActivity();
        assertNotNull("ProfilesActivity should be launched", next);
        assertEquals(ProfilesActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void clickingProfileButton_launchesProfilesActivityFromAppView() {
        prepareEnvironment();
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), AppView.class);
        intent.putExtra("UUID", "test-uuid");
        intent.putExtra("Name", "Test PC");

        ActivityController<AppView> controller = Robolectric.buildActivity(AppView.class, intent).setup();
        AppView appView = controller.get();

        ExtendedFloatingActionButton btn = appView.findViewById(R.id.profilesButton);
        assertNotNull("profilesButton not found in AppView", btn);

        btn.performClick();

        Intent next = Shadows.shadowOf(appView).getNextStartedActivity();
        assertNotNull("ProfilesActivity should be launched from AppView", next);
        assertEquals(ProfilesActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void controlProfilesOpensTransfersFromSettings() {
        prepareEnvironment();
        StreamSettings settings = Robolectric.buildActivity(StreamSettings.class).setup().get();
        settings.getSupportFragmentManager().executePendingTransactions();
        StreamSettings.SettingsFragment fragment = (StreamSettings.SettingsFragment)
                settings.getSupportFragmentManager().findFragmentById(R.id.stream_settings);
        assertNotNull(fragment);
        androidx.preference.Preference transfer = fragment.findPreference("arrow_control_profiles");
        assertNotNull(transfer);
        transfer.performClick();
        Intent next = Shadows.shadowOf(settings).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(ArrowProfileFiles.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void streamDraftSurvivesRecreationAndHasNoGlobalControlCommands() {
        prepareEnvironment();
        ActivityController<com.limelight.EditProfileActivity> controller =
                Robolectric.buildActivity(com.limelight.EditProfileActivity.class).setup();
        com.limelight.EditProfileActivity activity = controller.get();
        activity.getSupportFragmentManager().executePendingTransactions();
        activity.getInMemoryPrefs().edit().putInt("unsaved_value", 73).apply();
        controller.recreate();
        activity = controller.get();
        activity.getSupportFragmentManager().executePendingTransactions();
        assertEquals(73, activity.getInMemoryPrefs().getInt("unsaved_value", 0));
        StreamSettings.SettingsFragment editor = (StreamSettings.SettingsFragment)
                activity.getSupportFragmentManager().findFragmentById(R.id.preferences_container);
        assertNotNull(editor);
        assertNull(editor.findPreference("arrow_control_profiles"));
        if (editor.findPreference("option_reset_osc") != null)
            assertFalse(editor.findPreference("option_reset_osc").isVisible());
        controller.pause().stop().destroy();
    }

    @Test
    public void profilesActivity_startsWithoutCrash() {
        prepareEnvironment();
        ProfilesActivity activity = Robolectric.buildActivity(ProfilesActivity.class).setup().get();
        assertNotNull(activity);
    }
    private void applyNavigationBar(View root, int bottom, String preview) throws Exception {
        Insets inset = Insets.of(0, 0, 0, bottom);
        root.dispatchApplyWindowInsets(new WindowInsets.Builder().setTappableElementInsets(inset)
                .setInsets(WindowInsets.Type.navigationBars(), inset).build());
        ArrowTestRender.render(root, 390, 800, preview + "-" + bottom);
    }

    private void checkProfileMargin(Activity screen, String name) throws Exception {
        View root = screen.findViewById(android.R.id.content);
        View profile = screen.findViewById(R.id.profilesButton);
        int baseMargin = ((ViewGroup.MarginLayoutParams) profile.getLayoutParams()).bottomMargin;
        assertTrue(baseMargin > 0);
        for (int bottom : new int[]{0, 48, 48, 0}) {
            applyNavigationBar(root, bottom, name);
            int[] origin = new int[2], button = new int[2];
            root.getLocationInWindow(origin);
            profile.getLocationInWindow(button);
            int clearance = root.getHeight() + origin[1] - button[1] - profile.getHeight();
            assertTrue(name, profile.getHeight() > 0);
            assertEquals(name, baseMargin + bottom, clearance);
        }
    }

    @Test @Config(qualifiers = "w390dp-h800dp-port-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void profileButtonTracksChangingNavigationBarOnBothLists() throws Exception {
        prepareEnvironment();
        ActivityController<PcView> pcs = Robolectric.buildActivity(PcView.class).setup().visible();
        checkProfileMargin(pcs.get(), "pc-navigation");
        pcs.pause().stop().destroy();
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), AppView.class)
                .putExtra("UUID", "test-uuid").putExtra("Name", "Test PC");
        ActivityController<AppView> apps = Robolectric.buildActivity(AppView.class, intent).setup().visible();
        checkProfileMargin(apps.get(), "app-navigation");
        apps.pause().stop().destroy();
    }

    @Test @Config(qualifiers = "w390dp-h800dp-port-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void navigationBarSpaceIsReservedOnlyOnceInSettings() throws Exception {
        prepareEnvironment();
        ActivityController<StreamSettings> screen = Robolectric.buildActivity(StreamSettings.class).setup().visible();
        View root = screen.get().findViewById(android.R.id.content);
        View panel = settings(screen.get()).requireView();
        applyNavigationBar(root, 0, "settings-navigation");
        int available = panel.getHeight() - panel.getPaddingBottom();
        for (int bottom : new int[]{48, 48, 0}) {
            applyNavigationBar(root, bottom, "settings-navigation");
            assertEquals(bottom, available - panel.getHeight() + panel.getPaddingBottom());
        }
        screen.pause().stop().destroy();
    }

    @Test @Config(qualifiers = "w390dp-h800dp-port-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void startShortcutsAreSearchableIndependentAndPreserveOldMouseChoice() throws Exception {
        prepareEnvironment();
        Context app = ApplicationProvider.getApplicationContext();
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(app).edit()
                .putBoolean("checkbox_mouse_emulation", false).putBoolean("checkbox_enable_quit_dialog", false)
                .remove("checkbox_controller_menu").commit();
        ActivityController<StreamSettings> screen = Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings.SettingsFragment fragment = settings(screen.get());
        EditText field = fragment.requireView().findViewWithTag("settings-search");
        field.setText("controller start");
        renderSettings(screen.get(), 390, 800, "start-gestures");
        SwitchPreferenceCompat menu = fragment.findPreference("checkbox_controller_menu");
        SwitchPreferenceCompat mouse = fragment.findPreference("checkbox_mouse_emulation");
        assertTrue(menu.isShown() && mouse.isShown());
        assertTrue(menu.isChecked() && !mouse.isChecked());
        menu.performClick();
        PreferenceConfiguration bothOff = PreferenceConfiguration.readPreferences(screen.get());
        assertFalse(bothOff.controllerMenu || bothOff.mouseEmulation || bothOff.enableBackMenu);
        mouse.performClick();
        PreferenceConfiguration mouseOnly = PreferenceConfiguration.readPreferences(screen.get());
        assertTrue(mouseOnly.mouseEmulation);
        assertFalse(mouseOnly.controllerMenu || mouseOnly.enableBackMenu);
        screen.pause().stop().destroy();
    }

    private StreamSettings.SettingsFragment settings(StreamSettings activity) {
        activity.getSupportFragmentManager().executePendingTransactions();
        return (StreamSettings.SettingsFragment) activity.getSupportFragmentManager()
                .findFragmentById(R.id.stream_settings);
    }

    // Measure the real host. Giving the fragment an exact width itself hid the
    // wrap-content bug on narrow screens even when the rendered preview looked fine.
    private void renderSettings(StreamSettings activity, int w, int h, String name) throws Exception {
        View host = activity.findViewById(R.id.stream_settings);
        View panel = settings(activity).requireView();
        ArrowTestRender.render(host,w,h,name);
        assertEquals(name+" panel width",host.getWidth()-host.getPaddingLeft()-host.getPaddingRight(),panel.getWidth());
        assertEquals(name+" panel height",host.getHeight()-host.getPaddingTop()-host.getPaddingBottom(),panel.getHeight());
    }

    @Test @Config(qualifiers="w411dp-h960dp-port-256dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void coverWindowUsesAllAvailableWidth() throws Exception {
        prepareEnvironment();
        ActivityController<StreamSettings> controller = Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity = controller.get();
        renderSettings(activity,658,1536,"settings-cover");
        StreamSettings.SettingsFragment fragment=settings(activity);
        View panel=fragment.requireView();
        assertCompactMargins(panel);
        panel.findViewWithTag("category_video_settings").performClick();
        renderSettings(activity,658,1536,"settings-cover-video");
        assertEquals(panel.getWidth(),fragment.getListView().getWidth());
        EditText field=panel.findViewWithTag("settings-search");
        field.setText("tutorial");
        renderSettings(activity,658,1536,"settings-cover-search");
        assertEquals(panel.getWidth(),fragment.getListView().getWidth());
        assertTrue(fragment.findPreference("arrow_tutorial").isShown());
        field.setText("zzqq");
        renderSettings(activity,658,1536,"settings-cover-empty");
        assertEquals(panel.getWidth(),panel.findViewWithTag("settings-empty").getWidth());
        activity.onBackPressed();
        activity.onBackPressed();
        renderSettings(activity,658,1536,"settings-cover-return");
        assertCompactMargins(panel);
        controller.pause().stop().destroy();
    }

    private void assertCompactMargins(View panel) {
        View row=panel.findViewWithTag("category_video_settings");
        assertTrue(row.isShown());
        android.graphics.Rect bounds=new android.graphics.Rect();
        row.getDrawingRect(bounds);
        ((ViewGroup)panel).offsetDescendantRectToMyCoords(row,bounds);
        int margin=panel.getWidth()-bounds.right;
        assertEquals("Left and right card gutters",bounds.left,margin);
        assertTrue("Unexpected unused width",margin <= Math.ceil(13*panel.getResources().getDisplayMetrics().density));
        View box=(View)panel.findViewWithTag("settings-search").getParent();
        box.getDrawingRect(bounds);
        ((ViewGroup)panel).offsetDescendantRectToMyCoords(box,bounds);
        assertEquals("Search and cards share the trailing edge",margin,panel.getWidth()-bounds.right,1.0);
    }

    @Test @Config(qualifiers="w411dp-h960dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void resizeAcrossSplitThresholdRetainsSelectionAndQuery() throws Exception {
        prepareEnvironment();
        ActivityController<StreamSettings> controller=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity=controller.get();
        StreamSettings.SettingsFragment f=settings(activity);
        View panel=f.requireView();
        renderSettings(activity,411,960,"resize-start");
        panel.findViewWithTag("category_profiles_settings").performClick();
        EditText field=panel.findViewWithTag("settings-search");
        for (int width : new int[]{659,660,860,411}) {
            renderSettings(activity,width,740,"resize-profiles-"+width);
            assertTrue(f.findPreference("arrow_control_profiles").isShown());
            assertEquals(width>=660,panel.findViewWithTag("category_profiles_settings").isShown());
            assertEquals(width-(width>=660?214:0),f.getListView().getWidth());
        }
        field.setText("codec");
        for (int width : new int[]{860,411}) {
            renderSettings(activity,width,740,"resize-search-"+width);
            assertTrue(f.findPreference("video_format").isShown());
            assertEquals("codec",field.getText().toString());
            assertEquals(width-(width>=660?214:0),f.getListView().getWidth());
        }
        field.setText("");
        assertTrue(f.findPreference("arrow_control_profiles").isShown());
        activity.onBackPressed();
        renderSettings(activity,411,960,"resize-return");
        assertCompactMargins(panel);
        controller.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w390dp-h820dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void narrowNavigationFiltersAndReturnsToLastGroup() throws Exception {
        prepareEnvironment();
        ActivityController<StreamSettings> controller = Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity = controller.get();
        StreamSettings.SettingsFragment f = settings(activity);
        android.view.View root = f.requireView();
        assertEquals(9,f.getPreferenceScreen().getPreferenceCount());
        assertNull(f.findPreference("category_advanced_settings"));
        assertTrue(f.findPreference("checkbox_unlock_fps") instanceof androidx.preference.SwitchPreferenceCompat);
        assertFalse(f.findPreference("list_resolution").isShown());
        renderSettings(activity,390,820,"settings-phone");
        assertCompactMargins(root);
        root.findViewWithTag("category_video_settings").performClick();
        assertTrue(f.findPreference("list_resolution").isShown());
        assertFalse(f.findPreference("list_audio_config").isShown());
        android.widget.EditText search = root.findViewWithTag("settings-search");
        search.setText("advanced");
        for (String key : new String[]{"checkbox_unlock_fps","checkbox_reduce_refresh_rate","checkbox_full_range","video_format"}) {
            assertTrue(key, f.findPreference(key).isShown());
        }
        assertFalse(f.findPreference("list_audio_config").isShown());
        search.setText("codec");
        assertTrue(f.findPreference("video_format").isShown());
        search.setText("zzqq");
        assertEquals(android.view.View.VISIBLE,root.findViewWithTag("settings-empty").getVisibility());
        search.setText("tutorial");
        assertTrue(f.findPreference("arrow_tutorial").isShown());
        assertFalse(f.findPreference("list_resolution").isShown());
        activity.onBackPressed();
        assertEquals("",search.getText().toString());
        assertTrue(f.findPreference("list_resolution").isShown());
        activity.onBackPressed();
        assertFalse(activity.isFinishing());
        assertFalse(f.findPreference("list_resolution").isShown());
        root.findViewWithTag("category_diagnostics_settings").performClick();
        assertTrue(f.findPreference("pref_debug_info").isShown());
        assertTrue(f.findPreference("arrow_report_issue").isShown());
        assertFalse(f.findPreference("share_performance_logs").isEnabled());
        controller.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w860dp-h780dp-land-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void foldNavigationSearchAndResizeKeepNativeRowsAndScope() throws Exception {
        prepareEnvironment();
        Context ctx=ApplicationProvider.getApplicationContext();
        Shadows.shadowOf(ctx.getPackageManager()).setSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN,true);
        ActivityController<StreamSettings> controller=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity=controller.get();
        StreamSettings.SettingsFragment f=settings(activity);
        android.view.View root=f.requireView();
        assertTrue(f.findPreference("list_resolution").isShown());
        assertTrue(f.findPreference("checkbox_unlock_fps").isShown());
        assertEquals(f.findPreference("list_fps").getParent(),f.findPreference("video_format").getParent());
        renderSettings(activity,860,780,"settings");
        root.findViewWithTag("category_profiles_settings").performClick();
        assertTrue(f.findPreference("arrow_stream_profiles").isShown());
        assertFalse(f.findPreference("video_format").isShown());
        assertNotNull(f.findPreference("option_reset_osc_preference"));
        renderSettings(activity,860,780,"profiles");
        f.findPreference("arrow_stream_profiles").performClick();
        assertEquals(ProfilesActivity.class.getName(),Shadows.shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        android.widget.EditText search=root.findViewWithTag("settings-search");
        search.setText("hide osc");
        assertTrue(f.findPreference("checkbox_show_onscreen_controls").isShown());
        search.setText("");
        assertTrue(f.findPreference("arrow_control_profiles").isShown());
        controller.recreate();
        f=settings(controller.get());
        assertTrue(f.findPreference("arrow_stream_profiles").isShown());
        controller.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w320dp-h600dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void largeTypeOnCompactScreenLeavesSearchAndGroupsReachable() throws Exception {
        prepareEnvironment();
        org.robolectric.RuntimeEnvironment.setFontScale(1.45f);
        ActivityController<StreamSettings> controller=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        android.view.View root=settings(controller.get()).requireView();
        renderSettings(controller.get(),320,600,"settings-large-text");
        assertCompactMargins(root);
        android.widget.EditText field=root.findViewWithTag("settings-search");
        assertTrue(field.getWidth() >= 64);
        assertTrue(root.findViewWithTag("category_video_settings").getHeight() >= 48);
        field.setText("tutorial");
        assertTrue(settings(controller.get()).findPreference("arrow_tutorial").isShown());
        controller.pause().stop().destroy();
    }

    @Test public void localModeIsDeviceWideAndReversible() throws Exception {
        prepareEnvironment();
        ActivityController<StreamSettings> ctrl=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity=ctrl.get();
        StreamSettings.SettingsFragment f=settings(activity);
        View screen=f.requireView();
        screen.findViewWithTag("category_connection_settings").performClick();
        androidx.preference.TwoStatePreference toggle=f.findPreference("arrow_local_only");
        assertTrue(toggle.isShown());
        assertFalse(toggle.isChecked());
        try {
            toggle.performClick();
            assertTrue(toggle.isChecked());
            assertTrue(com.limelight.utils.LocalNetwork.enabled());
            assertTrue(com.limelight.utils.LocalNetwork.permits("192.168.1.42"));
            assertFalse(com.limelight.utils.LocalNetwork.permits("203.0.113.7"));
            assertEquals(com.limelight.nvstream.jni.MoonBridge.ML_TEST_RESULT_INCONCLUSIVE,
                    com.limelight.utils.ServerHelper.testConnectivity(0));
            try {
                com.limelight.utils.LocalNetwork.requirePermitted("example.org");
                fail("External name accepted");
            } catch (java.io.IOException expected) { }
            toggle.performClick();
            assertFalse(com.limelight.utils.LocalNetwork.enabled());
            assertTrue(com.limelight.utils.LocalNetwork.permits("example.org"));
        } finally {
            toggle.setChecked(false);
            ctrl.pause().stop().destroy();
        }
    }

    @Test public void diagnosticsKeepsTheChecklistExclusiveToDevelopmentBuilds() throws Exception {
        prepareEnvironment();
        ActivityController<StreamSettings> ctrl=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity=ctrl.get();
        StreamSettings.SettingsFragment f=settings(activity);
        View screen=f.requireView();
        screen.findViewWithTag("category_diagnostics_settings").performClick();
        assertTrue(f.findPreference("pref_debug_info").isShown());
        assertTrue(f.findPreference("arrow_report_issue").isShown());
        assertFalse(f.findPreference("share_performance_logs").isEnabled());
        assertTrue(f.findPreference("checkbox_enable_perf_overlay").isShown());
        androidx.preference.Preference entry=f.findPreference("arrow_checklist");
        final String target="com.limelight.ui.ArrowReleaseChecklist";
        android.content.ComponentName component=new android.content.ComponentName(activity,target);
        boolean registered;
        try {
            registered=!activity.getPackageManager().getActivityInfo(component,0).exported;
        } catch (android.content.pm.PackageManager.NameNotFoundException missing) {
            registered=false;
        }
        assertEquals(BuildConfig.DEBUG,registered);
        assertEquals(BuildConfig.DEBUG,java.util.Arrays.asList(activity.getAssets().list("")).contains("arrow-tests.json"));
        EditText search=screen.findViewWithTag("settings-search");
        search.setText("test form");
        if(BuildConfig.DEBUG) {
            assertNotNull(entry);
            assertTrue(entry.isShown());
            entry.performClick();
            assertEquals(component,Shadows.shadowOf(activity).getNextStartedActivity().getComponent());
        } else {
            assertNull(entry);
            assertTrue(screen.findViewWithTag("settings-empty").isShown());
            assertThrows(ClassNotFoundException.class,()->Class.forName(target));
        }
        ctrl.close();
    }

    @Test public void aboutAndSearchReplayTutorialWithoutOpeningStream() {
        prepareEnvironment();
        ActivityController<StreamSettings> ctrl=Robolectric.buildActivity(StreamSettings.class).setup().visible();
        StreamSettings activity=ctrl.get();
        StreamSettings.SettingsFragment f=settings(activity);
        View root=f.requireView();
        root.findViewWithTag("category_about_settings").performClick();
        androidx.preference.Preference tutorial=f.findPreference("arrow_tutorial");
        assertTrue(tutorial.isShown());
        EditText search=root.findViewWithTag("settings-search");
        for(String query:new String[]{"tutorial","getting started","walkthrough","help"}) {
            search.setText(query);
            assertTrue(query,tutorial.isShown());
        }
        tutorial.performClick();
        assertEquals(com.limelight.ui.ArrowTutorialActivity.class.getName(),
                Shadows.shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        ctrl.pause().resume();
        assertEquals("help",search.getText().toString());
        ctrl.close();
    }

    @Test public void draftSearchCannotExposeGlobalActionsOrUnsupportedControls() {
        prepareEnvironment();
        Context ctx=ApplicationProvider.getApplicationContext();
        Shadows.shadowOf(ctx.getPackageManager()).setSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN,false);
        com.limelight.EditProfileActivity activity=Robolectric.buildActivity(com.limelight.EditProfileActivity.class).setup().get();
        activity.getSupportFragmentManager().executePendingTransactions();
        StreamSettings.SettingsFragment f=(StreamSettings.SettingsFragment)
                activity.getSupportFragmentManager().findFragmentById(R.id.preferences_container);
        android.widget.EditText search=f.requireView().findViewWithTag("settings-search");
        search.setText("log");
        assertFalse(f.findPreference("checkbox_enable_perf_logging").isShown());
        search.setText("test form");
        assertNull(f.findPreference("arrow_checklist"));
        search.setText("profile");
        assertNull(f.findPreference("arrow_control_profiles"));
        assertNull(f.findPreference("arrow_stream_profiles"));
        assertNull(f.findPreference("arrow_tutorial"));
        search.setText("gamepad");
        assertNull(f.findPreference("checkbox_show_onscreen_controls"));
        assertNull(f.findPreference("checkbox_enable_keyboard"));
        activity.finish();
    }

    @Test @Config(qualifiers="w360dp-h680dp-port-mdpi")
    public void streamDraftBackFromRootRequiresConfirmation() {
        prepareEnvironment();
        ActivityController<com.limelight.EditProfileActivity> ctrl=Robolectric.buildActivity(
                com.limelight.EditProfileActivity.class).setup().visible();
        com.limelight.EditProfileActivity a=ctrl.get();
        a.getSupportFragmentManager().executePendingTransactions();
        a.getInMemoryPrefs().edit().putInt("unsaved_value",73).apply();
        a.onBackPressed();advance(50);
        assertFalse("Back must protect unsaved changes",a.isFinishing());
        android.app.Dialog prompt=org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(prompt.isShowing());
        prompt.cancel();advance(50);
        assertEquals(73,a.getInMemoryPrefs().getInt("unsaved_value",0));
        assertFalse(a.isFinishing());
        ctrl.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w360dp-h680dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void reviewStreamScreens() throws Exception {
        prepareEnvironment();
        ActivityController<ProfilesActivity> p=Robolectric.buildActivity(ProfilesActivity.class).setup().visible();
        com.limelight.ui.ArrowTestRender.render(p.get().findViewById(android.R.id.content),360,680,"stream-profiles");
        p.pause().stop().destroy();
        ActivityController<com.limelight.EditProfileActivity> e=Robolectric.buildActivity(
                com.limelight.EditProfileActivity.class).setup().visible();
        com.limelight.ui.ArrowTestRender.render(e.get().findViewById(android.R.id.content),360,680,"stream-draft");
        e.pause().stop().destroy();
        ActivityController<com.limelight.preferences.AddComputerManually> add=Robolectric.buildActivity(
                com.limelight.preferences.AddComputerManually.class).setup().visible();
        com.limelight.ui.ArrowTestRender.render(add.get().findViewById(android.R.id.content),320,420,"add-manual");
        add.get().findViewById(R.id.addPcButton).performClick();
        assertNotNull(((EditText)add.get().findViewById(R.id.hostTextView)).getError());
        add.get().findViewById(R.id.arrowPageBack).performClick();
        assertTrue(add.get().isFinishing());
        add.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w360dp-h680dp-port-mdpi")
    public void streamDraftKeepsNavigationAndExitsCleanlyWhenUnchanged() {
        prepareEnvironment();
        ActivityController<com.limelight.EditProfileActivity> ctrl=Robolectric.buildActivity(
                com.limelight.EditProfileActivity.class).setup().visible();
        com.limelight.EditProfileActivity a=ctrl.get();
        a.getSupportFragmentManager().executePendingTransactions();
        View root=a.findViewById(android.R.id.content);
        root.findViewWithTag("category_video_settings").performClick();
        EditText search=root.findViewWithTag("settings-search");
        search.setText("codec");
        a.onBackPressed();
        assertEquals("",search.getText().toString());
        assertFalse(a.isFinishing());
        a.onBackPressed();
        assertFalse(a.isFinishing());
        assertTrue(root.findViewWithTag("category_video_settings").isShown());
        a.onBackPressed();
        assertTrue(a.isFinishing());
        ctrl.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w360dp-h680dp-port-mdpi")
    public void streamDraftRetainsEditsAcrossResizeAndDiscardsOnlyOnConfirmation() {
        prepareEnvironment();
        ActivityController<com.limelight.EditProfileActivity> ctrl=Robolectric.buildActivity(
                com.limelight.EditProfileActivity.class).setup().visible();
        com.limelight.EditProfileActivity a=ctrl.get();
        a.getInMemoryPrefs().edit().putInt("arrow_draft_probe",91).apply();
        ctrl.recreate();
        a=ctrl.get();
        a.onBackPressed();advance(50);
        assertFalse(a.isFinishing());
        androidx.appcompat.app.AlertDialog d=(androidx.appcompat.app.AlertDialog)
                org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(d.isShowing());
        d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();advance(50);
        assertTrue(a.isFinishing());
        assertFalse(androidx.preference.PreferenceManager.getDefaultSharedPreferences(a).contains("arrow_draft_probe"));
        ctrl.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w360dp-h700dp-port-mdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void reviewSetupHelpProvidesLocalTourAndRetainsWebGuide() throws Exception {
        prepareEnvironment();
        ActivityController<PcView> ctrl=Robolectric.buildActivity(PcView.class).setup().visible();
        PcView pc=ctrl.get();
        com.limelight.ui.ArrowTestRender.render(pc.findViewById(android.R.id.content),360,700,"pc-discovery");
        assertTrue(pc.getString(R.string.pair_pairing_help).contains("Apollo"));
        assertTrue(pc.getString(R.string.pair_pairing_help).contains("Sunshine"));
        pc.findViewById(R.id.helpButton).performClick();advance(50);
        android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        com.limelight.ui.ArrowTestRender.render(dialog.getWindow().getDecorView(),340,302,"setup-help");
        dialog.getListView().performItemClick(null,0,0);advance(50);
        Intent tour=Shadows.shadowOf(pc).getNextStartedActivity();
        assertEquals(com.limelight.ui.ArrowTutorialActivity.class.getName(),tour.getComponent().getClassName());
        pc.findViewById(R.id.helpButton).performClick();advance(50);
        org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().getListView().performItemClick(null,1,1);
        Intent guide=Shadows.shadowOf(pc).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW,guide.getAction());
        assertTrue(guide.getDataString().endsWith("/wiki/Setup-Guide"));
        ctrl.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w360dp-h680dp-port-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void hiddenAppsSurviveRefreshAndCanBeRevealedForOneVisit() throws Exception {
        prepareEnvironment();
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), AppView.class)
                .putExtra("UUID", "test-uuid").putExtra("Name", "Test PC");
        ActivityController<AppView> ctrl = Robolectric.buildActivity(AppView.class, intent).setup().visible();
        AppView a = ctrl.get();
        com.limelight.nvstream.http.ComputerDetails host = new com.limelight.nvstream.http.ComputerDetails();
        host.uuid = "test-uuid";
        com.limelight.grid.AppGridAdapter grid = new com.limelight.grid.AppGridAdapter(a,
                com.limelight.preferences.PreferenceConfiguration.readPreferences(a),host,"local",false);
        grid.updateHiddenApps(java.util.Collections.singleton(7),true);
        org.robolectric.util.ReflectionHelpers.setField(a,"appGridAdapter",grid);
        org.robolectric.util.ReflectionHelpers.setField(a,"computer",host);
        org.robolectric.util.ReflectionHelpers.setField(a,"shortcutHelper",mock(com.limelight.utils.ShortcutHelper.class));
        java.lang.reflect.Method update = AppView.class.getDeclaredMethod("updateUiWithAppList",java.util.List.class);
        update.setAccessible(true);
        com.limelight.nvstream.http.NvApp app = new com.limelight.nvstream.http.NvApp("Desktop","app-id",7,false);
        update.invoke(a,java.util.Collections.singletonList(app));
        update.invoke(a,java.util.Collections.singletonList(app));
        assertEquals(1,grid.getAllApps().size());
        assertEquals(0,grid.getCount());
        View panel = a.findViewById(R.id.arrowEmptyApps);
        View reveal = a.findViewById(R.id.arrowRevealApps);
        assertTrue(panel.isShown());
        assertTrue(reveal.isShown());
        com.limelight.ui.ArrowTestRender.render(a.findViewById(android.R.id.content),360,680,"all-apps-hidden");
        update.invoke(a,java.util.Collections.emptyList());
        assertTrue(grid.getAllApps().isEmpty());
        assertTrue(panel.isShown());
        assertFalse(reveal.isShown());
        update.invoke(a,java.util.Collections.singletonList(app));
        reveal.performClick();
        assertEquals(1,grid.getCount());
        assertTrue(grid.getAllApps().get(0).isHidden);
        assertFalse(panel.isShown());
        ctrl.pause().stop().destroy();
    }

    @Test @Config(qualifiers="w320dp-h630dp-port-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void renamedDraftRemainsVisibleAfterKeepEditing() throws Exception {
        prepareEnvironment();
        ActivityController<com.limelight.EditProfileActivity> ctrl=Robolectric.buildActivity(
                com.limelight.EditProfileActivity.class).setup().visible();
        com.limelight.EditProfileActivity a=ctrl.get();
        advance(100);
        androidx.appcompat.widget.Toolbar toolbar=a.findViewById(R.id.toolbar);
        a.onOptionsItemSelected(toolbar.getMenu().findItem(R.id.action_rename));
        advance(50);
        androidx.appcompat.app.AlertDialog rename=(androidx.appcompat.app.AlertDialog)
                org.robolectric.shadows.ShadowDialog.getLatestDialog();
        EditText field=null;
        java.util.ArrayList<View> fields=new java.util.ArrayList<>();
        rename.getWindow().getDecorView().addFocusables(fields,View.FOCUS_FORWARD,View.FOCUSABLES_ALL);
        for(View v:fields) if(v instanceof EditText) field=(EditText)v;
        assertNotNull(field);
        field.setText("Test");
        rename.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
        advance(50);
        a.onBackPressed();
        advance(50);
        androidx.appcompat.app.AlertDialog warning=(androidx.appcompat.app.AlertDialog)
                org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(warning.isShowing());
        warning.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        advance(50);
        assertFalse(a.isFinishing());
        ArrowTestRender.render(a.findViewById(android.R.id.content),320,630,"stream-draft-name");
        for (int i=0;i<toolbar.getChildCount();i++) {
            if (!(toolbar.getChildAt(i) instanceof TextView)) continue;
            TextView label=(TextView)toolbar.getChildAt(i);
            String title=label.getText().toString();
            if (!title.contains("Test")) continue;
            android.text.Layout layout=label.getLayout();
            assertTrue("Keep the actual name visible",layout.getEllipsisCount(0)==0 ||
                    layout.getEllipsisStart(0)>=title.indexOf("Test")+4);
            ctrl.pause().stop().destroy();
            return;
        }
        fail("Missing draft name");
    }
}
