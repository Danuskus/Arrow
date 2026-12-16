package com.limelight.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.RectF;
import android.widget.FrameLayout;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** Both editors work on detached drafts. Coordinates use dp on the target display. */
final class ArrowBoard {
    enum Mode { SELECT, MOVE, RESIZE, VISIBILITY }
    static final String[] LABELS={"","D-pad","LT","RT","LB","RB","A","B","X","Y","View","Menu","LS","RS","L3","R3","Guide"};
    static class Item {
        final int id;
        RectF box;
        String name;
        boolean visible=true, round, lock, square, custom;
        ArrowCoverLayout.Mode behavior;
        int symbol;
        String caption="";
        static Item from(int id,ArrowCoverLayout.Pad p,float width,float height){
            Item item=new Item(id,p.box(width,height,false),"");
            item.custom=true;
            item.key=p.key;item.shortcut=p.shortcut;item.round=p.round;item.square=p.square;
            item.lock=p.locked||p.round||p.square;item.visible=p.visible;item.opacity=p.opacity;
            item.caption=p.caption;item.symbol=p.symbol;item.behavior=p.mode();
            return item;
        }
        ArrowCoverLayout.Pad pad(float width,float height){
            ArrowCoverLayout.Pad p=new ArrowCoverLayout.Pad(key,0,0,0,0);
            p.shortcut=shortcut;p.round=round;p.square=square;p.visible=visible;
            p.opacity=opacity;p.locked=lock;p.symbol=symbol;p.caption=caption;
            p.behavior=behavior;p.place(box,width,height);
            return p;
        }
        boolean fixed(){return custom && (round || square);}
        int opacity=100;
        Key key;
        ArrowShortcut shortcut;
        Item(int id,RectF box,String name) {this.id=id;this.box=box;this.name=name;}
        String label() {return !caption.isEmpty()?caption:shortcut!=null ? shortcut.label : key!=null ? key.label : name;}
        Item copy() {
            Item to=new Item(id,new RectF(box),name);
            to.visible=visible;to.round=round;to.lock=lock;to.opacity=opacity;
            to.key=key;to.shortcut=shortcut;
            to.square=square;to.custom=custom;to.symbol=symbol;to.behavior=behavior;to.caption=caption;
            return to;
        }
    }
    static class State {
        final List<Item> items=new ArrayList<>();
        ArrowGrid grid=new ArrowGrid();
        boolean haptics;
        State copy(){
            State out=new State();
            for(Item i:items) out.items.add(i.copy());
            out.grid=grid.copy();out.haptics=haptics;
            return out;
        }
    }
    final Context context;
    final ArrowProfiles profiles;
    final String profile;
    final boolean rear,xbox;
    final float w,h,density;
    final LinkedHashSet<Integer> selection=new LinkedHashSet<>();
    final ArrayDeque<State> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    State state;
    Mode mode=Mode.MOVE;
    int match=-1;
    private State before;
    private boolean clippedHistory;
    float guideX=-1,guideY=-1;
    int matched=-1;

