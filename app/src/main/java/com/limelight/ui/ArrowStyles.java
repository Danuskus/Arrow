package com.limelight.ui;

import android.content.SharedPreferences;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Colors of the built-in controls in one layout, and the opacity of those without a saved position. They have their
 * own entry because a control that was never moved keeps its default place on every screen. Older versions skip it.
 */
public final class ArrowStyles {
    static final String KEY="styles";
    static final class Look {
        final ArrowTint color;
        /** Used only while the control has no saved entry. That entry's own opacity comes first. */
        final int opacity;
        Look(ArrowTint color,int opacity){this.color=color;this.opacity=opacity;}
        boolean plain(){return color==ArrowTint.ORIGINAL && opacity==100;}
    }
    private static final Look PLAIN=new Look(ArrowTint.ORIGINAL,100);
    private final Map<Integer,Look> looks=new TreeMap<>();

    /** D-pad to Guide, and the Classic trackpad. */
    static boolean known(int id){return id>=1 && id<=16 || id==65;}

    /** Reading never repairs or writes anything. An entry that makes no sense is the original look. */
    public static ArrowStyles load(SharedPreferences front){
        try {
            String raw=front.getString(KEY,null);
            return raw==null?new ArrowStyles():from(new JSONObject(raw),false);
        }catch(JSONException|ClassCastException damaged){return new ArrowStyles();}
    }
    /** @param strict reject a wrong opacity, as imports do for every other number */
    static ArrowStyles from(JSONObject all,boolean strict) throws JSONException {
        ArrowStyles out=new ArrowStyles();
        for(int id=1;id<=65;id++)if(known(id) && all.has(""+id)) try {
            JSONObject o=all.getJSONObject(""+id);
            out.put(id,ArrowTint.from(o.optString("color","")),o.has("opacity")?ArrowProfiles.bounded(o,"opacity",0,100):100);
        }catch(JSONException bad){if(strict)throw bad;}
        return out;
    }
    JSONObject json(){
        try {
            JSONObject all=new JSONObject();
            for(Map.Entry<Integer,Look> e:looks.entrySet()){
                JSONObject o=new JSONObject();
                if(e.getValue().color!=ArrowTint.ORIGINAL)o.put("color",e.getValue().color.wire);
                if(e.getValue().opacity!=100)o.put("opacity",e.getValue().opacity);
                all.put(""+e.getKey(),o);
            }
            return all;
        }catch(JSONException impossible){throw new IllegalStateException(impossible);}
    }
    Look get(int id){Look l=looks.get(id);return l==null?PLAIN:l;}
    public ArrowTint color(int id){return get(id).color;}
    public int opacity(int id){return get(id).opacity;}
    void put(int id,ArrowTint color,int opacity){
        Look l=new Look(color,opacity);
        if(l.plain())looks.remove(id);else looks.put(id,l);
    }
    boolean empty(){return looks.isEmpty();}
    /** Writes only a difference, so an unedited layout keeps its file. */
    void save(SharedPreferences.Editor e,ArrowStyles before){
        if(json().toString().equals(before.json().toString()))return;
        if(empty())e.remove(KEY);else e.putString(KEY,json().toString());
    }
}
