package com.limelight.ui;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One look for every control in a profile. It carries nothing else, so nothing else can spread. Never changes. */
final class ArrowRestyle {
    /** Null leaves colors alone. */
    final ArrowTint color;
    /** Negative leaves opacity alone. */
    final int opacity;
    ArrowRestyle(ArrowTint color,int opacity){this.color=color;this.opacity=opacity;}
    boolean empty(){return color==null && opacity<0;}
    /** Both, with this one on top. */
    ArrowRestyle after(ArrowRestyle first){
        return first==null?this:new ArrowRestyle(color!=null?color:first.color,opacity>=0?opacity:first.opacity);
    }
    static boolean same(ArrowRestyle a,ArrowRestyle b){
        return a==b || a!=null && b!=null && a.color==b.color && a.opacity==b.opacity;
    }

    private boolean restyle(ArrowCoverLayout.Pad[] pads){
        boolean changed=false;
        for(ArrowCoverLayout.Pad p:pads){
            ArrowTint c=color!=null?color:p.color;
            int o=opacity>=0?opacity:p.opacity;
            changed|=c!=p.color||o!=p.opacity;
            p.color=c;p.opacity=o;
        }
        return changed;
    }
    /**
     * Prepares the layouts that aren't open. Nothing is written until the caller applies the edits.
     * A damaged layout is left as it is, because writing it would replace what is still there.
     */
    List<SharedPreferences.Editor> edits(ArrowProfiles profiles,String id,boolean rear,boolean xbox) throws JSONException {
        List<SharedPreferences.Editor> out=new ArrayList<>();
        for(boolean split:new boolean[]{false,true})if(rear || split!=xbox)out.add(front(profiles.front(id,split),split));
        if(!rear){
            SharedPreferences saved=profiles.controls(id);
            SharedPreferences.Editor e=saved.edit();
            try {
                ArrowCoverLayout cover=ArrowCoverLayout.from(saved.getString(ArrowCoverLayout.PREF,null));
                if(restyle(cover.pads))e.putString(ArrowCoverLayout.PREF,cover.json().toString());
            }catch(JSONException|IllegalArgumentException|ClassCastException damaged){/* Left alone. */}
            out.add(e);
        }
        return out;
    }
    private SharedPreferences.Editor front(SharedPreferences saved,boolean split) throws JSONException {
        SharedPreferences.Editor e=saved.edit();
        ArrowStyles before=ArrowStyles.load(saved),styles=ArrowStyles.load(saved);
        for(int id=1;id<=65;id++){
            if(!ArrowStyles.known(id))continue;
            boolean own=false;
            try {
                String raw=saved.getString(""+id,null);
                if(raw!=null){
                    JSONObject o=new JSONObject(raw);
                    o.getBoolean("ENABLED");
                    // Play ignores an entry it can't place.
                    own=com.limelight.binding.input.virtual_controller.VirtualControllerConfigurationLoader
                            .fit(new JSONObject(raw),1000,600,split);
                    if(own && opacity>=0 && o.optInt("OPACITY",100)!=opacity)e.putString(""+id,o.put("OPACITY",opacity).toString());
                }
            }catch(JSONException|ClassCastException damaged){/* Left alone. The default control still gets the look. */}
            // A saved entry has its own opacity. This one is for controls without a place.
            styles.put(id,color!=null?color:styles.color(id),own||opacity<0?styles.opacity(id):opacity);
        }
        styles.save(e,before);
        try {
            String raw=saved.getString(ArrowCoverLayout.EXTRAS,null);
            if(raw!=null){
                ArrowCoverLayout.Pad[] pads=ArrowCoverLayout.extras(new JSONArray(raw));
                if(restyle(pads)){
                    JSONArray clean=new JSONArray();
                    for(ArrowCoverLayout.Pad p:pads)clean.put(ArrowCoverLayout.writePad(p));
                    e.putString(ArrowCoverLayout.EXTRAS,clean.toString());
                }
            }
        }catch(JSONException|IllegalArgumentException|ClassCastException damaged){/* Left alone. */}
        return e;
    }
}
