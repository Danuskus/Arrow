package com.limelight.ui;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import com.limelight.R;

/** The same pages in a column on a phone, or beside the illustration in a wide window. */
final class ArrowTutorialPage extends ArrowStyle {
    private static final int[] TITLES = {R.string.tour_welcome, R.string.tour_toolbar,
            R.string.tour_profiles, R.string.tour_displays, R.string.tour_end};
    private static final int[] INTRO = {R.string.tour_welcome_intro, R.string.tour_toolbar_intro,
            R.string.tour_profiles_intro, R.string.tour_displays_intro, R.string.tour_end_intro};
    private static final int[] TAB_ICONS = {R.drawable.ar_gamepad, R.drawable.ar_keyboard,
            R.drawable.ar_display, R.drawable.ar_session};
    private static final int[] TABS = {R.string.ar_controls, R.string.ar_typing,
            R.string.ar_display, R.string.ar_session};
    private static final int[] DETAILS = {R.string.tour_example_controls, R.string.tour_example_typing,
            R.string.tour_example_display, R.string.tour_example_session};
    private final Bundle practice;
    private ArrowQuickControls bar;
    private LinearLayout example;
    private View cover;
    private boolean supported;

    ArrowTutorialPage(Activity activity, Bundle practice) {
        super(activity);
        this.practice = practice;
    }

