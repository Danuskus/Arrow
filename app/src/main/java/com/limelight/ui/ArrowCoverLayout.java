package com.limelight.ui;

import android.content.Context;
import android.graphics.RectF;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Positions use the player's left and right. Only the physical cover reflects X. */
final class ArrowCoverLayout {
    static final int COUNT = 8;
    static final int MAX_FRONT = 16;
    static final String EXTRAS = "custom_buttons";
    enum Mode { TAP, HOLD, TOGGLE }
    static final String PREF = "cover_layout_v1";
    final Pad[] pads = new Pad[COUNT];
    ArrowGrid grid = new ArrowGrid();
    boolean haptics = true, snap = true;

    static final class Pad {
        Key key;
        ArrowShortcut shortcut;
        boolean round, square, locked, visible=true;
        Mode behavior;
        int symbol;
        String caption="";
        Mode mode(){return behavior!=null?behavior:(shortcut==null?Mode.HOLD:Mode.TAP);}
        boolean canSlide(){return mode()==Mode.HOLD && shortcut==null;}
        int opacity=100;
        ArrowTint color=ArrowTint.ORIGINAL;
        private float cx, cy, w, h;

        Pad(Key key, float cx, float cy, float w, float h) {
            this.key = key;
            this.cx = cx;
            this.cy = cy;
            this.w = w;
            this.h = h;
        }

        String label() { return !caption.isEmpty()?caption:shortcut == null ? key.label : shortcut.label; }
        boolean enabled() { return visible && (shortcut != null || key != Key.OFF); }

        RectF box(float width, float height, boolean rear) {
            float pw = w * width, ph = h * height;
            if (round || square) pw = ph = w * Math.min(width, height);
            RectF result = ArrowSnap.fit(cx*width, cy*height, pw, ph, width, height);
            if (rear) result.offsetTo(width-result.right, result.top);
            return result;
        }

        void place(RectF r, float width, float height) {
            cx = r.centerX() / width;
            cy = r.centerY() / height;
            w = r.width() / width;
            h = r.height() / height;
            if (round || square) w = h = Math.min(r.width(),r.height()) / Math.min(width,height);
        }

        void placeLike(Pad p){cx=p.cx;cy=p.cy;w=p.w;h=p.h;}
        boolean contains(RectF r, float x, float y) {
            if (!r.contains(x,y)) return false;
            if (!round) return true;
            float dx = x-r.centerX(), dy = y-r.centerY();
            return dx*dx + dy*dy <= r.width()*r.width()/4;
        }
    }

    ArrowCoverLayout() {
        Key[] defaultKeys = {Key.LB, Key.RB, Key.LT, Key.RT};
        for (int i=0; i<4; i++) {
            pads[i] = new Pad(defaultKeys[i], .25f + (i%2)*.5f, .25f + (i/2)*.5f, .46f, .46f);
        }
        for (int i=4; i<COUNT; i++) {
            pads[i] = new Pad(new Key[]{Key.A,Key.B,Key.X,Key.Y}[i-4],.25f+(i%2)*.5f,i<6?.375f:.875f,.4f,.2f);
            pads[i].visible=false;
        }
    }

    int inputMask(int zones) {
        int result = 0;
        for (int i=0; i<COUNT; i++) {
            if ((zones & (1<<i)) != 0 && pads[i].enabled() && pads[i].shortcut == null) result |= pads[i].key.mask();
        }
        return result;
    }

    private static float fraction(JSONObject json, String key) throws JSONException {
        float f = (float)json.getDouble(key);
        if (!(f > 0 && f <= 1)) throw new JSONException("Invalid cover geometry");
        return f;
    }

