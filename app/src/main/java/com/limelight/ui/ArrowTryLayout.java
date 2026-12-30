package com.limelight.ui;

import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** An unsaved gamepad layout for Try mode. Its keys lead nowhere, so nothing can reach the PC. */
public final class ArrowTryLayout {
    public final Map<String,JSONObject> elements=new HashMap<>();
    public final boolean xbox,haptics;
    public final ArrowKeySender keys=new ArrowKeySender((key,direction,modifiers)->{});
    final List<ArrowCoverLayout.Pad> pads=new ArrayList<>();

    ArrowTryLayout(boolean xbox,boolean haptics){this.xbox=xbox;this.haptics=haptics;}
}
