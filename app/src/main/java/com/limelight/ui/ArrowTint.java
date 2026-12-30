package com.limelight.ui;

import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import com.limelight.R;

/**
 * The colors a control can have. Each has a deep tone that keeps light text readable and a pale one for a press,
 * so a held control stands out in every color. The names are stored in profiles. Never rename them.
 */
public enum ArrowTint {
    /** Arrow's gray, drawn exactly as before colors existed. */
    ORIGINAL("",0x888888,0xf29abb,R.string.ar_tint_original),
    ROSE("rose",0xb03a66,0xf9b9cf,R.string.ar_tint_rose),
    PLUM("plum",0x86398a,0xe9b4ea,R.string.ar_tint_plum),
    LAVENDER("lavender",0x6a53b5,0xcfc0fa,R.string.ar_tint_lavender),
    BLUE("blue",0x2f68ad,0xaed0fa,R.string.ar_tint_blue),
    TEAL("teal",0x23766d,0x9fe0d6,R.string.ar_tint_teal),
    AMBER("amber",0x8f601a,0xf5d38f,R.string.ar_tint_amber);

    final String wire;
    /** Without alpha. */
    public final int rest,pressed;
    /** Between the two, for thin outlines and for artwork with dark letters. */
    public final int line;
    final int label;
    ArrowTint(String wire,int rest,int pressed,int label){this.wire=wire;this.rest=rest;this.pressed=pressed;this.label=label;
        int middle=0;
        for(int shift=0;shift<24;shift+=8)middle|=((rest>>shift&255)+(pressed>>shift&255))/2<<shift;
        line=wire.isEmpty()?rest:middle;
    }

    /** A color this version doesn't know is the original one. It never costs someone the button itself. */
    public static ArrowTint from(String wire){
        for(ArrowTint t:values())if(t.wire.equals(wire))return t;
        return ORIGINAL;
    }
    /** For the drawn Classic buttons. It keeps their shading and dark letters. */
    public ColorFilter filter(boolean held){
        if(this==ORIGINAL)return null;
        int c=held?pressed:line;
        // The artwork is mid gray, so its average becomes this color.
        float r=(c>>16&255)/136f,g=(c>>8&255)/136f,b=(c&255)/136f;
        return new ColorMatrixColorFilter(new float[]{
                .213f*r,.715f*r,.072f*r,0,0,
                .213f*g,.715f*g,.072f*g,0,0,
                .213f*b,.715f*b,.072f*b,0,0,
                0,0,0,1,0});
    }
}