    ArrowBoard(Context context,boolean rear,int pxWidth,int pxHeight,float density) {
        this.context=context;
        this.rear=rear;
        profiles=new ArrowProfiles(context);
        profile=profiles.active();
        xbox=profiles.current().getBoolean("xbox_preset",false);
        this.density=density;
        w=pxWidth/density;h=pxHeight/density;
        state=load(false);
        select(0);
    }
    private State load(boolean defaults) {
        State out=new State();
        if (rear) {
            ArrowCoverLayout cover=defaults?new ArrowCoverLayout():ArrowCoverLayout.load(context);
            out.haptics=cover.haptics;out.grid=cover.grid;
            for(int i=0;i<cover.pads.length;i++){
                out.items.add(Item.from(i,cover.pads[i],w,h));
            }
        } else {
            ArrowToolbarSettings settings=new ArrowToolbarSettings(context);
            out.haptics=settings.vibrate(com.limelight.preferences.PreferenceConfiguration.readPreferences(context).enableKeyboardVibrate);
            FrameLayout panel=new FrameLayout(context);
            panel.layout(0,0,Math.round(w*density),Math.round(h*density));
            VirtualController pad=new VirtualController(null,panel,context);
            pad.refreshLayout(!defaults);
            SharedPreferences saved=profiles.front(profile,xbox);
            for(VirtualControllerElement v:pad.getElements()){
                FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
                int id=v.controlId();
                RectF rect=ArrowSnap.fit((p.leftMargin+p.width/2f)/density,(p.topMargin+p.height/2f)/density,
                        p.width/density,p.height/density,w,h);
                Item item=new Item(id,rect,id<LABELS.length?LABELS[id]:"Touch");
                item.visible=v.enabled;item.opacity=Math.round(v.getAlpha()*100);
                item.round=(id>=6&&id<=9)||id==12||id==13;
                item.lock=(defaults||settings.lockRound())&&(item.round||id==1);
                if(!defaults) try {
                    item.lock=new JSONObject(saved.getString(""+id,"{}")).optBoolean("LOCK",item.lock);
                } catch(JSONException ignored) {}
                out.items.add(item);
            }
            if(!defaults)for(ArrowCoverLayout.Pad extraPad:ArrowCoverLayout.loadExtras(context,xbox))
                out.items.add(Item.from(100+out.items.size(),extraPad,w,h));
            if(!defaults) try {
                String raw=profiles.current().getString(xbox?"grid_xbox":"grid_classic",null);
                if(raw==null&&!settings.snap()) {
                    out.grid.grid=out.grid.visible=out.grid.centers=out.grid.edges=out.grid.sizes=false;
                } else out.grid=ArrowGrid.from(raw);
            } catch(JSONException ignored) {}
        }
        return out;
    }
    String save() {
        if(!profiles.active().equals(profile)) return "Profile changed. Reopen the editor.";
        if(rear) {
            ArrowCoverLayout cover=new ArrowCoverLayout();
            cover.grid=state.grid;cover.haptics=state.haptics;
            for(int n=0;n<count();n++){
                Item i=item(n);
                if(i.visible && (i.key!=Key.OFF || i.shortcut!=null)) {
                    for(int j=0;j<n;j++){
                        Item p=item(j);
                        RectF overlap=new RectF();
                        if(p.visible&&(p.key!=Key.OFF||p.shortcut!=null)&&overlap.setIntersect(i.box,p.box)
                                &&overlap.width()>1&&overlap.height()>1)
                            return "Separate pads "+(j+1)+" and "+(n+1)+" before saving.";
                    }
                }
                cover.pads[n]=i.pad(w,h);
            }
            cover.save(context);
        } else try {
            SharedPreferences.Editor e=profiles.front(profile,xbox).edit();
            org.json.JSONArray extra=new org.json.JSONArray();
            for(Item i:state.items) {
                if(i.custom){
                    extra.put(ArrowCoverLayout.writePad(i.pad(w,h)));
                    continue;
                }
                RectF b=i.box;
                JSONObject o=new JSONObject().put("LEFT",Math.round(b.left*density)).put("TOP",Math.round(b.top*density))
                    .put("WIDTH",Math.max(1,Math.round(b.width()*density))).put("HEIGHT",Math.max(1,Math.round(b.height()*density)))
                    .put("PANEL_W",Math.round(w*density)).put("PANEL_H",Math.round(h*density))
                    .put("ENABLED",i.visible).put("OPACITY",i.opacity).put("LOCK",i.lock);
                e.putString(""+i.id,o.toString());
            }
            e.putString(ArrowCoverLayout.EXTRAS,extra.toString()).apply();
            profiles.current().edit().putBoolean("pad_vibrate",state.haptics)
                .putString(xbox?"grid_xbox":"grid_classic",state.grid.json().toString()).apply();
        } catch(JSONException e) {return "Could not save the layout.";}
        return null;
    }

