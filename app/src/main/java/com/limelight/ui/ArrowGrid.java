package com.limelight.ui;

import org.json.JSONException;
import org.json.JSONObject;

final class ArrowGrid {
    static final int[] SPACING = {4,8,12,16,24};
    int spacing=12;
    boolean visible=true, grid=true, centers=true, edges=true, sizes=true;
    ArrowGrid copy() {
        ArrowGrid g=new ArrowGrid();
        g.spacing=spacing;g.visible=visible;g.grid=grid;g.centers=centers;g.edges=edges;g.sizes=sizes;
        return g;
    }
    boolean same(ArrowGrid g) {
        return spacing==g.spacing && visible==g.visible && grid==g.grid && centers==g.centers && edges==g.edges && sizes==g.sizes;
    }
    static ArrowGrid from(String raw) throws JSONException {
        ArrowGrid g=new ArrowGrid();
        if(raw==null) return g;
        JSONObject o=new JSONObject(raw);
        for(int n:SPACING) if(n==o.optInt("spacing")) g.spacing=n;
        g.visible=o.optBoolean("visible",true);g.grid=o.optBoolean("grid",true);
        g.centers=o.optBoolean("centers",true);g.edges=o.optBoolean("edges",true);g.sizes=o.optBoolean("sizes",true);
        return g;
    }
    JSONObject json() throws JSONException {
        return new JSONObject().put("spacing",spacing).put("visible",visible).put("grid",grid)
                .put("centers",centers).put("edges",edges).put("sizes",sizes);
    }
}
