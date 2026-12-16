package com.limelight;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;

import com.limelight.ui.ArrowMonitorCycle;
import com.limelight.ui.ArrowTestRender;
import com.limelight.utils.UiHelper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.concurrent.atomic.AtomicInteger;

import static android.content.DialogInterface.*;
import static org.junit.Assert.*;

/** A tap-only test passed even when the Material inflater painted the labels in the surface color. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={33,35}, application=Application.class, qualifiers="w860dp-h780dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ArrowDialogContrastTest {
    private Activity activity(int theme) {
        AppCompatActivity a = Robolectric.buildActivity(AppCompatActivity.class).setup().visible().get();
        a.setTheme(theme);
        return a;
    }

    private void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }

    private void assertReadable(Button button) {
        idle();
        assertNotNull(button);
        assertTrue(button.isShown());
        String name = button.getText().toString();
        assertFalse(name.isEmpty());
        int w = button.getWidth(), h = button.getHeight();
        assertTrue(name+" tap area "+w+" x "+h, w >= 48 && h >= 48);
        Bitmap pixels = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(pixels);
        canvas.drawColor(button.getContext().getColor(R.color.ar_surface));
        button.jumpDrawablesToCurrentState();
        button.draw(canvas);
        int surface = pixels.getPixel(8,h/2);
        double contrast = ColorUtils.calculateContrast(button.getCurrentTextColor(),surface);
        assertTrue(name+" contrast "+contrast, contrast >= 4.5);
        // Count actual high-contrast ink away from the outline. A clickable, blank
        // view (including zero-alpha or clipped text) must fail this test.
        int ink=0;
        for (int y=8;y<h-8;y++) for (int x=10;x<w-10;x++) {
            if (ColorUtils.calculateContrast(pixels.getPixel(x,y),surface) >= 4.5) ink++;
        }
        assertTrue(name+" has too few readable pixels: "+ink,ink>=10);
        pixels.recycle();
    }

    @Test public void streamConfirmationPaintsBothLabelsAndOnlyQuitEndsStream() throws Exception {
        Activity a = activity(R.style.StreamTheme);
        AtomicInteger quits = new AtomicInteger();
        AlertDialog d = Game.showQuitConfirmation(a,quits::incrementAndGet);
        assertReadable(d.getButton(BUTTON_NEGATIVE));
        assertReadable(d.getButton(BUTTON_POSITIVE));
        assertEquals(a.getString(R.string.cancel),d.getButton(BUTTON_NEGATIVE).getText().toString());
        assertEquals(a.getString(R.string.ar_quit),d.getButton(BUTTON_POSITIVE).getText().toString());
        if (android.os.Build.VERSION.SDK_INT == 35) {
            ArrowTestRender.render(d.getWindow().getDecorView(),450,248,"quit");
        }
        d.getButton(BUTTON_NEGATIVE).performClick();
        idle();
        assertFalse(d.isShowing());
        AlertDialog back = Game.showQuitConfirmation(a,quits::incrementAndGet);
        back.onBackPressed();
        idle();
        assertFalse(back.isShowing());
        assertEquals(0,quits.get());
        Game.showQuitConfirmation(a,quits::incrementAndGet).getButton(BUTTON_POSITIVE).performClick();
        idle();
        assertEquals(1,quits.get());
        a.finish();
    }

    @Test public void externalDisplayAndAppListConfirmationsAreLegible() {
        Activity a = activity(R.style.ExternalDisplayControllerTheme);
        AlertDialog d = Game.showQuitConfirmation(a,() -> fail("Unexpected quit"));
        assertReadable(d.getButton(BUTTON_POSITIVE));
        assertReadable(d.getButton(BUTTON_NEGATIVE));
        d.cancel();
        a.finish();
        a = activity(R.style.AppTheme);
        UiHelper.displayQuitConfirmationDialog(a,() -> fail("Unexpected quit"),null);
        d = ShadowAlertDialog.getLatestAlertDialog();
        assertReadable(d.getButton(BUTTON_POSITIVE));
        assertReadable(d.getButton(BUTTON_NEGATIVE));
        d.cancel();
        a.finish();
    }

    @Test public void nativeAndMaterialInflatersDrawThreeReadableActions() {
        for (boolean compat : new boolean[]{false,true}) {
            Activity a = compat ? activity(R.style.StreamTheme) :
                    Robolectric.buildActivity(Activity.class).setup().visible().get();
            if (!compat) a.setTheme(R.style.ArrowEditorTheme);
            AlertDialog d = new AlertDialog.Builder(a).setMessage("Profile")
                    .setNeutralButton("Delete",null).setNegativeButton("Cancel",null)
                    .setPositiveButton("Save",null).show();
            for (int action : new int[]{BUTTON_NEUTRAL,BUTTON_NEGATIVE,BUTTON_POSITIVE}) {
                Button b=d.getButton(action);
                assertReadable(b);
                b.setPressed(true);
                assertReadable(b);
                b.setPressed(false);
                b.setFocusableInTouchMode(true);
                assertTrue(b.requestFocus());
                assertReadable(b);
            }
            d.dismiss();
            a.finish();
        }
    }

    @Test public void settingsAndPreferencesUseSameContrast() {
        Activity a=activity(R.style.SettingsTheme);
        androidx.appcompat.app.AlertDialog d = new androidx.appcompat.app.AlertDialog.Builder(a)
                .setMessage("Video resolution").setPositiveButton(android.R.string.ok,null)
                .setNegativeButton(android.R.string.cancel,null).show();
        assertReadable(d.getButton(BUTTON_POSITIVE));
        assertReadable(d.getButton(BUTTON_NEGATIVE));
        d.dismiss();
        a.finish();
    }

    @Test public void monitorApplyStaysLegibleWhileDisabled() {
        Activity a=activity(R.style.StreamTheme);
        AlertDialog d=new ArrowMonitorCycle(a,null).configure(a,() -> fail("Unexpected change"));
        Button apply=d.getButton(BUTTON_POSITIVE);
        assertReadable(apply);
        assertReadable(d.getButton(BUTTON_NEGATIVE));
        int enabled=apply.getCurrentTextColor();
        apply.setEnabled(false);
        assertReadable(apply);
        assertNotEquals(enabled,apply.getCurrentTextColor());
        apply.setEnabled(true);
        assertEquals(enabled,apply.getCurrentTextColor());
        d.dismiss();
        a.finish();
    }
}