    int count(){return state.items.size();}
    int freeSlot(){
        int extras=0;
        for(int i=0;i<count();i++){
            if(rear && (!item(i).visible || (item(i).key==Key.OFF && item(i).shortcut==null)))return i;
            if(item(i).custom)extras++;
        }
        return rear || extras>=ArrowCoverLayout.MAX_FRONT?-1:count();
    }
    Item newButton(){
        int index=freeSlot();
        if(index<0)return null;
        if(rear)return item(index).copy();
        float size=Math.min(52,Math.min(w,h));
        RectF best=null;
        float lowest=Float.MAX_VALUE;
        // Prefer clear space near the center. Keep the editor gear reachable.
        for(float y=size/2;y<=h-size/2;y+=12)for(float x=size/2;x<=w-size/2;x+=12){
            RectF r=ArrowSnap.fit(x,y,size,size,w,h);
            float cost=(float)Math.hypot(x-w/2,y-h/2);
            if(r.top<42 && (xbox?Math.abs(x-w/2)<size: r.left<50))cost+=10000;
            for(Item other:state.items)if(other.visible && RectF.intersects(r,other.box)){
                RectF crop=new RectF(r);crop.intersect(other.box);
                cost+=500+crop.width()*crop.height();
            }
            if(cost<lowest){best=r;lowest=cost;}
        }
        Item i=new Item(100+index,best==null?ArrowSnap.fit(w/2,h/2,size,size,w,h):best,"");
        i.key=Key.A;i.round=i.lock=i.custom=true;i.behavior=ArrowCoverLayout.Mode.HOLD;
        return i;
    }
    void applyButton(int index,Item draft){
        edit(()->{
            if(index==count())state.items.add(draft.copy());
            else state.items.set(index,draft.copy());
        });
        select(index);mode=Mode.MOVE;
    }
    void removeButton(int index){
        if(!item(index).custom)return;
        edit(()->{
            if(rear)item(index).visible=false;
            else state.items.remove(index);
        });
        select(-1);
    }
    private void afterHistory(){
        match=-1;
        for(int n:selection)if(n>=count()){select(-1);break;}
    }
    Item item(int n){return state.items.get(n);}
    int first(){return selection.isEmpty()?-1:selection.iterator().next();}
    void select(int n){selection.clear();if(n>=0)selection.add(n);match=-1;}
    void toggle(int n){if(!selection.remove(n))selection.add(n);match=-1;}
    void setMode(Mode m){mode=m;match=-1;if(m==Mode.SELECT)selection.clear();}
    void record(State previous){
        if(undo.size()>=30){undo.removeFirst();clippedHistory=true;}
        undo.addLast(previous);redo.clear();match=-1;
    }
    boolean dirty(){return !undo.isEmpty() || clippedHistory;}
    void edit(Runnable mutation){State old=state.copy();mutation.run();record(old);}
    void reset(){edit(()->state=load(true));select(0);}
    void undo(){if(!undo.isEmpty()){redo.addLast(state);state=undo.removeLast();afterHistory();}}
    void redo(){if(!redo.isEmpty()){undo.addLast(state);state=redo.removeLast();afterHistory();}}
    RectF bounds(State s) {
        RectF b=new RectF();
        for(int n:selection)b.union(s.items.get(n).box);
        return b;
    }
    private float clamp(float v,float low,float high){return Math.max(Math.min(low,high),Math.min(high,v));}
    private RectF resize(Item item,float width,float height,boolean center) {
        RectF b=item.box;
        float maxW=center?w:w-b.left,maxH=center?h:h-b.top;
        if(item.lock && (item.round||item.square)){
            width=height=clamp(width,12,Math.min(maxW,maxH));
        } else if(item.lock){
            float scale=clamp(width/b.width(),Math.max(12/b.width(),12/b.height()),Math.min(maxW/b.width(),maxH/b.height()));
            width=b.width()*scale;height=b.height()*scale;
        } else {
            width=clamp(width,12,maxW);height=clamp(height,12,maxH);
        }
        return ArrowSnap.fit(center?b.centerX():b.left+width/2,center?b.centerY():b.top+height/2,width,height,w,h);
    }
    void copySize(int target,int reference){
        if(target==reference)return;
        RectF ref=item(reference).box;
        Item t=item(target);
        t.box=resize(t,t.lock&&(t.round||t.square)?Math.min(ref.width(),ref.height()):ref.width(),ref.height(),true);
    }
    void tap(int n){
        if(n<0){select(-1);return;}
        if(mode==Mode.SELECT){toggle(n);return;}
        if(mode==Mode.VISIBILITY){select(n);edit(()->item(n).visible=!item(n).visible);return;}
        if(mode==Mode.RESIZE && match>=0) {
            int dest=match;
            if(dest!=n)edit(()->copySize(dest,n));
            select(dest);
        } else {
            select(n); if(mode==Mode.RESIZE)match=n;
        }
    }
    void begin(int n) {
        if(!selection.contains(n))select(n);
        match=-1;
        before=state.copy();
    }
    void end(boolean cancel){
        if(before!=null){if(cancel)state=before;else record(before);}
        before=null;guideX=guideY=-1;matched=-1;
    }
    private float snap(float pos,float size,boolean x,boolean resizing){
        ArrowGrid g=state.grid;
        float result=g.grid?Math.round(pos/g.spacing)*g.spacing:pos;
        float distance=6;
        for(int n=0;n<count();n++){
            if(selection.contains(n)||!item(n).visible)continue;
            RectF peer=item(n).box;
            float a=x?peer.left:peer.top,b=x?peer.right:peer.bottom;
            if(resizing){
                // A rectangular bumper should not pull a locked circle off the grid.
                if(selection.size()==1 && item(first()).lock && (item(first()).round||item(first()).square)
                        && Math.abs(peer.width()-peer.height())>1)continue;
                if(g.sizes && Math.abs(pos-(b-a))<distance){
                    distance=Math.abs(pos-(b-a));result=b-a;matched=n;
                }
                continue;
            }
            if(g.centers) {
                float aligned=(a+b-size)/2;
                if(Math.abs(pos-aligned)<distance) {
                    distance=Math.abs(pos-aligned);result=aligned;
                    if(x)guideX=(a+b)/2;else guideY=(a+b)/2;
                }
            }
            if(g.edges) for(float edge:new float[]{a,b})for(float offset:new float[]{0,size}){
                float candidate=edge-offset;
                if(Math.abs(candidate-pos)<distance){
                    distance=Math.abs(candidate-pos);result=candidate;
                    if(x)guideX=edge;else guideY=edge;
                }
            }
        }
        return result;
    }
    void drag(float dx,float dy) {
        if(before==null||selection.isEmpty())return;
        RectF box=bounds(before);
        guideX=guideY=-1;matched=-1;
        if(mode==Mode.MOVE){
            float x=clamp(snap(box.left+dx,box.width(),true,false),0,w-box.width())-box.left;
            float y=clamp(snap(box.top+dy,box.height(),false,false),0,h-box.height())-box.top;
            for(int n:selection){item(n).box.set(before.items.get(n).box);item(n).box.offset(x,y);}
        } else if(mode==Mode.RESIZE){
            if(selection.size()==1){
                int n=first();Item i=before.items.get(n);
                float width=box.width()+dx,height=box.height()+dy;
                if(i.lock&&Math.abs(dy)>Math.abs(dx)) {
                    width=snap(height,0,false,true)*box.width()/box.height();
                } else width=snap(width,0,true,true);
                if(!i.lock)height=snap(height,0,false,true);
                item(n).box=resize(i,width,height,false);
            } else {
                float scale=Math.abs(dx)>Math.abs(dy)?snap(box.width()+dx,0,true,true)/box.width()
                        :snap(box.height()+dy,0,false,true)/box.height();
                float min=0;
                for(int n:selection) {
                    RectF b=before.items.get(n).box;
                    min=Math.max(min,12/Math.min(b.width(),b.height()));
                }
                scale=clamp(scale,min,Math.min((w-box.left)/box.width(),(h-box.top)/box.height()));
                for(int n:selection) {
                    RectF b=before.items.get(n).box;
                    item(n).box.set(box.left+(b.left-box.left)*scale,box.top+(b.top-box.top)*scale,
                            box.left+(b.right-box.left)*scale,box.top+(b.bottom-box.top)*scale);
                }
            }
        }
    }