    static ArrowCoverLayout load(Context context) {
        try {
            return from(new ArrowToolbarSettings(context).controls().getString(PREF, null));
        } catch (JSONException | IllegalArgumentException | ClassCastException damaged) {
            return new ArrowCoverLayout();
        }
    }
    static ArrowCoverLayout from(String raw) throws JSONException {
            ArrowCoverLayout layout = new ArrowCoverLayout();
            if (raw == null) return layout;
            JSONObject data = new JSONObject(raw);
            layout.snap = data.getBoolean("snap");
            layout.haptics = data.getBoolean("haptics");
            if (data.has("grid")) layout.grid = ArrowGrid.from(data.getJSONObject("grid").toString());
            else if (!layout.snap) layout.grid.visible=layout.grid.grid=layout.grid.centers=layout.grid.edges=layout.grid.sizes=false;
            JSONArray entries = data.getJSONArray("pads");
            if(entries.length()!=4 && entries.length()!=COUNT) throw new JSONException("Incorrect cover pad count");
            for (int i=0; i<entries.length(); i++) {
                layout.pads[i] = readPad(entries.getJSONObject(i));
            }
            return layout;
    }

    private static Pad readPad(JSONObject entry) throws JSONException {
        Pad pad = new Pad(Key.valueOf(entry.getString("key")),fraction(entry,"x"),fraction(entry,"y"),
                fraction(entry,"w"),fraction(entry,"h"));
        pad.round=entry.getBoolean("round");
        pad.square=entry.optBoolean("square",false);
        if(pad.round && pad.square)throw new JSONException("Invalid shape");
        pad.visible=entry.optBoolean("visible",true);
        pad.locked=entry.optBoolean("locked",false) || pad.round || pad.square;
        pad.opacity=entry.has("opacity")?ArrowProfiles.bounded(entry,"opacity",0,100):100;
        pad.color=ArrowTint.from(entry.optString("color",""));
        if(entry.has("chord"))pad.shortcut=new ArrowShortcut(entry.getString("label"),entry.getString("chord"));
        if(entry.has("mode"))pad.behavior=Mode.valueOf(entry.getString("mode"));
        pad.caption=entry.optString("caption","").trim();
        if(pad.caption.length()>16 || pad.caption.matches("(?s).*\\p{Cntrl}.*"))throw new JSONException("Invalid caption");
        if(entry.has("symbol"))pad.symbol=ArrowProfiles.bounded(entry,"symbol",0,ArrowActions.SYMBOLS.length);
        return pad;
    }
    static JSONObject writePad(Pad pad) throws JSONException {
        JSONObject entry=new JSONObject().put("key",pad.key.name()).put("round",pad.round)
                .put("square",pad.square).put("mode",pad.mode().name()).put("symbol",pad.symbol)
                .put("caption",pad.caption).put("locked",pad.locked).put("visible",pad.visible)
                .put("opacity",pad.opacity).put("x",pad.cx).put("y",pad.cy).put("w",pad.w).put("h",pad.h);
        if(pad.color!=ArrowTint.ORIGINAL)entry.put("color",pad.color.wire);
        if(pad.shortcut!=null)entry.put("label",pad.shortcut.label).put("chord",pad.shortcut.chord);
        return entry;
    }

    static Pad[] extras(JSONArray array) throws JSONException {
        if(array.length()>MAX_FRONT)throw new JSONException("Too many custom buttons");
        Pad[] result=new Pad[array.length()];
        for(int i=0;i<result.length;i++)result[i]=readPad(array.getJSONObject(i));
        return result;
    }
    static Pad[] loadExtras(Context context,boolean xbox) {
        try{
            return extras(new JSONArray(ArrowProfiles.front(context,xbox).getString(EXTRAS,"[]")));
        }catch(IllegalArgumentException|JSONException|ClassCastException e){return new Pad[0];}
    }
    static JSONArray normalized(JSONArray input) throws JSONException {
        JSONArray clean=new JSONArray();
        for(Pad pad:extras(input))clean.put(writePad(pad));
        return clean;
    }
    JSONObject json() throws JSONException {
            JSONArray entries=new JSONArray();
            for(Pad pad:pads)entries.put(writePad(pad));
            return new JSONObject().put("grid",grid.json()).put("pads",entries).put("snap",snap).put("haptics",haptics);
    }
    void save(Context context) {
        try {
            new ArrowToolbarSettings(context).controls().edit().putString(PREF, json().toString()).apply();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
}
