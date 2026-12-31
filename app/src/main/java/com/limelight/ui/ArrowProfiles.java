package com.limelight.ui;

import com.limelight.R;
import android.content.Context;
import android.content.SharedPreferences;
import com.limelight.preferences.PreferenceConfiguration;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Control-only profiles. A stream never swaps the host or the stream quality preferences. */
public final class ArrowProfiles {
    // The index is persisted in profiles and exported JSON. Never reorder this table.
    static final int[] ICONS = {R.drawable.ar_gamepad,R.drawable.ar_arrow,R.drawable.ar_car,
            R.drawable.ar_arcade,R.drawable.ar_display,R.drawable.ar_star,R.drawable.ar_rocket,
            R.drawable.ar_race,R.drawable.ar_dice,R.drawable.ar_couch};
    private static final String INDEX = "arrow_profiles_v1";
    private static final String ORIGINAL = "original";
    private static final String[] FLAGS = {"show_keyboard","show_zoom","show_cover","show_gamepad",
            "xbox_preset","pad_enabled","pad_snap","pad_round","pad_vibrate"};
    final Context context;
    private final SharedPreferences index;

    static boolean hasSavedProfiles(Context context) {
        return context.getSharedPreferences(INDEX,0).contains("order");
    }

    public ArrowProfiles(Context context) {
        this.context = context.getApplicationContext();
        index = this.context.getSharedPreferences(INDEX,0);
        if (!index.contains("order")) {
            // Import the existing controls without modifying the 0.5 files.
            SharedPreferences legacy = context.getSharedPreferences("arrow_quick_controls",0);
            SharedPreferences.Editor first = controls(ORIGINAL).edit();
            for (String key : FLAGS) if (legacy.contains(key)) first.putBoolean(key,legacy.getBoolean(key,false));
            for (String key : new String[]{"shortcuts","cover_layout_v1"}) {
                if (legacy.contains(key)) first.putString(key,legacy.getString(key,null));
            }
            boolean xbox = legacy.getBoolean("xbox_preset",false);
            first.putInt("video_percent",legacy.getInt("video_percent",50))
                    .putString("name","My controls").putInt("icon",0).apply();
            for (boolean split : new boolean[]{true,false}) {
                SharedPreferences.Editor dst = front(ORIGINAL,split).edit();
                for (java.util.Map.Entry<String,?> e : context.getSharedPreferences(split?"OSC_ARROW_XBOX":"OSC",0).getAll().entrySet()) {
                    if (e.getKey().matches("[0-9]{1,2}") && e.getValue() instanceof String)
                        dst.putString(e.getKey(),(String)e.getValue());
                }
                dst.apply();
            }
            if (!legacy.contains("show_gamepad")) controls(ORIGINAL).edit().putBoolean("show_gamepad",true).apply();
            if (xbox) controls(ORIGINAL).edit().putBoolean("pad_enabled",true).apply();
            index.edit().putString("order",ORIGINAL).putString("active",ORIGINAL).putString("default",ORIGINAL).apply();
        }
    }
    String active() {return index.getString("active",ORIGINAL);}
    String startup() {return index.getString("default",ORIGINAL);}
    List<String> ids() {return new ArrayList<>(Arrays.asList(index.getString("order",ORIGINAL).split(",")));}
    SharedPreferences controls(String id) {return context.getSharedPreferences("arrow_controls_"+id,0);}
    SharedPreferences current() {return controls(active());}
    SharedPreferences front(String id, boolean split) {
        return context.getSharedPreferences("arrow_"+id+(split?"_xbox":"_classic"),0);
    }
    public static SharedPreferences front(Context context, boolean split) {
        ArrowProfiles p = new ArrowProfiles(context);
        return p.front(p.active(),split);
    }
    public void startStream() {activate(startup());}
    public boolean padEnabled(boolean fallback) {return current().getBoolean("pad_enabled",fallback);}
    public void setPadEnabled(boolean value) {current().edit().putBoolean("pad_enabled",value).apply();}
    String name(String id) {return controls(id).getString("name","My controls");}
    int iconIndex(String id) {
        int i=controls(id).getInt("icon",0);
        return i>=0&&i<ICONS.length?i:0;
    }
    int activeIcon() {return ICONS[iconIndex(active())];}
    public String activeName() {return name(active());}
    void activate(String id) {
        if (!ids().contains(id)) throw new IllegalArgumentException("Unknown profile");
        ArrowToolbarSettings.migrateMonitorPins(controls(id));
        index.edit().putString("active",id).apply();
    }
    void setStartup(String id) {
        if (ids().contains(id)) index.edit().putString("default",id).apply();
    }
    private static String cleanName(String name) {
        name=name.trim();
        if (name.length()<1 || name.length()>44 || name.matches("(?s).*\\p{Cntrl}.*"))
            throw new IllegalArgumentException("Choose a name with 1–44 characters.");
        return name;
    }
    private String freeName(String id,String name) {
        name = cleanName(name);
        for (String other : ids()) if (!other.equals(id) && name(other).equalsIgnoreCase(name))
            throw new IllegalArgumentException("That name is already in use.");
        return name;
    }
    void rename(String id,String name,int icon) {
        name = freeName(id,name);
        controls(id).edit().putString("name",name).putInt("icon",icon).apply();
    }
    private void register(String id) {
        index.edit().putString("order",index.getString("order",ORIGINAL)+","+id).apply();
    }
    String create(String name,int icon,boolean xbox) {
        String id=write(name,icon,xbox?ArrowStart.HANDHELD:ArrowStart.FULLSCREEN,null,50);
        register(id);
        return id;
    }
    /** Everything a new profile starts with, in one step. The list doesn't know it yet. */
    private String write(String name,int icon,ArrowStart start,ArrowStart base,int percent) {
        String id=UUID.randomUUID().toString();
        name=freeName(id,name);
        SharedPreferences.Editor e=controls(id).edit().putString("name",name).putInt("icon",icon)
                .putBoolean("xbox_preset",start.split(base)).putBoolean("pad_enabled",start.gamepad())
                .putInt("video_percent",start.split(base)?Math.max(40,Math.min(65,percent)):50)
                .putBoolean("show_gamepad",true).putBoolean("show_profiles",true);
        // Without the gamepad these are what someone reaches for. The gamepad button brings it back.
        if (!start.gamepad()) e.putBoolean("show_keyboard",true).putBoolean("show_mouse",true);
        resetFront(id,false);
        e.apply();
        return id;
    }
    public void resetCurrentFront(boolean split) {
        resetFront(active(),split);
    }
    private void resetFront(String id,boolean split) {
        SharedPreferences.Editor classic=front(id,split).edit().clear();
        if (!split) {
            for (java.util.Map.Entry<String,JSONObject> place : ArrowStart.overlay().entrySet())
                classic.putString(place.getKey(),place.getValue().toString());
        }
        classic.apply();
    }
    /**
     * Creates a profile and uses it. A name that isn't allowed throws before anything is written, and the list,
     * the profile in use and the startup profile change together.
     */
    String createAndUse(String name,int icon,ArrowStart start,ArrowStart base,int percent,boolean startup) {
        String id=write(name,icon,start,base,percent);
        ArrowToolbarSettings.migrateMonitorPins(controls(id));
        SharedPreferences.Editor e=index.edit().putString("order",index.getString("order",ORIGINAL)+","+id).putString("active",id);
        if (startup) e.putString("default",id);
        e.apply();
        return id;
    }
    void delete(String id) {
        List<String> keep=ids();
        if (keep.size()<=1 || !keep.remove(id)) throw new IllegalArgumentException("Keep at least one profile.");
        SharedPreferences.Editor e=index.edit().putString("order",android.text.TextUtils.join(",",keep));
        if (id.equals(startup())) e.putString("default",keep.get(0));
        if (id.equals(active())) e.putString("active",id.equals(startup())?keep.get(0):startup());
        e.apply();
        controls(id).edit().clear().apply();
        front(id,true).edit().clear().apply();
        front(id,false).edit().clear().apply();
    }
    static int bounded(JSONObject obj,String key,int lo,int hi) throws JSONException {
        int v=obj.getInt(key);
        if(v<lo || v>hi) throw new JSONException("Invalid "+key);
        return v;
    }
    private static JSONObject button(JSONObject obj) throws JSONException {
        JSONObject out=new JSONObject();
        for (String k : new String[]{"LEFT","TOP","WIDTH","HEIGHT","PANEL_W","PANEL_H"}) {
            if (k.startsWith("PANEL") && !obj.has(k)) continue;
            int low = (k.equals("LEFT") || k.equals("TOP")) ? -32768 : 1;
            out.put(k,bounded(obj,k,low,32768));
        }
        out.put("ENABLED",obj.getBoolean("ENABLED"));
        if (obj.has("LOCK")) out.put("LOCK",obj.getBoolean("LOCK"));
        if (out.has("PANEL_W")!=out.has("PANEL_H")) throw new JSONException("Incomplete panel dimensions");
        if (out.has("PANEL_W") && (out.getInt("PANEL_W")<2 || out.getInt("PANEL_H")<2))
            throw new JSONException("Invalid panel dimensions");
        if (obj.has("OPACITY")) out.put("OPACITY",bounded(obj,"OPACITY",0,100));
        return out;
    }