    enum Tool { MATCH, ROW, COLUMN, SPACE_X, SPACE_Y, FLIP_X, FLIP_Y }
    void arrange(Tool tool) {
        if(selection.size()<2)return;
        RectF union=bounds(state);
        int anchor=first();
        State old=state.copy();
        if(tool==Tool.SPACE_X||tool==Tool.SPACE_Y) {
            boolean x=tool==Tool.SPACE_X;
            List<Integer> sorted=new ArrayList<>(selection);
            Collections.sort(sorted,(a,b)->Float.compare(x?item(a).box.centerX():item(a).box.centerY(),
                    x?item(b).box.centerX():item(b).box.centerY()));
            float extent=0;
            for(int n:sorted) extent+=x?item(n).box.width():item(n).box.height();
            float gap=((x?union.width():union.height())-extent)/(sorted.size()-1);
            float pos=x?union.left:union.top;
            for(int n:sorted){
                RectF b=item(n).box;
                b.offsetTo(x?pos:b.left,x?b.top:pos);
                pos+=gap+(x?b.width():b.height());
            }
        } else for(int n:selection){
            RectF b=item(n).box;
            switch(tool){
                case MATCH: copySize(n,anchor);break;
                case ROW: b.offset(0,union.centerY()-b.centerY());break;
                case COLUMN: b.offset(union.centerX()-b.centerX(),0);break;
                case FLIP_X: b.offset(2*(union.centerX()-b.centerX()),0);break;
                case FLIP_Y: b.offset(0,2*(union.centerY()-b.centerY()));break;
                default:break;
            }
        }
        record(old);
    }
}
