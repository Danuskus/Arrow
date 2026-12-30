package com.limelight.ui;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Shares the existing 0.1 position preferences so upgrades keep the toolbar placement. */
public final class ArrowToolbarSettings {
    public static final int MAX_SHORTCUTS = 8;
    private static final String[] DEFAULTS = {"keyboard","zoom","cover","gamepad","profiles"};
    private static final String[] SCALES = {"size","opacity","grip"};
    private static final int[] LOW = {40,35,15}, HIGH = {64,100,100}, DEFAULT = {48,100,32};
    final SharedPreferences prefs;
    public ArrowToolbarSettings(Context context) { profiles = new ArrowProfiles(context); prefs = context.getSharedPreferences("arrow_quick_controls", Context.MODE_PRIVATE); }
    private final ArrowProfiles profiles;
    SharedPreferences controls() {return profiles.current();}
    public boolean visible(String key) {
        return shown(controls(), key, prefs.getBoolean("show_profiles",true));
    }
    private static boolean shown(SharedPreferences c, String key, boolean profilesDefault) {
        boolean fallback = "profiles".equals(key) ? profilesDefault :
                key.startsWith("slot") || "keyboard".equals(key) || "zoom".equals(key) || "cover".equals(key);
        return c.getBoolean("show_"+key,fallback);
    }
    public void setVisible(String key,boolean value) {
        controls().edit().putBoolean("show_"+key,value).apply();
    }
    public int appearance(int which) {
        return Math.max(LOW[which],Math.min(HIGH[which],controls().getInt("bar_"+SCALES[which],DEFAULT[which])));
    }
    void setAppearance(int which,int value) {
        controls().edit().putInt("bar_"+SCALES[which],Math.max(LOW[which],Math.min(HIGH[which],value))).apply();
    }
    static int min(int which) {return LOW[which];}
    static int max(int which) {return HIGH[which];}
    static String slot(int i) {return "slot"+i;}
    private static List<String> order(SharedPreferences c,int count) {
        java.util.LinkedHashSet<String> valid=new java.util.LinkedHashSet<>(java.util.Arrays.asList(DEFAULTS));
        for (int i=0;i<count;i++) valid.add(slot(i));
        valid.addAll(ArrowActions.ids());
        for(int i=1;i<=12;i++)valid.add("monitor"+i);
        List<String> ids=new ArrayList<>();
        for (String key:c.getString("bar_order","").split(",")) if(valid.remove(key)) ids.add(key);
        ids.addAll(valid);
        return ids;
    }
    List<String> order(int count) {return order(controls(),count);}
    List<String> pins(int count) {
        List<String> result=new ArrayList<>();
        for(String id:order(count)) if(visible(id)) result.add(id);
        return result;
    }
    void reorder(List<String> keys) {
        controls().edit().putString("bar_order",android.text.TextUtils.join(",",keys)).apply();
    }
    /** Move untouched 0.7 numbered monitor pins out of the eight keyboard slots.
     *  Leave renamed, custom-symbol and intentionally unpinned shortcuts alone. */
    static void migrateMonitorPins(SharedPreferences c){
        if(c.getBoolean("standalone_monitors",false))return;
        SharedPreferences.Editor edit=c.edit().putBoolean("standalone_monitors",true);
        try{
            JSONArray old=new JSONArray(c.getString("shortcuts","[]"));
            if(old.length()>MAX_SHORTCUTS)return;
            JSONArray retained=new JSONArray();
            List<String> ids=order(c,old.length());
            for(int i=0;i<old.length();i++){
                JSONObject item=old.getJSONObject(i);
                String label=item.getString("label");
                boolean visible=shown(c,slot(i),false);
                int number=0;
                if(visible && label.matches("Mon ([1-9]|1[0-2])") && item.optInt("symbol",0)==0){
                    int n=Integer.parseInt(label.substring(4));
                    if(ArrowActions.monitor(n).chord.equals(item.getString("chord")))number=n;
                }
                if(number!=0){
                    String target="monitor"+number;
                    ids.remove(target);
                    ids.set(ids.indexOf(slot(i)),target);
                    edit.putBoolean("show_"+target,true);
                }else{
                    String target=slot(retained.length());
                    ids.set(ids.indexOf(slot(i)),target);
                    edit.putBoolean("show_"+target,visible);
                    retained.put(item);
                }
            }
            if(retained.length()!=old.length()){
                for(int i=retained.length();i<old.length();i++)edit.remove("show_"+slot(i));
                edit.putString("bar_order",android.text.TextUtils.join(",",ids));
                edit.putString("shortcuts",retained.toString());
            }
            edit.apply();
        }catch(JSONException | ClassCastException invalid){
            // Do not rewrite a damaged profile. The normal reader recovers valid rows.
        }
    }
    // Slots are positional. Compact the associated pins atomically when a shortcut is deleted.
    void delete(int index) {
        List<ArrowShortcut> items = shortcuts();
        if (index < 0 || index >= items.size()) return;
        List<String> ids=order(items.size());
        ids.remove(slot(index));
        SharedPreferences.Editor edit=controls().edit();
        for(int i=index+1;i<items.size();i++){
            ids.set(ids.indexOf(slot(i)),slot(i-1));
            edit.putBoolean("show_"+slot(i-1),visible(slot(i)));
        }
        items.remove(index);
        edit.remove("show_"+slot(items.size())).putString("bar_order",android.text.TextUtils.join(",",ids));
        write(edit,items);
    }
    static JSONObject exportBar(SharedPreferences c,int count,boolean profilesDefault) throws JSONException {
        JSONObject out=new JSONObject();
        JSONArray layout=new JSONArray();
        for (String id:order(c,count)) layout.put(new JSONObject().put("id",id).put("show",shown(c,id,profilesDefault)));
        for(int i=0;i<SCALES.length;i++) out.put(SCALES[i],c.getInt("bar_"+SCALES[i],DEFAULT[i]));
        return out.put("layout",layout);
    }
    static void importBar(JSONObject bar,SharedPreferences.Editor e,int count) throws JSONException {
        for(int i=0;i<SCALES.length;i++) if(bar.has(SCALES[i]))
            e.putInt("bar_"+SCALES[i],ArrowProfiles.bounded(bar,SCALES[i],LOW[i],HIGH[i]));
        JSONArray layout=bar.getJSONArray("layout");
        if(layout.length()>64) throw new JSONException("Too many actions");
        List<String> keys=new ArrayList<>();
        for(int i=0;i<layout.length();i++){
            JSONObject row=layout.getJSONObject(i);
            String id=row.getString("id");
            if(!ArrowActions.ids().contains(id) && ArrowActions.number(id)==0 && !(id.matches("slot[0-7]") && id.charAt(4)-'0'<count)) continue;
            if(keys.contains(id)) throw new JSONException("Duplicate toolbar action");
            e.putBoolean("show_"+id,row.getBoolean("show"));
            keys.add(id);
        }
        e.putString("bar_order",android.text.TextUtils.join(",",keys));
    }
    public boolean vibrate(boolean fallback) {return controls().getBoolean("pad_vibrate",fallback);}
    public boolean xboxPreset() { return controls().getBoolean("xbox_preset",false); }
    public boolean snap() { return controls().getBoolean("pad_snap", true); }
    public void setSnap(boolean value) { controls().edit().putBoolean("pad_snap",value).apply(); }
    public boolean lockRound() { return controls().getBoolean("pad_round", true); }
    public void setLockRound(boolean value) { controls().edit().putBoolean("pad_round",value).apply(); }
    public void setXboxPreset(boolean value) { controls().edit().putBoolean("xbox_preset",value).apply(); }
    public int videoPercent() { return Math.max(40,Math.min(65,controls().getInt("video_percent",50))); }
    /** Where the current profile and layout put the video on one kind of screen. Null is automatic. */
    public ArrowPicture picture(String screen) {return ArrowPicture.load(profiles.front(profiles.active(),xboxPreset()),screen);}
    public boolean hasPicture() {return !ArrowPicture.loadAll(profiles.front(profiles.active(),xboxPreset())).isEmpty();}
    public void setVideoPercent(int value) { controls().edit().putInt("video_percent",Math.max(40,Math.min(65,value))).apply(); }
    public List<ArrowShortcut> shortcuts() {
        List<ArrowShortcut> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(controls().getString("shortcuts", "[]"));
            for (int i=0;i<array.length() && result.size()<MAX_SHORTCUTS;i++) {
                try {
                    JSONObject item = array.getJSONObject(i);
                    result.add(new ArrowShortcut(item.getString("label"),item.getString("chord"),item.optInt("symbol",0)));
                } catch (Exception ignored) { /* Ignore just the damaged entry. */ }
            }
        } catch (Exception ignored) { /* A damaged preference must not break streaming. */ }
        return result;
    }
    public void save(List<ArrowShortcut> shortcuts) {
        write(controls().edit(),shortcuts);
    }
    private void write(SharedPreferences.Editor editor,List<ArrowShortcut> shortcuts) {
        if (shortcuts.size()>MAX_SHORTCUTS) throw new IllegalArgumentException("Up to eight shortcuts are supported.");
        JSONArray array=new JSONArray();
        for (ArrowShortcut shortcut:shortcuts) {
            JSONObject item=new JSONObject();
            try { item.put("label",shortcut.label); item.put("chord",shortcut.chord);item.put("symbol",shortcut.symbol); }
            catch (org.json.JSONException e) { throw new IllegalArgumentException(e); }
            array.put(item);
        }
        editor.putString("shortcuts",array.toString()).apply();
    }
}