    ImageView icon(int id, int color, int size) {
        ImageView image = new ImageView(a);
        image.setImageResource(id);
        image.setColorFilter(color);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));
        return image;
    }

    private TextView label(int id, int size, int color, boolean bold) {
        TextView t = text(a.getString(id),size,color);
        t.setPadding(0,0,0,0);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private View tip(LinearLayout column, int icon, int name, int explanation) {
        LinearLayout line = layout(false);
        line.setGravity(Gravity.TOP);
        line.setPadding(0,dp(7),0,dp(7));
        ImageView mark = icon(icon,name==R.string.tour_quit ? DANGER : ACCENT,38);
        mark.setPadding(dp(8),dp(8),dp(8),dp(8));
        mark.setBackground(shape(TILE,12));
        line.addView(mark);
        LinearLayout copy = layout(true);
        copy.setPaddingRelative(dp(12),0,0,0);
        copy.addView(label(name,16,TEXT,true));
        TextView detail = label(explanation,15,MUTED,false);
        detail.setPadding(0,dp(3),0,0);
        detail.setLineSpacing(0,1.07f);
        copy.addView(detail);
        line.addView(copy,flex());
        column.addView(line);
        return line;
    }

    View create(int index) {
        bar = null;
        example = null;
        cover = null;
        LinearLayout lead = layout(true);
        LinearLayout tips = layout(true);
        LinearLayout body = new LinearLayout(a) {
            @Override protected void onMeasure(int width, int height) {
                int available = MeasureSpec.getSize(width);
                boolean wide = available >= dp(620);
                setOrientation(wide ? HORIZONTAL : VERTICAL);
                int column = wide ? (available-dp(28))/2 : LayoutParams.MATCH_PARENT;
                lead.getLayoutParams().width = column;
                tips.getLayoutParams().width = column;
                super.onMeasure(width,height);
            }
        };
        body.setPadding(0,dp(6),0,dp(6));
        body.setGravity(Gravity.CENTER);
        body.addView(lead,-1,-2);
        body.addView(new View(a),dp(28),dp(8));
        body.addView(tips,-1,-2);
        TextView heading = label(TITLES[index],26,TEXT,true);
        heading.setTag("tour-heading");
        ViewCompat.setAccessibilityHeading(heading,true);
        ViewCompat.setAccessibilityPaneTitle(body,heading.getText());
        lead.addView(heading);
        TextView intro = label(INTRO[index],16,MUTED,false);
        intro.setPadding(0,dp(5),0,dp(12));
        lead.addView(intro);
        if (index==1) lead.addView(practice());
        else lead.addView(illustration(index),-1,dp(120));
        switch (index) {
            case 0:
                tip(tips,R.drawable.ar_display,R.string.tour_host,R.string.tour_host_body);
                tip(tips,R.drawable.ar_keys,R.string.tour_pair,R.string.tour_pair_body);
                tip(tips,R.drawable.ar_check,R.string.tour_access,R.string.tour_access_body);
                break;
            case 1:
                tip(tips,R.drawable.arrow_drag_handle,R.string.tour_grip,R.string.tour_grip_body);
                tip(tips,R.drawable.ar_menu,R.string.tour_open,R.string.tour_open_body);
                tip(tips,R.drawable.arrow_settings,R.string.tour_customize,R.string.tour_customize_body);
                break;
            case 2:
                tip(tips,R.drawable.ar_profiles,R.string.tour_control,R.string.tour_control_body);
                tip(tips,R.drawable.ar_edit,R.string.tour_layout,R.string.tour_layout_body);
                tip(tips,R.drawable.ar_bolt,R.string.tour_modes,R.string.tour_modes_body);
                break;
            case 3:
                tip(tips,R.drawable.ar_monitor_2,R.string.tour_cycle,R.string.tour_cycle_body);
                tip(tips,R.drawable.ar_zoom,R.string.tour_zoom,R.string.tour_zoom_body);
                cover = tip(tips,R.drawable.ar_cover,R.string.ar_cover,R.string.tour_cover_body);
                cover.setTag("tour-cover");
                showCover(supported);
                break;
            case 4:
                tip(tips,R.drawable.ar_disconnect,R.string.tour_disconnect,R.string.tour_disconnect_body);
                tip(tips,R.drawable.ar_quit,R.string.tour_quit,R.string.tour_quit_body);
                tip(tips,R.drawable.arrow_settings,R.string.tour_settings,R.string.tour_settings_body);
                break;
        }
        return body;
    }

    void showCover(boolean available) {
        supported = available;
        if (cover != null) cover.setVisibility(available ? View.VISIBLE : View.GONE);
    }

    private FrameLayout stage() {
        FrameLayout field = new FrameLayout(a) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                paint.setColor(0x447e496e);
                float step = dp(16);
                for (float x=getWidth()/2f % step + step/2; x<getWidth()-dp(6); x+=step) {
                    for (float y=dp(12); y<=getHeight()-dp(10); y+=step)
                        canvas.drawCircle(x,y,step/16,paint);
                }
            }
        };
        field.setBackground(shape(0xff31172c,20));
        field.setWillNotDraw(false);
        return field;
    }

    private View illustration(int index) {
        FrameLayout field = stage();
        LinearLayout line = layout(false);
        line.setGravity(Gravity.CENTER);
        switch (index) {
            case 0: diagram(line,R.drawable.ar_display,R.drawable.ar_connect,R.drawable.ar_phone); break;
            case 2: diagram(line,R.drawable.ar_gamepad,R.drawable.ar_plus,R.drawable.ar_keyboard); break;
            case 3: diagram(line,R.drawable.ar_monitor_1,R.drawable.ar_swap,R.drawable.ar_monitor_2); break;
            default: diagram(line,R.drawable.ar_disconnect,R.drawable.ar_menu,R.drawable.ar_quit);
        }
        field.addView(line,-1,-1);
        return field;
    }

    private void diagram(LinearLayout line, int left, int center, int right) {
        for (int id : new int[]{left,center,right}) {
            boolean middle = id==center;
            ImageView item = icon(id,id==R.drawable.ar_quit ? DANGER : middle ? ACCENT : TEXT,64);
            if (middle) {
                item.setBackground(shape(SELECTED,24));
                item.setPadding(dp(10),dp(10),dp(10),dp(10));
                line.addView(item,dp(46),dp(46));
            } else {
                item.setScaleType(ImageView.ScaleType.FIT_CENTER);
                item.setPadding(dp(10),dp(5),dp(10),dp(5));
                line.addView(item,new LinearLayout.LayoutParams(0,dp(64),1));
            }
        }
    }

    private LinearLayout practice() {
        LinearLayout panel = layout(true);
        panel.setTag("tour-practice");
        FrameLayout field = stage();
        TextView tag = label(R.string.tour_practice,11,ACCENT,true);
        tag.setLetterSpacing(.12f);
        tag.setPadding(dp(14),dp(10),0,0);
        field.addView(tag,-2,-2);
        bar = ArrowQuickControls.practice(a,practice,() -> openExample(0),() -> openExample(4));
        field.addView(bar,-2,-2);
        panel.addView(field,-1,dp(148));
        example = layout(true);
        example.setBackground(shape(SURFACE,16));
        example.setPadding(dp(8),dp(8),dp(8),dp(10));
        example.setTag("tour-example");
        panel.addView(example);
        int selected = practice.getInt("example",-1);
        if (selected>=0) openExample(selected);
        else example.setVisibility(View.GONE);
        return panel;
    }

    private void openExample(int selected) {
        practice.putInt("example",selected);
        ((View)bar.getParent()).setVisibility(View.GONE);
        example.setVisibility(View.VISIBLE);
        example.removeAllViews();
        LinearLayout top = layout(false);
        for (int i=0; i<TABS.length && selected!=4; i++) {
            final int tab = i;
            ImageButton button = exampleButton(TAB_ICONS[i],TABS[i],() -> openExample(tab));
            button.setTag("tour-tab-"+i);
            button.setSelected(i==selected);
            if (i==selected) {
                button.setBackground(target(SELECTED,14));
                button.setColorFilter(ACCENT);
            }
            top.addView(button,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        if (selected==4) top.addView(icon(R.drawable.arrow_settings,ACCENT,24),flex());
        ImageButton close = exampleButton(R.drawable.ar_close,R.string.ar_close,this::closeExample);
        close.setTag("tour-close");
        top.addView(close,dp(48),dp(48));
        example.addView(top);
        example.addView(text(a.getString(selected==4 ? R.string.ar_toolbar : TABS[selected]),16,ACCENT));
        example.addView(text(a.getString(selected==4 ? R.string.tour_customize_body : DETAILS[selected]),15,TEXT));
        example.setMinimumHeight(dp(148));
    }

    private ImageButton exampleButton(int icon, int name, Runnable action) {
        ImageButton b = new ImageButton(a);
        b.setImageResource(icon);
        b.setColorFilter(TEXT);
        b.setContentDescription(a.getString(name));
        b.setBackground(target(0,14));
        b.setOnClickListener(v -> action.run());
        androidx.appcompat.widget.TooltipCompat.setTooltipText(b,b.getContentDescription());
        return b;
    }

    boolean closeExample() {
        if (example==null || example.getVisibility()!=View.VISIBLE) return false;
        practice.remove("example");
        example.setVisibility(View.GONE);
        ((View)bar.getParent()).setVisibility(View.VISIBLE);
        return true;
    }

    void savePractice() {
        if (bar != null) bar.savePractice(practice);
    }
}
