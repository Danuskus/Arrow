package com.limelight.ui;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.limelight.binding.input.ArrowControllerOverlay;
import com.limelight.ui.ArrowCoverLayout.Pad;
import java.util.ArrayList;
import java.util.List;

/** Separate hit targets let Android split pointers between custom buttons and native sticks. */
public final class ArrowFrontButtons {
    private final FrameLayout panel;
    private final List<ButtonView> views=new ArrayList<>();
    private final ArrowControllerOverlay output=new ArrowControllerOverlay();
    private final Runnable changed;
    private ArrowButtonInput state;
    private ArrowButtonFace face;
    private boolean haptics;
    private Runnable watcher;

    public ArrowFrontButtons(FrameLayout panel,Runnable changed){
        this.panel=panel;
        this.changed=changed;
    }
    public ArrowControllerOverlay.State output(){return output.get();}
    public void attach(boolean xbox,ArrowKeySender keys,boolean vibrate){
        attach(ArrowCoverLayout.loadExtras(panel.getContext(),xbox),keys,vibrate);
    }
    public void preview(ArrowTryLayout draft,Runnable watcher){
        this.watcher=watcher;
        attach(draft.pads.toArray(new Pad[0]),draft.keys,draft.haptics);
    }
    public List<String> held(){return state==null?new ArrayList<>():state.held();}
    private void attach(Pad[] pads,ArrowKeySender keys,boolean vibrate){
        if(pads.length==0)return;
        haptics=vibrate;
        if(face==null)face=new ArrowButtonFace(panel.getContext());
        state=new ArrowButtonInput(pads,keys,s->keys.tap(s.keys()),this::publish);
        for(int i=0;i<pads.length;i++){
            if(!pads[i].enabled())continue;
            RectF r=pads[i].box(panel.getWidth(),panel.getHeight(),false);
            ButtonView v=new ButtonView(i,pads[i]);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(Math.max(1,Math.round(r.width())),
                    Math.max(1,Math.round(r.height())),android.view.Gravity.TOP|android.view.Gravity.START);
            // Position by physical hand in both reading directions.
            p.leftMargin=Math.round(r.left);
            p.rightMargin=panel.getWidth()-p.leftMargin-p.width;
            p.topMargin=Math.round(r.top);
            views.add(v);
            panel.addView(v,p);
        }
    }
    private void publish(){
        int mask=state==null?0:state.mask();
        ArrowControllerOverlay.State old=output.get();
        output.update(mask!=0,mask);
        ArrowControllerOverlay.State now=output.get();
        if(old.buttons!=now.buttons || old.leftTrigger!=now.leftTrigger || old.rightTrigger!=now.rightTrigger)
            changed.run();
        for(ButtonView v:views)v.update();
        if(watcher!=null)watcher.run();
    }
    public void release(){
        if(state==null)return;
        for(ButtonView v:views)v.pointers=0;
        state.clear();
        publish();
    }
    public void visible(boolean show){
        if(!show)release();
        for(ButtonView v:views)v.setVisibility(show?View.VISIBLE:View.GONE);
    }
    public void detach(){
        release();
        for(ButtonView v:views)panel.removeView(v);
        views.clear();
        state=null;
    }

    private final class ButtonView extends View implements ArrowTouchTarget {
        final Pad pad;
        final int index;
        final RectF box=new RectF();
        int pointers;

        ButtonView(int i,Pad pad){
            super(panel.getContext());
            this.index=i;
            this.pad=pad;
            setClickable(true);
            setFocusable(false);
            setContentDescription(pad.label()+" · "+(pad.shortcut!=null?pad.shortcut.chord:pad.key.label)
                    +" · "+pad.mode().name());
            setTag("custom."+i);
        }
        @Override public boolean hit(float x,float y){return pad.contains(box,x,y);}
        void update(){
            boolean active=state.active(index);
            if(isSelected()!=active){setSelected(active);invalidate();}
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){box.set(0,0,w,h);}
        @Override protected void onDraw(Canvas c){face.draw(c,pad,box,isSelected(),false);}
        @Override protected void onDetachedFromWindow(){release();super.onDetachedFromWindow();}
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean onTouchEvent(MotionEvent event){
            if(state==null || !isShown())return false;
            int i=event.getActionIndex();
            int before=pointers;
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    if(!pad.contains(box,event.getX(i),event.getY(i)))return false;
                    pointers|=1<<event.getPointerId(i);
                    break;
                case MotionEvent.ACTION_MOVE:
                    for(int p=0;p<event.getPointerCount();p++)
                        if(!pad.contains(box,event.getX(p),event.getY(p)))pointers&=~(1<<event.getPointerId(p));
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                    pointers&=~(1<<event.getPointerId(i));
                    break;
                case MotionEvent.ACTION_UP:
                    pointers=0;
                    if(before!=0)performClick();
                    break;
                case MotionEvent.ACTION_OUTSIDE:
                case MotionEvent.ACTION_CANCEL:
                    release();
                    return true;
                default:return true;
            }
            if((before==0)!=(pointers==0)){
                state.touch(index,pointers!=0);
                publish();
                if(pointers!=0 && haptics)performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            }
            return true;
        }
    }
}