    // Reconstruct only recognized fields, both on import and export.
    JSONObject export(String id) throws JSONException {
        SharedPreferences c=controls(id);
        JSONObject o=new JSONObject().put("format","arrow-controls").put("version",1)
                .put("name",name(id)).put("icon",c.getInt("icon",0)).put("video_percent",c.getInt("video_percent",50));
        for (String k:FLAGS) if (c.contains(k)) o.put(k,c.getBoolean(k,false));
        PreferenceConfiguration pref=PreferenceConfiguration.readPreferences(context);
        if(!o.has("pad_enabled")) o.put("pad_enabled",pref.onscreenController);
        if(!o.has("pad_vibrate")) o.put("pad_vibrate",pref.enableKeyboardVibrate);
        o.put("shortcuts",shortcuts(new JSONArray(c.getString("shortcuts","[]"))));
        o.put("toolbar",ArrowToolbarSettings.exportBar(c,o.getJSONArray("shortcuts").length(),
                context.getSharedPreferences("arrow_quick_controls",0).getBoolean("show_profiles",true)));
        o.put("cover",ArrowCoverLayout.from(c.getString("cover_layout_v1",null)).json());
        for(boolean xbox:new boolean[]{false,true}) {
            JSONObject out=new JSONObject();
            for (java.util.Map.Entry<String,?> e : front(id,xbox).getAll().entrySet()) {
                if (e.getKey().matches("[0-9]{1,2}")) out.put(e.getKey(),button(new JSONObject((String)e.getValue())));
            }
            String custom=front(id,xbox).getString(ArrowCoverLayout.EXTRAS,"[]");
            out.put(ArrowCoverLayout.EXTRAS,ArrowCoverLayout.normalized(new JSONArray(custom)));
            ArrowStyles styles=ArrowStyles.load(front(id,xbox));
            if(!styles.empty())out.put(ArrowStyles.KEY,styles.json());
            // Damaged places are left out, so the copy is automatic there. Older versions skip this field.
            JSONObject pictures=new JSONObject();
            for(java.util.Map.Entry<String,ArrowPicture> e:ArrowPicture.loadAll(front(id,xbox)).entrySet())
                pictures.put(e.getKey(),e.getValue().json());
            if(pictures.length()>0)out.put("pictures",pictures);
            o.put(xbox?"xbox":"classic",out);
            o.put(xbox?"xboxGrid":"classicGrid",ArrowGrid.from(c.getString(xbox?"grid_xbox":"grid_classic",null)).json());
        }
        return o;
    }
    private static JSONArray shortcuts(JSONArray array) throws JSONException {
        if(array.length()>ArrowToolbarSettings.MAX_SHORTCUTS) throw new JSONException("Too many shortcuts");
        JSONArray clean=new JSONArray();
        for(int i=0;i<array.length();i++) {
            JSONObject item=array.getJSONObject(i);
            ArrowShortcut key=new ArrowShortcut(item.getString("label"),item.getString("chord"),item.optInt("symbol",0));
            clean.put(new JSONObject().put("label",key.label).put("chord",key.chord).put("symbol",key.symbol));
        }
        return clean;
    }
    String copyIn(JSONObject data,String name) throws JSONException {
        if (!"arrow-controls".equals(data.getString("format")) || data.getInt("version")!=1)
            throw new JSONException("Unsupported profile format");
        String id=UUID.randomUUID().toString();
        SharedPreferences.Editor c=controls(id).edit();
        for (String k:FLAGS) if (data.has(k)) c.putBoolean(k,data.getBoolean(k));
        c.putInt("video_percent",bounded(data,"video_percent",40,65));
        c.putString("shortcuts",shortcuts(data.getJSONArray("shortcuts")).toString());
        if(data.has("toolbar")) ArrowToolbarSettings.importBar(data.getJSONObject("toolbar"),c,data.getJSONArray("shortcuts").length());
        c.putString("cover_layout_v1",ArrowCoverLayout.from(data.getJSONObject("cover").toString()).json().toString());
        ArrayList<SharedPreferences.Editor> layouts=new ArrayList<>();
        for(boolean xbox:new boolean[]{false,true}) {
            String key=xbox?"xbox":"classic";
            SharedPreferences.Editor dst=front(id,xbox).edit();
            JSONObject source=data.getJSONObject(key);
            for(int i=1;i<=65;i++) {
                if(i>16 && i!=65)continue;
                String n=String.valueOf(i);
                if(source.has(n)) dst.putString(n,button(source.getJSONObject(n)).toString());
            }
            if(source.has(ArrowCoverLayout.EXTRAS))dst.putString(ArrowCoverLayout.EXTRAS,
                    ArrowCoverLayout.normalized(source.getJSONArray(ArrowCoverLayout.EXTRAS)).toString());
            if(source.has(ArrowStyles.KEY))ArrowStyles.from(source.getJSONObject(ArrowStyles.KEY),true).save(dst,new ArrowStyles());
            if(source.has("pictures")){
                JSONObject pictures=source.getJSONObject("pictures");
                for(String screen:ArrowPicture.SCREENS)if(pictures.has(screen))
                    dst.putString(ArrowPicture.PREFIX+screen,ArrowPicture.from(pictures.getJSONObject(screen)).json().toString());
            }
            layouts.add(dst);
            c.putString("grid_"+key,ArrowGrid.from(data.getJSONObject(key+"Grid").toString()).json().toString());
        }
        rename(id,name,bounded(data,"icon",0,ICONS.length-1));
        for(SharedPreferences.Editor edit:layouts) edit.apply();
        c.apply();
        register(id);
        return id;
    }
}
