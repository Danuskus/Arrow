package com.limelight.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Consumer;
import androidx.window.area.WindowAreaController;
import androidx.window.area.WindowAreaInfo;
import androidx.window.java.area.WindowAreaControllerCallbackAdapter;

import com.limelight.R;
import com.limelight.utils.UiHelper;
import java.util.List;

import static com.limelight.ui.ArrowStyle.*;

/** One optional, local walkthrough. Replaying it never starts a stream or edits a profile. */
public final class ArrowTutorialActivity extends AppCompatActivity {
    private static final int COUNT = 5;
    private static final String VISIT = "visit";
    private ArrowTutorialPage page;
    private Bundle practice;
    private LinearLayout steps;
    private ScrollView scroll;
    private TextView progress;
    private Button back, next;
    private int index;
    private Runnable stopObserving;

    private static SharedPreferences history(Context context) {
        return context.getSharedPreferences("arrow_tutorial", MODE_PRIVATE);
    }

    public static boolean shouldOffer(Activity launcher, String previousRendererFingerprint) {
        Intent intent = launcher.getIntent();
        if (intent == null || !Intent.ACTION_MAIN.equals(intent.getAction()) ||
                !(intent.hasCategory(Intent.CATEGORY_LAUNCHER) || intent.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)) ||
                intent.hasExtra("hostname") || history(launcher).contains(VISIT) ||
                !previousRendererFingerprint.isEmpty() || ArrowProfiles.hasSavedProfiles(launcher)) return false;
        try {
            PackageInfo installed = launcher.getPackageManager().getPackageInfo(launcher.getPackageName(),0);
            return installed.firstInstallTime == installed.lastUpdateTime;
        } catch (PackageManager.NameNotFoundException unavailable) {
            return false;
        }
    }

    public static void offer(Activity launcher) {
        if (history(launcher).contains(VISIT)) return;
        history(launcher).edit().putString(VISIT,"offered").apply();
        launcher.startActivity(new Intent(launcher, ArrowTutorialActivity.class));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        practice = state == null ? null : state.getBundle("practice");
        if (practice == null) practice = new Bundle();
        page = new ArrowTutorialPage(this,practice);
        LinearLayout root = page.layout(true);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(BG);
        setContentView(root);
        UiHelper.notifyNewRootView(this);
        UiHelper.applyStatusBarPadding(root);

        LinearLayout shell = new LinearLayout(this) {
            @Override protected void onMeasure(int w, int h) {
                int available = MeasureSpec.getSize(w);
                int cap = page.dp(available >= page.dp(660) ? 920 : 560);
                super.onMeasure(MeasureSpec.makeMeasureSpec(Math.min(available,cap),MeasureSpec.EXACTLY),h);
            }
        };
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(page.dp(18),page.dp(4),page.dp(18),page.dp(8));
        root.addView(shell,-1,-1);
        LinearLayout header = page.layout(false);
        header.addView(page.icon(R.drawable.ar_arrow,ACCENT,24));
        TextView brand = page.text(getString(R.string.tour_title),18,TEXT);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(brand,page.flex());
        progress = page.text("",14,MUTED);
        header.addView(progress);
        Button skip = action(R.string.tour_skip,"skip",() -> leave(false));
        skip.setBackground(page.target(0,12));
        skip.setTextColor(ACCENT);
        header.addView(skip);
        shell.addView(header);
        steps = page.layout(false);
        shell.addView(steps);
        scroll = new ScrollView(this);
        scroll.setTag("tour-scroll");
        scroll.setFillViewport(true);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout footer = page.layout(false);
        footer.setPadding(0,page.dp(6),0,0);
        back = action(R.string.tour_back,"back",this::previous);
        footer.addView(back,page.flex());
        next = action(R.string.tour_next,"next",() -> {
            if (index == COUNT-1) leave(true);
            else show(index+1);
        });
        page.style(next,true);
        LinearLayout.LayoutParams forward = page.flex();
        forward.setMarginStart(page.dp(10));
        footer.addView(next,forward);
        shell.addView(footer);
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { previous(); }
        });
        show(state == null ? 0 : state.getInt("page"));
        if (state != null) scroll.post(() -> scroll.scrollTo(0,state.getInt("scroll")));
    }

    private Button action(int label, String tag, Runnable run) {
        Button button = page.button(getString(label),run);
        button.setTextSize(15);
        button.setMinHeight(page.dp(48));
        button.setTag("tour-"+tag);
        return button;
    }

    private void previous() {
        if (page.closeExample()) return;
        if (index == 0) leave(false);
        else show(index-1);
    }

    private void show(int position) {
        page.savePractice();
        index = Math.max(0,Math.min(position,COUNT-1));
        progress.setText(getString(R.string.tour_progress,index+1,COUNT));
        steps.removeAllViews();
        for (int i=0;i<COUNT;i++) {
            View bar = new View(this);
            bar.setBackground(page.shape(i<=index ? ACCENT : TILE,3));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,page.dp(4),1);
            if (i>0) lp.setMarginStart(page.dp(5));
            steps.addView(bar,lp);
        }
        back.setVisibility(index==0 ? View.GONE : View.VISIBLE);
        next.setText(index==COUNT-1 ? R.string.ar_done : R.string.tour_next);
        scroll.removeAllViews();
        scroll.addView(page.create(index));
        scroll.scrollTo(0,0);
        if (Build.VERSION.SDK_INT >= 29 && index==3 && stopObserving==null) observeCover();
    }

    // Subscribe only to capability information. Never request presentation or access a display.
    @androidx.annotation.RequiresApi(29)
    @androidx.annotation.OptIn(markerClass=androidx.window.core.ExperimentalWindowApi.class)
    private void observeCover() {
        try {
            WindowAreaControllerCallbackAdapter adapter =
                    new WindowAreaControllerCallbackAdapter(WindowAreaController.getOrCreate());
            Consumer<List<WindowAreaInfo>> listener = areas -> {
                if (!isDestroyed() && !isFinishing())
                    page.showCover(ArrowCoverController.supportsPresentation(areas));
            };
            stopObserving = () -> adapter.removeWindowAreaInfoListListener(listener);
            adapter.addWindowAreaInfoListListener(getMainExecutor(),listener);
        } catch (RuntimeException | LinkageError unavailable) {
            page.showCover(false);
        }
    }

    @Override protected void onDestroy() {
        if (stopObserving != null) {
            try { stopObserving.run(); } catch (RuntimeException | LinkageError ignored) {}
            stopObserving = null;
        }
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        page.savePractice();
        out.putBundle("practice",new Bundle(practice));
        out.putInt("page",index);
        out.putInt("scroll",scroll.getScrollY());
    }

    private void leave(boolean complete) {
        history(this).edit().putString(VISIT,complete ? "complete" : "skipped").apply();
        finish();
    }
}
