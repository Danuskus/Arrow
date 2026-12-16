package com.limelight.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

class ArrowStyle {
    static final int ACCENT=0xfff29abb, TEXT=0xfff5edf3, MUTED=0xffcba6d9, BG=0xff120d12, TILE=0xff3a1b37;
    static final int SURFACE=0xff251421, SELECTED=0xff65305a, DANGER=0xffff858f;
    final Activity a;
    ArrowStyle(Activity activity){a=activity;}
    int dp(float n){return Math.round(a.getResources().getDisplayMetrics().density*n);}
    LinearLayout layout(boolean column){
        LinearLayout l=new LinearLayout(a);
        l.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        if(!column)l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}
    LinearLayout.LayoutParams cell(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);p.setMargins(dp(2),0,dp(2),0);return p;}
    TextView text(String label,int size,int color){
        TextView t=new TextView(a); t.setText(label);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(dp(5),dp(5),dp(5),dp(5));return t;
    }
    GradientDrawable shape(int color,int r){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(r));d.setColor(color);return d;
    }
    android.graphics.drawable.Drawable target(int color,int radius){
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        GradientDrawable focus=shape(color,radius);
        focus.setStroke(dp(2),color==ACCENT?TEXT:ACCENT);
        states.addState(new int[]{android.R.attr.state_focused},focus);
        states.addState(new int[0],shape(color,radius));
        return new RippleDrawable(ColorStateList.valueOf(0x44f29abb),states,null);
    }
    void style(Button b,boolean on){
        b.setBackground(target(on?ACCENT:TILE,10));
        b.setTextColor(on?0xff251421:TEXT);
        b.setSelected(on);
    }
    Button button(String name,Runnable action){
        Button b=new Button(a);b.setText(name);b.setTextSize(13);b.setAllCaps(false);b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinWidth(dp(38));b.setMinimumWidth(dp(38));b.setMinimumHeight(dp(40));b.setMinHeight(dp(40));
        b.setPadding(dp(10),dp(5),dp(10),dp(5));style(b,false);
        b.setOnClickListener(v->action.run());return b;
    }
    void add(LinearLayout row,View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(row.getOrientation()==LinearLayout.VERTICAL?-1:-2,-2);
        p.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(v,p);
    }
    CheckBox check(String name,boolean value){
        CheckBox b=new CheckBox(a);b.setText(name);b.setTextColor(TEXT);b.setTextSize(14);b.setMinHeight(dp(42));
        b.setButtonTintList(ColorStateList.valueOf(ACCENT));b.setChecked(value);return b;
    }
    ScrollView scroll(LinearLayout body){
        ScrollView s=new ScrollView(a);s.setBackgroundColor(BG);s.setPadding(dp(14),dp(10),dp(14),dp(10));s.addView(body);return s;
    }
    HorizontalScrollView strip(LinearLayout row){
        HorizontalScrollView s=new HorizontalScrollView(a);s.setHorizontalScrollBarEnabled(false);s.addView(row);return s;
    }
}
