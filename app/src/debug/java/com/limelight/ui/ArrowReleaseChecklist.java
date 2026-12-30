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
import org.json.JSONException;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.Scanner;

import static com.limelight.ui.ArrowStyle.*;

/** One build's checklist and notes. Copy is the only way results leave this screen. */
public final class ArrowReleaseChecklist extends AppCompatActivity {
    private static final String[] CHOICES = {"Pass", "Issue", "Skip"};
    private static final String[] SCREENS = {"Folded", "Unfolded", "Both", "N/A"};
    private JSONObject form;
    private String label;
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
            if (!BuildConfig.VERSION_NAME.equals(doc.getString("version")) || BuildConfig.VERSION_CODE != doc.getInt("build"))
                throw new IllegalStateException();
            form = doc;
            label = doc.getString("label");
            checks = new JSONArray();
            JSONArray groups = doc.getJSONArray("groups");
            for (int g=0;g<groups.length();g++) {
                JSONObject group = groups.getJSONObject(g);
                JSONArray items = group.getJSONArray("checks");
                for (int i=0;i<items.length();i++) checks.put(items.getJSONObject(i).put("group",group.getString("name")));
            }
        } catch (Exception unavailable) {
            Toast.makeText(this,"No checklist for this build",Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        // Each build keeps its own file, so an earlier report is never replaced.
        saved = getSharedPreferences("release_tests_" + BuildConfig.VERSION_NAME + "_" + BuildConfig.VERSION_CODE, MODE_PRIVATE);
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
    private int find(String id) {
        for (int i=0;i<checks.length();i++) if (key(i).equals(id)) return i;
        throw new IllegalArgumentException(id);
    }
    private String screen(int n) { return saved.getString("screen_"+key(n), checks.optJSONObject(n).optString("screen")); }
    private final ArrowTestReport.Answers answers = new ArrowTestReport.Answers() {
        @Override public String result(String id) { return status(find(id)); }
        @Override public String screen(String id) { return ArrowReleaseChecklist.this.screen(find(id)); }
        @Override public String notes(String id) { return note(find(id)); }
    };
    private String report() {
        try {
            return ArrowTestReport.write(form,Build.MODEL+" · Android "+Build.VERSION.RELEASE,answers,saved.getString("observations",""));
        } catch (JSONException broken) { throw new IllegalStateException(broken); }
    }
    private String totals() {
        try { return ArrowTestReport.totals(form,answers); }
        catch (JSONException broken) { throw new IllegalStateException(broken); }
    }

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
        TextView title = heading("Arrow "+label+" · Build "+BuildConfig.VERSION_CODE,18);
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
        if (current == 0) {
            body.addView(heading(form.optString("title"),23));
            body.addView(style.text(form.optString("summary"),15,TEXT));
            body.addView(style.text(form.optString("time"),14,MUTED));
        }
        String progress = check.optString("group")+"   ·   "+(current+1)+" of "+checks.length();
        if (check.optBoolean("optional")) progress += "   ·   Optional";
        body.addView(style.text(progress,13,ACCENT));
        body.addView(heading(check.optString("title"),20));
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
            String choice = CHOICES[i];
            Button item = style.button(choice, () -> {
                // A second tap takes the answer back.
                String next = choice.equals(status(current)) ? "Pending" : choice;
                saved.edit().putString("status_"+key(current),next).apply();
                for (Button b : items) style.style(b,next.contentEquals(b.getText()));
            });
            items[i] = item;
            item.setTag("answer-"+choice);
            item.setMinHeight(style.dp(48));
            item.setPadding(0,0,0,0);
            style.style(item,choice.equals(status(current)));
            LinearLayout.LayoutParams lp = style.flex();
            lp.setMargins(style.dp(2),style.dp(8),style.dp(2),style.dp(4));
            answers.addView(item,lp);
        }
        body.addView(answers);
        body.addView(style.text("Screen",13,MUTED));
        LinearLayout places = style.layout(false);
        final Button[] options = new Button[SCREENS.length];
        for (int i=0;i<options.length;i++) {
            String place = SCREENS[i];
            Button option = style.button(place, () -> {
                saved.edit().putString("screen_"+key(current),place).apply();
                for (Button b : options) style.style(b,place.contentEquals(b.getText()));
            });
            options[i] = option;
            option.setTag("screen-"+place);
            option.setMinHeight(style.dp(48));
            style.style(option,place.equals(screen(current)));
            style.add(places,option);
        }
        body.addView(style.strip(places));
        body.addView(noteField("note","note_"+key(current),"Notes (optional)",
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
        body.addView(style.text("Answers save on this phone. When you finish, tap Results.",13,MUTED));
    }

    /** Writes the clipboard and never reads it. Android reports a refusal as an exception. */
    private boolean copy(String content) {
        try {
            ClipboardManager clipboard = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("Arrow "+label+" results",content));
            return true;
        } catch (RuntimeException refused) { return false; }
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
        body.addView(heading("Your results",23));
        body.addView(style.text(totals(),15,ACCENT));
        body.addView(style.text("Anything else? (optional)",14,MUTED));
        EditText extra = noteField("observations","observations","Leave blank if the checks covered everything.",
                "Anything else about this build");
        body.addView(extra);
        body.addView(style.text("This is what you copy",14,MUTED));
        // Selectable, so the report can still be copied by hand if Android refuses.
        EditText preview = new EditText(this);
        preview.setTag("report");
        preview.setContentDescription("Report preview");
        preview.setTextColor(TEXT);
        preview.setTextSize(14);
        preview.setKeyListener(null);
        preview.setTextIsSelectable(true);
        preview.setSaveEnabled(false);
        preview.setBackground(style.shape(TILE,14));
        int pad = style.dp(12);
        preview.setPadding(pad,pad,pad,pad);
        preview.setText(report());
        style.add(body,preview);

        // Outside the scrolling part, so it is always in reach.
        LinearLayout bar = style.layout(true);
        bar.setPadding(pad,style.dp(4),pad,style.dp(8));
        TextView confirmation = style.text("",14,ACCENT);
        confirmation.setTag("copied");
        confirmation.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        confirmation.setVisibility(View.GONE);
        Button copy = style.button("Copy Arrow "+label+" results", () -> {
            String content = report();
            preview.setText(content);
            boolean done = copy(content);
            confirmation.setText(done ? "Arrow "+label+" · Build "+BuildConfig.VERSION_CODE+" copied. Paste it into your message." :
                    "Android blocked copying. The report is selected, so choose Copy in its menu.");
            confirmation.setVisibility(View.VISIBLE);
            if (!done) {
                preview.requestFocus();
                preview.selectAll();
            }
        });
        copy.setTag("copy");
        copy.setTextSize(15);
        copy.setMinHeight(style.dp(50));
        style.style(copy,true);
        style.add(bar,copy);
        bar.addView(confirmation);
        page.addView(bar);
        extra.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {}
            @Override public void afterTextChanged(Editable s) {
                // The note is saved first. What was copied is no longer the latest report.
                confirmation.setVisibility(View.GONE);
                preview.setText(report());
            }
        });
        body.addView(style.text("Tap a check to change it",14,MUTED));
        for (int i=0;i<checks.length();i++) {
            final int current = i;
            Button row = style.button(key(i)+"  "+checks.optJSONObject(i).optString("title")+" · "+status(i), () -> show(current));
            row.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            row.setMinHeight(style.dp(48));
            row.setTag("review-"+key(i));
            if ("Issue".equals(status(i))) row.setTextColor(DANGER);
            style.add(body,row);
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
