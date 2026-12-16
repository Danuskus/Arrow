package com.limelight.ui;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;

import com.limelight.BuildConfig;
import com.limelight.R;
import com.limelight.utils.UiHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.Scanner;

import static com.limelight.ui.ArrowStyle.*;

/** Optional local notes for a single release. Copy is the only way results leave this screen. */
public final class ArrowReleaseChecklist extends AppCompatActivity {
    private static final String[] CHOICES = {"Pass", "Issue", "Skip"};
    private ArrowStyle style;
    private JSONArray checks;
    private SharedPreferences saved;
    private LinearLayout page;
    private int index;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        style = new ArrowStyle(this);
        try (InputStream file = getAssets().open("arrow-tests.json");
             Scanner input = new Scanner(file, "UTF-8").useDelimiter("\\A")) {
            JSONObject doc = new JSONObject(input.next());
            if (!BuildConfig.VERSION_NAME.equals(doc.getString("version"))) throw new IllegalStateException();
            checks = doc.getJSONArray("checks");
        } catch (Exception unavailable) {
            Toast.makeText(this,"No checklist for this build",Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        saved = getSharedPreferences("release_tests_" + BuildConfig.VERSION_NAME, MODE_PRIVATE);
        LinearLayout root = style.layout(true);
        root.setBackgroundColor(BG);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        setContentView(root);
        UiHelper.notifyNewRootView(this);
        UiHelper.applyStatusBarPadding(root);
        page = style.layout(true);
        int max = style.dp(640);
        root.addView(page,new LinearLayout.LayoutParams(-1,-1));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int width = Math.min(max,r-l);
            if (width > 0 && page.getLayoutParams().width != width) {
                page.getLayoutParams().width = width;
                page.requestLayout();
            }
        });
        show(saved.getInt("index",0));
    }

    private TextView heading(String label, int size) {
        TextView view = style.text(label,size,TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private String key(int n) { return checks.optJSONObject(n).optString("id"); }
    private String status(int n) { return saved.getString("status_"+key(n), "Pending"); }
    private String note(int n) { return saved.getString("note_"+key(n), ""); }

    private void show(int n) {
        index = Math.min(checks.length(), Math.max(0,n));
        saved.edit().putInt("index",index).apply();
        page.removeAllViews();
        LinearLayout row = style.layout(false);
        int pad = style.dp(10);
        row.setPadding(pad,pad,pad,0);
        ImageButton exit = new ImageButton(this);
        exit.setBackground(style.target(SURFACE,12));
        exit.setImageResource(R.drawable.ar_back);
        exit.setColorFilter(TEXT);
        exit.setContentDescription("Back to settings");
        exit.setOnClickListener(v -> finish());
        row.addView(exit,style.dp(48),style.dp(48));
        TextView title = heading("Arrow "+BuildConfig.VERSION_NAME,18);
        title.setPadding(pad,0,pad,0);
        row.addView(title,style.flex());
        if (index < checks.length()) {
            Button results = style.button("Results", () -> show(checks.length()));
            results.setTag("results");
            style.add(row,results);
        }
        page.addView(row);
        LinearLayout body = style.layout(true);
        ScrollView scroll = style.scroll(body);
        scroll.setTag("checklist-body");
        scroll.setSaveEnabled(false);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if (index == checks.length()) results(body);
        else step(body);
    }

    private void step(LinearLayout body) {
        final int current = index;
        JSONObject check = checks.optJSONObject(current);
        String progress = "CHECK "+(current+1)+" / "+checks.length();
        if (check.optBoolean("optional")) progress += "   ·   OPTIONAL";
        body.addView(style.text(progress,13,ACCENT));
        body.addView(heading(check.optString("title"),23));
        JSONArray steps = check.optJSONArray("steps");
        for (int i=0;i<steps.length();i++) {
            LinearLayout row = style.layout(false);
            row.setGravity(Gravity.TOP);
            row.addView(style.text(Integer.toString(i+1),16,MUTED));
            row.addView(style.text(steps.optString(i),16,TEXT),style.flex());
            body.addView(row);
        }
        LinearLayout expected = style.layout(true);
        expected.setBackground(style.shape(TILE,14));
        int pad = style.dp(10);
        expected.setPadding(pad,pad,pad,pad);
        expected.addView(style.text("Expected",14,ACCENT));
        expected.addView(style.text(check.optString("expect"),16,TEXT));
        style.add(body,expected);
        LinearLayout answers = style.layout(false);
        final Button[] items = new Button[CHOICES.length];
        for (int i=0;i<items.length;i++) {
            String label = CHOICES[i];
            Button item = style.button(label, () -> {
                saved.edit().putString("status_"+key(current),label).apply();
                for (Button b : items) style.style(b,label.contentEquals(b.getText()));
            });
            items[i] = item;
            item.setTag("answer-"+label);
            item.setMinHeight(style.dp(48));
            item.setPadding(0,0,0,0);
            style.style(item,label.equals(status(current)));
            LinearLayout.LayoutParams lp = style.flex();
            lp.setMargins(style.dp(2),style.dp(8),style.dp(2),style.dp(4));
            answers.addView(item,lp);
        }
        body.addView(answers);
        body.addView(noteField("note","note_"+key(current),"Optional notes · What happened?",
                "Notes for "+check.optString("title")));
        LinearLayout controls = style.layout(false);
        if (index>0) style.add(controls,style.button("Previous", () -> show(current-1)));
        Button next = style.button(index+1==checks.length() ? "See results" : "Next", () -> show(current+1));
        next.setTag("next");
        style.style(next,true);
        LinearLayout.LayoutParams advance = style.flex();
        advance.setMargins(style.dp(5),0,0,0);
        controls.addView(next,advance);
        style.add(body,controls);
        body.addView(style.text("Answers save on this phone. When you finish, tap Results, then Copy results.",13,MUTED));
    }

    private EditText noteField(String tag,String field,String hint,String description) {
        EditText notes = new EditText(this);
        notes.setTag(tag);
        notes.setHint(hint);
        notes.setContentDescription(description);
        notes.setTextSize(15);
        notes.setMinHeight(style.dp(54));
        notes.setTextColor(TEXT);
        notes.setHintTextColor(MUTED);
        notes.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        notes.setText(saved.getString(field,""));
        notes.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {}
            @Override public void afterTextChanged(Editable s) {
                saved.edit().putString(field,s.toString()).apply();
            }
        });
        return notes;
    }

    private void results(LinearLayout body) {
        int pass=0, issue=0, skip=0;
        for (int i=0;i<checks.length();i++) {
            switch (status(i)) {
                case "Pass": pass++; break;
                case "Issue": issue++; break;
                case "Skip": skip++; break;
            }
        }
        String counts = pass+" passed · "+issue+(issue == 1 ? " issue · " : " issues · ")+skip+" skipped · "+
                (checks.length()-pass-issue-skip)+" pending";
        body.addView(heading("Your results",23));
        body.addView(style.text(counts,15,ACCENT));
        StringBuilder report = new StringBuilder("ARROW "+BuildConfig.VERSION_NAME+"  |  TEST RESULTS\n"+
                Build.MODEL+" · Android "+Build.VERSION.RELEASE+"\n"+counts+"\n");
        body.addView(heading("Anything else? (optional)",16));
        EditText extra = noteField("observations","observations","Leave blank if the checks covered everything.",
                "Anything else about this build");
        body.addView(extra);
        body.addView(style.text("Tap a check below to edit it. To share, copy the results and paste them into your message. The copy includes your device, Android version and notes.",14,MUTED));
        TextView confirmation = style.text("Copied. Paste into your message when ready.",14,ACCENT);
        confirmation.setTag("copied");
        confirmation.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        confirmation.setVisibility(View.GONE);
        Runnable hideConfirmation = () -> confirmation.setVisibility(View.GONE);
        Button copy = style.button("Copy results", () -> {
            ClipboardManager clipboard = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            String observation = extra.getText().toString().trim();
            String content = report.toString() + (observation.isEmpty() ? "" :
                    "\n\nUnexpected observations\n"+observation);
            clipboard.setPrimaryClip(ClipData.newPlainText("Arrow "+BuildConfig.VERSION_NAME+" test results",content));
            confirmation.setVisibility(View.VISIBLE);
            confirmation.removeCallbacks(hideConfirmation);
            confirmation.postDelayed(hideConfirmation,3000);
        });
        copy.setTag("copy");
        style.style(copy,true);
        style.add(body,copy);
        body.addView(confirmation);
        for (int i=0;i<checks.length();i++) {
            final int current = i;
            String title = key(i)+"  "+checks.optJSONObject(i).optString("title")+" · "+status(i);
            report.append("\n").append(title);
            if (!note(i).trim().isEmpty()) report.append("\n  ").append(note(i).trim());
            Button row = style.button(title, () -> show(current));
            row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            row.setTag("review-"+key(i));
            if ("Issue".equals(status(i))) row.setTextColor(DANGER);
            style.add(body,row);
            if (!note(i).trim().isEmpty()) body.addView(style.text(note(i),14,MUTED));
        }
        Button reset = style.button("Clear this report", () -> new AlertDialog.Builder(this)
                .setTitle("Clear saved results?").setMessage("This removes your answers, notes and observations for this version only.")
                .setNegativeButton("Cancel",null).setPositiveButton("Clear", (d,v) -> {
                    saved.edit().clear().apply();
                    show(0);
                }).show());
        reset.setTag("reset");
        reset.setTextColor(DANGER);
        style.add(body,reset);
    }
}
