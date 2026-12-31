package com.limelight.ui;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import com.limelight.R;

/** Colors and opacity for the selection. It takes the place of the action row, so the preview stays in sight. */
final class ArrowStylePanel extends ArrowStyle {
    /** The slider starts here. Properties still takes any number. */
    static final int FAINTEST=10;
    final LinearLayout view;
    final SeekBar slider;
    private final ArrowBoard board;
    private final Runnable settle,preview,changed;
    private final Button[] swatches=new Button[ArrowTint.values().length];
    private final Button original,all;
    private final TextView value;
    private final ArrowStyleSample sample;
    private final View colors;
    private final LinearLayout second;
    private Boolean compact;

    /**
     * @param settle ends an unfinished drag in the preview
     * @param preview redraws after each step of the slider
     * @param changed updates the whole editor after an edit
     */
    ArrowStylePanel(Activity a,ArrowBoard board,Runnable settle,Runnable preview,Runnable changed,Runnable everywhere,Runnable done){
        super(a);
        this.board=board;this.settle=settle;this.preview=preview;this.changed=changed;
        view=layout(true);view.setTag("style.panel");
        LinearLayout row=layout(false);
        sample=new ArrowStyleSample(a).show(board);
        row.addView(sample,new LinearLayout.LayoutParams(dp(92),dp(44)));
        for(ArrowTint tint:ArrowTint.values()){
            Button b=button("",()->{settle.run();board.setColor(tint);changed.run();});
            b.setTag("tint."+tint.name());
            b.setContentDescription(a.getString(tint.label));
            b.setPadding(0,0,0,0);
            swatches[tint.ordinal()]=b;
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(42),dp(42));p.setMargins(dp(3),dp(3),dp(3),dp(3));
            row.addView(b,p);
        }
        original=button(a.getString(R.string.ar_style_default),()->{settle.run();board.originalStyle();changed.run();});
        original.setTag("style.default");add(row,original);
        all=button(a.getString(R.string.ar_style_all),()->{settle.run();everywhere.run();});
        all.setTag("style.all");add(row,all);
        HorizontalScrollView strip=strip(row);
        strip.setHorizontalFadingEdgeEnabled(true);strip.setFadingEdgeLength(dp(20));
        colors=strip;
        second=layout(false);
        value=text("",13,TEXT);value.setTag("style.value");value.setMaxLines(2);
        slider=new androidx.appcompat.widget.AppCompatSeekBar(a){
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                // The row around it must not scroll away with the drag.
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN && getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)board.end(true);
                return super.dispatchTouchEvent(e);
            }
        };
        slider.setMax(100-FAINTEST);
        slider.setTag("style.opacity");
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private boolean dragging;
            @Override public void onStartTrackingTouch(SeekBar s){settle.run();board.beginOpacity();dragging=true;}
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user){
                if(!user)return;
                // Keys and accessibility services move it without a drag. Each step is its own edit.
                if(!dragging){settle.run();board.beginOpacity();}
                board.dragOpacity(progress+FAINTEST);
                if(!dragging){board.end(false);changed.run();return;}
                name();sample.invalidate();preview.run();
            }
            @Override public void onStopTrackingTouch(SeekBar s){dragging=false;board.end(false);changed.run();}
        });
        second.addView(value,new LinearLayout.LayoutParams(dp(112),-2));
        second.addView(slider,new LinearLayout.LayoutParams(0,dp(44),1));
        Button close=button(a.getString(R.string.ar_try_done),done);close.setTag("style.done");
        style(close,true);add(second,close);
        compact(false);
    }
    /** One row where height is scarce, two everywhere else. */
    void compact(boolean on){
        if(compact!=null && compact==on)return;
        compact=on;
        view.removeAllViews();
        view.setOrientation(on?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.addView(colors,on?flex():new LinearLayout.LayoutParams(-1,-2));
        view.addView(second,on?flex():new LinearLayout.LayoutParams(-1,-2));
    }
    private void name(){
        if(board.selection.isEmpty()){value.setText(R.string.ar_style_none);return;}
        ArrowTint color=board.color();
        int opacity=board.opacity();
        String mixed=a.getString(R.string.ar_style_mixed);
        value.setText(color==null && opacity<0?mixed:(color==null?mixed:a.getString(color.label))+"  ·  "+(opacity<0?mixed:opacity+"%"));
        slider.setContentDescription(a.getString(R.string.ar_style_opacity,opacity<0?mixed:opacity+"%"));
        spoken(slider,opacity<0?mixed:opacity+"%");
    }
    void refresh(){
        boolean any=!board.selection.isEmpty();
        ArrowTint color=board.color();
        for(ArrowTint tint:ArrowTint.values()){
            Button b=swatches[tint.ordinal()];
            boolean on=color==tint;
            GradientDrawable dot=shape(0xff000000|tint.rest,21);
            dot.setStroke(dp(on?3:1),on?TEXT:0x66f5edf3);
            GradientDrawable focus=shape(0xff000000|tint.rest,21);focus.setStroke(dp(3),ACCENT);
            android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
            states.addState(new int[]{android.R.attr.state_focused},focus);
            states.addState(new int[0],dot);
            b.setBackground(states);
            // The ring alone would be hard to tell apart for some people.
            b.setText(on?"✓":"");b.setTextColor(TEXT);b.setSelected(on);
            enabled(b,any);
        }
        boolean plain=color==ArrowTint.ORIGINAL && board.opacity()==100;
        for(Button b:new Button[]{original,all}){
            boolean value=any && (b==all || !plain);
            enabled(b,value);
        }
        slider.setEnabled(any);
        int opacity=board.opacity();
        // A mixed selection shows its first control until someone moves the slider.
        if(any)slider.setProgress(Math.max(0,(opacity<0?board.item(board.first()).opacity:opacity)-FAINTEST));
        slider.setAlpha(any?(opacity<0?.55f:1):FADED);
        name();
        sample.invalidate();
    }
}
