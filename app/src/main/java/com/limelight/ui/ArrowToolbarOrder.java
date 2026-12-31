package com.limelight.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import com.limelight.R;
import java.util.List;

/** The reorder surface has no reference to the stream or its input sink. */
final class ArrowToolbarOrder {
    final Context c;
    private final ArrowStyle look;
    final ArrowToolbarSettings settings;
    final Runnable changed;
    final LinearLayout items;
    final ScrollView scroll;
    ArrowToolbarOrder(Context c,ArrowToolbarSettings settings,Runnable changed,ScrollView scroll) {
        this.c=c; look=new ArrowStyle(c); this.settings=settings; this.changed=changed; this.scroll=scroll;
        items=new LinearLayout(c);
        items.setOrientation(LinearLayout.VERTICAL);
    }
    int dp(int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    ImageButton icon(int image,String label) {
        ImageButton b=new ImageButton(c);
        b.setBackground(look.target(0,ArrowStyle.CONTROL));
        b.setImageResource(image);
        b.setImageTintList(ColorStateList.valueOf(ArrowStyle.ACCENT));
        b.setContentDescription(label);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(48)));
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        return b;
    }
    void refresh(){
        items.removeAllViews();
        List<ArrowShortcut> shortcuts=settings.shortcuts();
        List<String> pinned=settings.pins(shortcuts.size());
        List<String> order=settings.order(shortcuts.size());
        for(int part=0;part<2;part++){
            boolean enabled=part==0;
            if(!enabled){
                items.addView(look.section(c.getString(R.string.ar_hidden)));
            }
            for(String key:enabled?pinned:order){
                if(!enabled && pinned.contains(key))continue;
                int index=pinned.indexOf(key);
                LinearLayout row=new LinearLayout(c);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setTag("order."+key);
                int slot=key.startsWith("slot")?key.charAt(4)-'0':-1;
                int display=ArrowActions.number(key);
                // Show unpinned numbers only in Display, keeping the toolbar list short.
                if(!enabled && display>0)continue;
                String label=display>0?c.getString(R.string.arrow_monitor_number,display):
                        slot<0?c.getString(ArrowActions.title(key)):shortcuts.get(slot).label;
                int image=display>0?ArrowActions.displayIcon(display):
                        slot<0?ArrowActions.icon(key):ArrowActions.symbol(shortcuts.get(slot),slot);
                if(enabled){
                    ImageButton handle=icon(R.drawable.arrow_drag_handle,c.getString(R.string.ar_drag_handle)+" "+label);
                    drag(handle,row,pinned,index);
                    row.addView(handle);
                }
                ImageButton glyph=icon(image,label);
                glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                glyph.setFocusable(false);glyph.setClickable(false);
                row.addView(glyph,new LinearLayout.LayoutParams(dp(29),dp(42)));
                TextView name=new TextView(c);
                name.setText(label);name.setTextSize(15);name.setTextColor(ArrowStyle.TEXT);name.setPadding(dp(5),0,0,0);
                row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                if(enabled){
                    for(int delta:new int[]{-1,1}){
                        ImageButton step=icon(delta<0?R.drawable.ar_up:R.drawable.ar_down,
                                c.getString(delta<0?R.string.ar_move_up:R.string.ar_move_down)+" "+label);
                        boolean valid=index+delta>=0 && index+delta<pinned.size();
                        androidx.appcompat.widget.TooltipCompat.setTooltipText(step,step.getContentDescription());
                        look.enabled(step,valid);
                        step.setOnClickListener(v->move(pinned,index,index+delta));
                        row.addView(step);
                    }
                }
                Switch shown=new Switch(c);
                shown.setChecked(enabled);look.tint(shown,enabled);
                shown.setContentDescription(c.getString(enabled?R.string.ar_unpin:R.string.ar_pin,label));
                shown.setOnCheckedChangeListener((v,on)->{settings.setVisible(key,on); changed.run();refresh();});
                name.setOnClickListener(v->shown.performClick());
                row.addView(shown,new LinearLayout.LayoutParams(-2,dp(48)));
                items.addView(row,new LinearLayout.LayoutParams(-1,-2));
            }
        }
    }
    private void move(List<String> pins,int from,int to) {
        if(to==from||to<0||to>=pins.size())return;
        pins.add(to,pins.remove(from));
        settings.reorder(pins);
        changed.run();refresh();
    }
    @SuppressLint("ClickableViewAccessibility")
    private void drag(View grip,View row,List<String> pins,int index) {
        grip.setOnTouchListener(new View.OnTouchListener(){
            float start;
            int target;
            @Override public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        target=index;start=e.getRawY()+scroll.getScrollY();
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        row.setTranslationZ(dp(5));row.setBackground(look.shape(ArrowStyle.SELECTED,ArrowStyle.CONTROL));
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int[] pos=new int[2];scroll.getLocationOnScreen(pos);
                        float local=e.getRawY()-pos[1];
                        if(local<dp(36))scroll.scrollBy(0,-dp(9));
                        if(local>scroll.getHeight()-dp(36))scroll.scrollBy(0,dp(9));
                        float dy=e.getRawY()+scroll.getScrollY()-start;
                        float y=row.getTop()+row.getHeight()/2f+dy;
                        target=0;
                        for(int i=1;i<pins.size();i++) if(y>=items.getChildAt(i).getTop())target=i;
                        for(int i=0;i<pins.size();i++){
                            View item=items.getChildAt(i);
                            if(i!=index)item.setTranslationY(i>index&&i<=target?-row.getHeight():i<index&&i>=target?row.getHeight():0);
                        }
                        row.setTranslationY(dy);
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                    case MotionEvent.ACTION_UP:
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                        for(int i=0;i<pins.size();i++)items.getChildAt(i).setTranslationY(0);
                        row.setTranslationZ(0);row.setBackgroundColor(Color.TRANSPARENT);
                        if(e.getActionMasked()==MotionEvent.ACTION_UP)move(pins,index,target);
                        return true;
                    default:return true;
                }
            }
        });
    }
    void sliders(LinearLayout parent) {
        int[] titles={R.string.ar_size,R.string.ar_opacity,R.string.ar_grip};
        for(int i=0;i<titles.length;i++){
            final int n=i;
            TextView name=look.text("",14,ArrowStyle.TEXT);parent.addView(name);
            SeekBar scale=new SeekBar(c);
            scale.setContentDescription(c.getString(titles[n]));
            int low=ArrowToolbarSettings.min(n);
            scale.setMax(ArrowToolbarSettings.max(n)-low);
            scale.setProgress(settings.appearance(n)-low);
            Runnable update=()->{
                String value=c.getString(n==0?R.string.ar_scale:R.string.ar_percent,scale.getProgress()+low);
                name.setText(c.getString(R.string.ar_named,c.getString(titles[n]),value));
                ArrowStyle.spoken(scale,value);
            };
            update.run();
            scale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                private boolean tracking;
                private void commit(SeekBar b){settings.setAppearance(n,b.getProgress()+low);changed.run();}
                public void onProgressChanged(SeekBar b,int p,boolean user){
                    update.run();
                    if(user && !tracking)commit(b);
                }
                public void onStartTrackingTouch(SeekBar b){tracking=true;}
                public void onStopTrackingTouch(SeekBar b){tracking=false;commit(b);}
            });
            parent.addView(scale,new LinearLayout.LayoutParams(-1,dp(44)));
        }
    }
}
