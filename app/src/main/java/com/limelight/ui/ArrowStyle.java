package com.limelight.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/**
 * The parts that every Arrow screen is made from. docs/visual-style.md says when to use which.
 * Resources with the same colors and corners serve the XML screens: colors.xml, ar_card.xml and ar_dialog_action.xml.
 */
class ArrowStyle {
    static final int ACCENT=0xfff29abb, TEXT=0xfff5edf3, MUTED=0xffcba6d9, BG=0xff120d12, TILE=0xff3a1b37;
    static final int SURFACE=0xff251421, SELECTED=0xff65305a, DANGER=0xffff858f;
    /** Text and icons on an ACCENT fill. */
    static final int INK=SURFACE;
    private static final int TRACK_ON=0xff92446d, TRACK_OFF=0xff70586c;
    /** Corners: buttons and rows, then cards and floating panels. */
    static final int CONTROL=12, PANEL=16;
    static final float FADED=.45f;
    final Context c;
    /** Null where only parts are drawn and no dialog opens. */
    final Activity a;
    ArrowStyle(Activity activity){a=activity;c=activity;}
    ArrowStyle(Context context){a=null;c=context;}
    int dp(float n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    LinearLayout layout(boolean column){
        LinearLayout l=new LinearLayout(c);
        l.setOrientation(column?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        if(!column)l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}
    LinearLayout.LayoutParams cell(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);p.setMargins(dp(2),0,dp(2),0);return p;}
    TextView text(String label,int size,int color){
        TextView t=new TextView(c); t.setText(label);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(dp(5),dp(5),dp(5),dp(5));return t;
    }
    GradientDrawable shape(int color,int r){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(r));d.setColor(color);return d;
    }
    /** Anything that can be pressed: a ripple for touch and an outline while a keyboard or gamepad is on it. */
    Drawable target(int color,int radius){return target(shape(color,radius),color,radius);}
    private Drawable target(Drawable rest,int color,int radius){
        StateListDrawable states=new StateListDrawable();
        GradientDrawable focus=shape(color,radius);
        focus.setStroke(dp(2),color==ACCENT?TEXT:ACCENT);
        states.addState(new int[]{android.R.attr.state_focused},focus);
        states.addState(new int[0],rest);
        // A clear button has no shape of its own, so the ripple needs one to stay inside.
        return new RippleDrawable(ColorStateList.valueOf(0x44f29abb),states,shape(0xffffffff,radius));
    }
    /** The open place in a list or a row of tabs. The bar says so without relying on color. */
    Drawable current(boolean bottom,int radius){
        StateListDrawable states=new StateListDrawable();
        GradientDrawable focus=shape(SELECTED,radius);
        focus.setStroke(dp(2),ACCENT);
        states.addState(new int[]{android.R.attr.state_focused},new LayerDrawable(new Drawable[]{focus,new Bar(bottom)}));
        states.addState(new int[0],new LayerDrawable(new Drawable[]{shape(SELECTED,radius),new Bar(bottom)}));
        return new RippleDrawable(ColorStateList.valueOf(0x44f29abb),states,shape(0xffffffff,radius));
    }
    private final class Bar extends Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean bottom;
        Bar(boolean bottom){this.bottom=bottom;paint.setColor(ACCENT);}
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();
            float thick=dp(3),gap=dp(4),r=thick/2;
            if(bottom){
                float half=Math.min(dp(12),b.width()/4f);
                canvas.drawRoundRect(b.exactCenterX()-half,b.bottom-gap-thick,b.exactCenterX()+half,b.bottom-gap,r,r,paint);
            }else{
                boolean rtl=c.getResources().getConfiguration().getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
                float half=Math.min(dp(11),b.height()/4f),left=rtl?b.right-gap-thick:b.left+gap;
                canvas.drawRoundRect(left,b.exactCenterY()-half,left+thick,b.exactCenterY()+half,r,r,paint);
            }
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    void style(Button b,boolean on){
        b.setBackground(target(on?ACCENT:TILE,CONTROL));
        b.setTextColor(on?INK:TEXT);
        b.setSelected(on);
    }
    /** Ends or removes something. The outline sets it apart as well as the color. */
    Drawable danger(int radius){
        GradientDrawable edge=shape(TILE,radius);edge.setStroke(dp(1),DANGER);
        return target(edge,TILE,radius);
    }
    void danger(Button b){b.setBackground(danger(CONTROL));b.setTextColor(DANGER);}
    void enabled(View v,boolean on){v.setEnabled(on);v.setAlpha(on?1f:FADED);}
    ImageView icon(int image,int color,int size){
        ImageView v=new ImageView(c);v.setImageResource(image);v.setColorFilter(color);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return v;
    }
    /** A small icon beside the words of a button. */
    Drawable symbol(int image,int color){
        Drawable d=androidx.appcompat.content.res.AppCompatResources.getDrawable(c,image).mutate();
        d.setBounds(0,0,dp(20),dp(20));
        d.setTint(color);
        return d;
    }
    /** A wide button that starts with its icon, as rows of a dialog do. */
    Button row(int image,String name,Runnable action){
        Button b=button(name,action);
        b.setTextSize(14);
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setPaddingRelative(dp(12),dp(6),dp(12),dp(6));
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setCompoundDrawablePadding(dp(10));
        b.setCompoundDrawablesRelative(symbol(image,ACCENT),null,null,null);
        return b;
    }
    TextView section(String name){
        TextView t=text(name,13,ACCENT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(4),dp(12),dp(4),dp(5));
        androidx.core.view.ViewCompat.setAccessibilityHeading(t,true);
        return t;
    }
    /** The value a slider stands for. Its position alone would be read as another percentage. */
    static void spoken(SeekBar bar,String value){
        if(android.os.Build.VERSION.SDK_INT>=30)bar.setStateDescription(value);
    }
    void tint(Switch s,boolean on){
        if(android.os.Build.VERSION.SDK_INT<23)return;
        s.setThumbTintList(ColorStateList.valueOf(on?ACCENT:MUTED));
        s.setTrackTintList(ColorStateList.valueOf(on?TRACK_ON:TRACK_OFF));
    }
    Button button(String name,Runnable action){
        Button b=new Button(c);b.setText(name);b.setTextSize(13);b.setAllCaps(false);b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinWidth(dp(38));b.setMinimumWidth(dp(38));b.setMinimumHeight(dp(44));b.setMinHeight(dp(44));
        b.setPadding(dp(10),dp(5),dp(10),dp(5));style(b,false);
        b.setOnClickListener(v->action.run());return b;
    }
    void add(LinearLayout row,View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(row.getOrientation()==LinearLayout.VERTICAL?-1:-2,-2);
        p.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(v,p);
    }
    CheckBox check(String name,boolean value){
        CheckBox b=new CheckBox(c);b.setText(name);b.setTextColor(TEXT);b.setTextSize(14);b.setMinHeight(dp(48));
        b.setButtonTintList(ColorStateList.valueOf(ACCENT));b.setChecked(value);return b;
    }
    ScrollView scroll(LinearLayout body){
        ScrollView s=new ScrollView(c);s.setPadding(dp(14),dp(10),dp(14),dp(10));s.addView(body);return s;
    }
    HorizontalScrollView strip(LinearLayout row){
        HorizontalScrollView s=new HorizontalScrollView(c);s.setHorizontalScrollBarEnabled(false);s.addView(row);return s;
    }
}
