package com.limelight.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.RectF;
import android.widget.FrameLayout;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerConfigurationLoader;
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
    enum Mode { SELECT, MOVE, RESIZE, VISIBILITY, PICTURE }
    static final String[] LABELS={"","D-pad","LT","RT","LB","RB","A","B","X","Y","View","Menu","LS","RS","L3","R3","Guide"};
    static class Item {
        final int id;
        RectF box;
        String name;
        boolean visible=true, round, lock, square, custom;
        ArrowCoverLayout.Mode behavior;
        int symbol;
        String caption="";
        /** Its default doesn't fit this panel, so the preview moved it. Only saving it does that in play. */
        boolean nudged;
        boolean sameBox(Item o){
            return Math.abs(box.left-o.box.left)<.01f && Math.abs(box.top-o.box.top)<.01f
                    && Math.abs(box.right-o.box.right)<.01f && Math.abs(box.bottom-o.box.bottom)<.01f;
        }
        /** Everything except how it looks. */
        boolean sameUse(Item o){
            return id==o.id && sameBox(o) && visible==o.visible && round==o.round && lock==o.lock && square==o.square
                    && custom==o.custom && behavior==o.behavior && symbol==o.symbol && caption.equals(o.caption)
                    && key==o.key && (shortcut==null?o.shortcut==null:o.shortcut!=null
                    && shortcut.label.equals(o.shortcut.label) && shortcut.chord.equals(o.shortcut.chord));
        }
        boolean same(Item o){return sameUse(o) && opacity==o.opacity && color==o.color;}
        static Item from(int id,ArrowCoverLayout.Pad p,float width,float height){
            Item item=new Item(id,p.box(width,height,false),"");
            item.keep(p);
            item.custom=true;
            item.key=p.key;item.shortcut=p.shortcut;item.round=p.round;item.square=p.square;
            item.lock=p.locked||p.round||p.square;item.visible=p.visible;item.opacity=p.opacity;item.color=p.color;
            item.caption=p.caption;item.symbol=p.symbol;item.behavior=p.mode();
            return item;
        }
        ArrowCoverLayout.Pad pad(float width,float height){
            ArrowCoverLayout.Pad p=new ArrowCoverLayout.Pad(key,0,0,0,0);
            p.shortcut=shortcut;p.round=round;p.square=square;p.visible=visible;
            p.opacity=opacity;p.color=color;p.locked=lock;p.symbol=symbol;p.caption=caption;
            p.behavior=behavior;
            // Untouched, it keeps its exact numbers. Working them out again from the preview would drift.
            if(stored!=null && stored.round==round && stored.square==square && box.equals(storedBox))p.placeLike(stored);
            else p.place(box,width,height);
            return p;
        }
        private ArrowCoverLayout.Pad stored;
        private RectF storedBox;
        // A reset starts on the same reference panel as New profile. Saving scaled
        // phone coordinates here would shrink controls again on the next fold.
        private String resetPlace;
        private RectF resetBox;
        boolean atResetPlace(){return resetPlace!=null && box.equals(resetBox);}
        void keep(ArrowCoverLayout.Pad p){stored=p;storedBox=new RectF(box);}
        boolean fixed(){return custom && (round || square);}
        int opacity=100;
        ArrowTint color=ArrowTint.ORIGINAL;
        Key key;
        ArrowShortcut shortcut;
        Item(int id,RectF box,String name) {this.id=id;this.box=box;this.name=name;}
        String label() {return !caption.isEmpty()?caption:shortcut!=null ? shortcut.label : key!=null ? key.label : name;}
        Item copy() {
            Item to=new Item(id,new RectF(box),name);
            to.visible=visible;to.round=round;to.lock=lock;to.opacity=opacity;to.color=color;
            to.key=key;to.shortcut=shortcut;
            to.square=square;to.custom=custom;to.symbol=symbol;to.behavior=behavior;to.caption=caption;to.nudged=nudged;to.stored=stored;to.storedBox=storedBox;
            to.resetPlace=resetPlace;to.resetBox=resetBox;
            return to;
        }
    }
    static class State {
        final List<Item> items=new ArrayList<>();
        ArrowGrid grid=new ArrowGrid();
        boolean haptics;
        /** A look for the profile's other layouts, written with this one on Save. Null when there is none. */
        ArrowRestyle others;
        /** Places of the video by screen. A screen without one is automatic. Values never change. */
        java.util.Map<String,ArrowPicture> pictures=new java.util.TreeMap<>();
        /** The panel these positions belong to. */
        float w,h,density;
        /** Set after a screen change. Returning to the first screen restores it exactly. Never edited. */
        State source;
        boolean on(float w,float h,float density){return this.w==w && this.h==h && this.density==density;}
        boolean same(State o){
            if(items.size()!=o.items.size() || haptics!=o.haptics || !grid.same(o.grid)
                    || !ArrowPicture.same(pictures,o.pictures) || !ArrowRestyle.same(others,o.others))return false;
            for(int i=0;i<items.size();i++)if(!items.get(i).same(o.items.get(i)))return false;
            return true;
        }
        State copy(){
            State out=new State();
            out.w=w;out.h=h;out.density=density;out.source=source;
            for(Item i:items) out.items.add(i.copy());
            out.grid=grid.copy();out.haptics=haptics;out.others=others;
            out.pictures=new java.util.TreeMap<>(pictures);
            return out;
        }
    }
    final Context context;
    final ArrowProfiles profiles;
    final String profile;
    final boolean rear,xbox;
    float w,h,density;
    final LinkedHashSet<Integer> selection=new LinkedHashSet<>();
    final ArrayDeque<State> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    State state;
    Mode mode=Mode.MOVE;
    int match=-1;
    private State before;
    /** What is saved now. */
    private State base;
    float guideX=-1,guideY=-1;
    /** The whole window around the panel, or null for the cover, which has no video. */
    ArrowPlayLayout.Screen screen;
    /** Lets width and height change on their own. The video's shape is kept unless someone asks for this. */
    boolean freeShape;
    /** Guides for the picture in panel dp. The picture can be above the panel, so any number is a position. */
    float pictureGuideX=Float.NaN,pictureGuideY=Float.NaN;
    private int corner=ArrowPicture.BODY;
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
        base=state.copy();
        select(0);
    }
    ArrowBoard(Context context,ArrowPlayLayout.Screen screen,float density){
        this(context,false,screen.panel.width(),screen.panel.height(),density);
        setScreen(screen);
    }
    private void setScreen(ArrowPlayLayout.Screen screen){
        this.screen=screen;
        freeShape=picture()!=null && picture().stretch!=1;
    }

    ArrowPicture picture(){return screen==null?null:state.pictures.get(screen.key);}
    private RectF onPanel(android.graphics.Rect r){
        return new RectF((r.left-screen.panel.left)/density,(r.top-screen.panel.top)/density,
                (r.right-screen.panel.left)/density,(r.bottom-screen.panel.top)/density);
    }
    /** Where play draws the video, in dp from the panel's corner. */
    RectF pictureBox(){return screen==null?null:onPanel(screen.picture(picture()));}
    /** What the preview shows: the whole window while placing the picture, otherwise the controls' panel. */
    RectF view(){
        return screen==null||mode!=Mode.PICTURE?new RectF(0,0,w,h):onPanel(new android.graphics.Rect(0,0,screen.width,screen.height));
    }
    void beginPicture(int corner){this.corner=corner;before=state.copy();}
    void dragPicture(float dx,float dy){
        if(before==null||screen==null)return;
        ArrowPicture from=before.pictures.get(screen.key);
        ArrowPicture.Edit e=corner==ArrowPicture.BODY?
                ArrowPicture.move(from,screen,dx*density,dy*density,8*density,state.grid):
                ArrowPicture.resize(from,screen,corner,dx*density,dy*density,8*density,state.grid,freeShape);
        // Back on the automatic place is automatic again.
        if(from==null && screen.picture(e.picture).equals(screen.automatic))state.pictures.remove(screen.key);
        else state.pictures.put(screen.key,e.picture);
        pictureGuideX=(float)((e.guideX-screen.panel.left)/density);
        pictureGuideY=(float)((e.guideY-screen.panel.top)/density);
    }
    void automaticPicture(){
        freeShape=false;
        edit(()->state.pictures.remove(screen.key));
    }
    void setFreeShape(boolean free){
        freeShape=free;
        if(!free && picture()!=null)edit(()->state.pictures.put(screen.key,ArrowPicture.unstretched(picture(),screen)));
    }

    int pixels(float dp){return Math.round(dp*density);}
    private State load(boolean defaults) {
        State out=new State();
        out.w=w;out.h=h;out.density=density;
        // A reset is for this layout. A look waiting for the others stays.
        if(defaults)out.others=state.others;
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
            if(defaults && !xbox)pad.preview(ArrowStart.draft(false,panel.getWidth(),panel.getHeight()),()->{});
            else pad.refreshLayout(!defaults);
            SharedPreferences saved=profiles.front(profile,xbox);
            ArrowStyles styles=defaults?new ArrowStyles():ArrowStyles.load(saved);
            if(!defaults)out.pictures=ArrowPicture.loadAll(saved);
            else {
                // A reset is for this screen. Other screens keep what the draft has.
                out.pictures.putAll(state.pictures);
                if(screen!=null)out.pictures.remove(screen.key);
            }
            java.util.Map<String,JSONObject> resetPlaces=defaults && !xbox?ArrowStart.overlay():java.util.Collections.emptyMap();
            for(VirtualControllerElement v:pad.getElements()){
                FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
                int id=v.controlId();
                RectF rect=ArrowSnap.fit((p.leftMargin+p.width/2f)/density,(p.topMargin+p.height/2f)/density,
                        p.width/density,p.height/density,w,h);
                Item item=new Item(id,rect,id<LABELS.length?LABELS[id]:"Touch");
                JSONObject reset=resetPlaces.get(""+id);
                if(reset!=null){item.resetPlace=reset.toString();item.resetBox=new RectF(rect);}
                item.nudged=Math.abs(rect.left-p.leftMargin/density)>.51f || Math.abs(rect.top-p.topMargin/density)>.51f
                        || Math.abs(rect.width()-p.width/density)>.51f || Math.abs(rect.height()-p.height/density)>.51f;
                item.visible=v.enabled;item.opacity=v.opacity();item.color=styles.color(id);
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
        List<SharedPreferences.Editor> others=new ArrayList<>();
        try {
            if(state.others!=null)others=state.others.edits(profiles,profile,rear,xbox);
        } catch(JSONException e) {return "Could not save the layout.";}
        String problem=saveThis();
        if(problem!=null)return problem;
        for(SharedPreferences.Editor e:others)e.apply();
        restyled|=state.others!=null;
        state.others=null;
        base=state.copy();
        return null;
    }
    /** Whether a save also changed how the profile's other layouts look. */
    boolean restyled;
    private String saveThis() {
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
            SharedPreferences saved=profiles.front(profile,xbox);
            SharedPreferences.Editor e=saved.edit();
            org.json.JSONArray extra=new org.json.JSONArray();
            ArrowStyles before=ArrowStyles.load(saved),styles=ArrowStyles.load(saved);
            for(Item i:state.items) {
                if(i.custom){
                    extra.put(ArrowCoverLayout.writePad(i.pad(w,h)));
                    continue;
                }
                // A control the player left alone keeps the numbers it was saved with. Rewriting them for
                // this screen would shrink it again on the other one.
                Item old=original(i.id);
                JSONObject kept=old==null?null:stored(saved,i.id);
                boolean reset=i.atResetPlace();
                // The same goes for one that was never saved. It keeps the default for each screen.
                if(!reset && old!=null && i.same(old) && (kept!=null || !saved.contains(""+i.id) && !old.nudged))continue;
                // A new look alone doesn't give it a place either.
                if(!reset && old!=null && i.sameUse(old) && !saved.contains(""+i.id) && !old.nudged){
                    styles.put(i.id,i.color,i.opacity);
                    continue;
                }
                styles.put(i.id,i.color,100);
                JSONObject o=reset?new JSONObject(i.resetPlace):kept!=null && i.sameBox(old)?kept:place(i);
                o.put("ENABLED",i.visible).put("OPACITY",i.opacity).put("LOCK",i.lock);
                e.putString(""+i.id,o.toString());
            }
            styles.save(e,before);
            // Moving only the picture must not rewrite a button.
            if(!sameCustom())e.putString(ArrowCoverLayout.EXTRAS,extra.toString());
            for(String key:ArrowPicture.SCREENS){
                ArrowPicture now=state.pictures.get(key),was=base.pictures.get(key);
                if(now==null?was==null:now.same(was))continue;
                if(now==null)e.remove(ArrowPicture.PREFIX+key);
                else e.putString(ArrowPicture.PREFIX+key,now.text());
            }
            e.apply();
            SharedPreferences.Editor options=profiles.current().edit();
            if(state.haptics!=base.haptics)options.putBoolean("pad_vibrate",state.haptics);
            if(!state.grid.same(base.grid))options.putString(xbox?"grid_xbox":"grid_classic",state.grid.json().toString());
            options.apply();
        } catch(JSONException e) {return "Could not save the layout.";}
        return null;
    }
    private boolean sameCustom(){
        List<Item> now=new ArrayList<>(),was=new ArrayList<>();
        for(Item i:state.items)if(i.custom)now.add(i);
        for(Item i:base.items)if(i.custom)was.add(i);
        if(now.size()!=was.size())return false;
        for(int n=0;n<now.size();n++)if(!now.get(n).same(was.get(n)))return false;
        return true;
    }
    private Item original(int id){
        for(Item i:base.items)if(!i.custom && i.id==id)return i;
        return null;
    }
    private JSONObject stored(SharedPreferences saved,int id){
        try {
            JSONObject o=new JSONObject(saved.getString(""+id,""));
            o.getBoolean("ENABLED");
            // Play ignores entries without a usable panel, so they aren't worth keeping.
            return VirtualControllerConfigurationLoader.fit(new JSONObject(o.toString()),pixels(w),pixels(h),xbox)?o:null;
        } catch(JSONException|ClassCastException damaged) {return null;}
    }
    private JSONObject place(Item i) throws JSONException {
        RectF b=i.box;
        return new JSONObject().put("LEFT",pixels(b.left)).put("TOP",pixels(b.top))
                .put("WIDTH",Math.max(1,pixels(b.width()))).put("HEIGHT",Math.max(1,pixels(b.height())))
                .put("PANEL_W",pixels(w)).put("PANEL_H",pixels(h));
    }

    /** The draft as play would show it, for Try mode. Nothing is saved. */
    ArrowTryLayout tryDraft(){
        ArrowTryLayout draft=new ArrowTryLayout(xbox,state.haptics);
        try {
            for(Item i:state.items) {
                if(i.custom)draft.pads.add(i.pad(w,h));
                else draft.elements.put(""+i.id,place(i).put("ENABLED",i.visible).put("OPACITY",i.opacity).put("COLOR",i.color.wire));
            }
        } catch(JSONException impossible) {throw new IllegalStateException(impossible);}
        return draft;
    }
    ArrowCoverLayout coverDraft(){
        ArrowCoverLayout cover=new ArrowCoverLayout();
        cover.haptics=state.haptics;
        for(int n=0;n<count();n++)cover.pads[n]=item(n).pad(w,h);
        return cover;
    }

    /** The same for a whole window. A picture belongs to its own screen, so it stays where it is saved. */
    boolean retarget(ArrowPlayLayout.Screen next,float newDensity){
        if(next.same(screen) && newDensity==density)return false;
        end(true);
        setScreen(next);
        retarget(next.panel.width(),next.panel.height(),newDensity);
        return true;
    }
    /** Folding or rotating gives play a new panel. Move the whole draft there by the rules play uses. */
    boolean retarget(int pxWidth,int pxHeight,float newDensity){
        float nw=pxWidth/newDensity,nh=pxHeight/newDensity;
        if(rear || pxWidth<2 || pxHeight<2 || state.on(nw,nh,newDensity))return false;
        end(true);
        java.util.Map<String,State> loaded=new java.util.HashMap<>();
        State fresh=loadAt(loaded,nw,nh,newDensity);
        state=move(state,fresh,loaded);
        for(ArrayDeque<State> history:java.util.Arrays.asList(undo,redo)){
            List<State> moved=new ArrayList<>();
            for(State s:history)moved.add(move(s,fresh,loaded));
            history.clear();history.addAll(moved);
        }
        base=fresh.copy();
        w=nw;h=nh;density=newDensity;match=-1;
        return true;
    }
    private State loadAt(java.util.Map<String,State> loaded,float nw,float nh,float nd){
        String key=nw+" "+nh+" "+nd;
        State found=loaded.get(key);
        if(found==null){
            float ow=w,oh=h,od=density;
            w=nw;h=nh;density=nd;
            try {found=load(false);} finally {w=ow;h=oh;density=od;}
            loaded.put(key,found);
        }
        return found;
    }
    private State move(State s,State fresh,java.util.Map<String,State> loaded){
        State from=s.source!=null?s.source:s;
        if(from.on(fresh.w,fresh.h,fresh.density)){
            State back=from.copy();back.source=null;return back;
        }
        State saved=loadAt(loaded,from.w,from.h,from.density);
        State to=from.copy();
        to.w=fresh.w;to.h=fresh.h;to.density=fresh.density;to.source=from;
        int width=Math.round(to.w*to.density),height=Math.round(to.h*to.density);
        for(int n=0;n<to.items.size();n++){
            Item i=to.items.get(n);
            if(i.custom){ArrowCoverLayout.Pad p=i.pad(from.w,from.h);i.box=p.box(to.w,to.h,false);i.keep(p);continue;}
            // An untouched control lands where play puts the saved one.
            if(!i.atResetPlace() && n<saved.items.size() && i.sameBox(saved.items.get(n))){i.box=new RectF(fresh.items.get(n).box);continue;}
            RectF b=i.box;float d=from.density;
            try {
                boolean reset=i.atResetPlace();
                JSONObject o=reset?new JSONObject(i.resetPlace):new JSONObject().put("LEFT",Math.round(b.left*d)).put("TOP",Math.round(b.top*d))
                        .put("WIDTH",Math.max(1,Math.round(b.width()*d))).put("HEIGHT",Math.max(1,Math.round(b.height()*d)))
                        .put("PANEL_W",Math.round(from.w*d)).put("PANEL_H",Math.round(from.h*d));
                VirtualControllerConfigurationLoader.fit(o,width,height,xbox);
                i.box=ArrowSnap.fit((o.getInt("LEFT")+o.getInt("WIDTH")/2f)/to.density,(o.getInt("TOP")+o.getInt("HEIGHT")/2f)/to.density,
                        o.getInt("WIDTH")/to.density,o.getInt("HEIGHT")/to.density,to.w,to.h);
                if(reset)i.resetBox=new RectF(i.box);
            } catch(JSONException impossible) {throw new IllegalStateException(impossible);}
        }
        return to;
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
        Item i=new Item(100+index,free(size,size,w/2,h/2),"");
        i.key=Key.A;i.round=i.lock=i.custom=true;i.behavior=ArrowCoverLayout.Mode.HOLD;
        return i;
    }
    /** Nearest clear spot. Prefer the least overlap if the layout has no room. */
    private RectF free(float width,float height,float nearX,float nearY){
        width=Math.min(w,width);
        height=Math.min(h,height);
        RectF target=ArrowSnap.fit(nearX,nearY,width,height,w,h);
        // A nearest open position lies on the target axes or against an edge.
        // Sampling at a fixed interval can skip narrow gaps entirely.
        LinkedHashSet<Float> xs=new LinkedHashSet<>(),ys=new LinkedHashSet<>();
        xs.add(target.left);xs.add(0f);xs.add(w-width);
        ys.add(target.top);ys.add(0f);ys.add(h-height);
        RectF gear=xbox?new RectF(w/2-26,0,w/2+26,42):new RectF(0,0,50,42);
        List<RectF> obstacles=new ArrayList<>();
        obstacles.add(gear);
        for(Item other:state.items)if(other.visible)obstacles.add(other.box);
        for(RectF box:obstacles){
            xs.add(box.left-width);xs.add(box.right);
            ys.add(box.top-height);ys.add(box.bottom);
        }
        RectF best=null;
        float least=Float.MAX_VALUE;
        double nearest=Double.MAX_VALUE;
        for(float y:ys)for(float x:xs){
            if(x<0 || y<0 || x>w-width || y>h-height)continue;
            RectF r=new RectF(x,y,x+width,y+height);
            float overlap=0;
            for(RectF box:obstacles)if(RectF.intersects(r,box)){
                if(box==gear){overlap=Float.MAX_VALUE;break;}
                overlap+=(Math.min(r.right,box.right)-Math.max(x,box.left))
                        *(Math.min(r.bottom,box.bottom)-Math.max(y,box.top));
            }
            double distance=Math.hypot(x-target.left,y-target.top);
            if(overlap<least || (overlap==least && distance<nearest)){
                best=r;least=overlap;nearest=distance;
            }
        }
        return best==null?target:best;
    }
    boolean canDuplicate(){return !rear && selection.size()==1 && item(first()).custom;}
    /** Copies a custom front button next to it and selects the copy. False when the layout is full. */
    boolean duplicate(){
        int index=freeSlot();
        if(!canDuplicate()||index<0)return false;
        Item from=item(first());
        Item to=new Item(100+index,free(from.box.width(),from.box.height(),from.box.centerX(),from.box.centerY()),from.name);
        to.key=from.key;to.shortcut=from.shortcut;to.behavior=from.behavior;
        to.symbol=from.symbol;to.caption=from.caption;
        to.round=from.round;to.square=from.square;to.lock=from.lock;to.custom=true;
        to.opacity=from.opacity;to.color=from.color;
        applyButton(index,to);
        return true;
    }

    /** The color the selection shares, or null when it is mixed or empty. */
    ArrowTint color(){
        ArrowTint found=null;
        for(int n:selection){
            if(found!=null && found!=item(n).color)return null;
            found=item(n).color;
        }
        return found;
    }
    /** The opacity the selection shares, or -1. */
    int opacity(){
        int found=-1;
        for(int n:selection){
            if(found>=0 && found!=item(n).opacity)return -1;
            found=item(n).opacity;
        }
        return found;
    }
    void setColor(ArrowTint color){edit(()->{for(int n:selection)item(n).color=color;});}
    void originalStyle(){edit(()->{for(int n:selection){item(n).color=ArrowTint.ORIGINAL;item(n).opacity=100;}});}
    /** One slider drag, from here to {@link #end}. */
    void beginOpacity(){end(true);before=state.copy();}
    /** Ignored once something else ended the drag. */
    void dragOpacity(int percent){if(before!=null)for(int n:selection)item(n).opacity=percent;}
    boolean editing(){return before!=null;}
    /** Gives every control in the profile the look the selection shares. A mixed property stays as it is. */
    ArrowRestyle everywhere(){return new ArrowRestyle(color(),opacity());}
    void restyle(ArrowRestyle look){
        edit(()->{
            for(Item i:state.items){
                if(look.color!=null)i.color=look.color;
                if(look.opacity>=0)i.opacity=look.opacity;
            }
            state.others=look.after(state.others);
        });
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
        if(picture()!=null)freeShape=picture().stretch!=1;
        for(int n:selection)if(n>=count()){select(-1);break;}
    }
    Item item(int n){return state.items.get(n);}
    int first(){return selection.isEmpty()?-1:selection.iterator().next();}
    void select(int n){selection.clear();if(n>=0)selection.add(n);match=-1;}
    void toggle(int n){if(!selection.remove(n))selection.add(n);match=-1;}
    void setMode(Mode m){mode=m;match=-1;if(m==Mode.SELECT)selection.clear();}
    void record(State previous){
        // A drag that ends where it began isn't an edit.
        if(previous.same(state))return;
        state.source=null;
        if(undo.size()>=30)undo.removeFirst();
        undo.addLast(previous);redo.clear();match=-1;
    }
    boolean dirty(){return !state.same(base);}
    void edit(Runnable mutation){end(true);State old=state.copy();mutation.run();record(old);}
    void reset(){edit(()->state=load(true));select(0);}
    void undo(){end(true);if(!undo.isEmpty()){redo.addLast(state);state=undo.removeLast();afterHistory();}}
    void redo(){end(true);if(!redo.isEmpty()){undo.addLast(state);state=redo.removeLast();afterHistory();}}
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
        before=null;guideX=guideY=-1;matched=-1;pictureGuideX=pictureGuideY=Float.NaN;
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
