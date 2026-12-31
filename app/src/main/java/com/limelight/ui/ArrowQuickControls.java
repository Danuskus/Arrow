package com.limelight.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;

import com.limelight.R;

/** Small in-stream control strip. Only the handle moves it; buttons never send PC input. */
public class ArrowQuickControls extends LinearLayout {
    private static final float GRIP_ALPHA = 0.70f;
    private final SharedPreferences preferences;
    private final ImageButton handle;
    private final ImageButton configure;
    private final ImageButton menu;
    private final ArrowToolbarSettings settings;
    private final LinearLayout actionRow;
    private final HorizontalScrollView scroller;
    private int desiredWidth, buttonSize=48;
    private float opacity=1f, collapsedOpacity=.32f;
    private final java.util.Map<String,ImageButton> buttons = new java.util.LinkedHashMap<>();
    private final java.util.Set<String> active = new java.util.HashSet<>();
    public interface ActionListener { void onAction(String action, ArrowShortcut shortcut); }
    private ActionListener listener = (action, shortcut) -> {};
    private final int touchSlop;
    private View container;
    private int pointerId = -1;
    private float downX, downY, initialX, initialY;
    private float fractionX, fractionY;
    private boolean dragging, collapsed, held;
    private final Runnable reposition = this::place;
    private final OnLayoutChangeListener containerLayout = (v,l,t,r,b,ol,ot,or,ob) -> {
        if (pointerId == -1) place();
    };

    public ArrowQuickControls(Context context) { this(context, null); }
    public ArrowQuickControls(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public ArrowQuickControls(Context context, AttributeSet attrs, int style) {
        this(context,attrs,style,false);
    }

    // Practice shares the real grip, layout, touch slop and timing. It has no profile,
    // preferences, live host or editor. Its two actions open local examples only.
    static ArrowQuickControls practice(Context context, android.os.Bundle state, Runnable showMenu, Runnable showGear) {
        ArrowQuickControls bar = new ArrowQuickControls(context,null,0,true);
        bar.menu.setOnClickListener(v -> showMenu.run());
        bar.configure.setOnClickListener(v -> showGear.run());
        bar.fractionX = state.getFloat("x", .5f);
        bar.fractionY = state.getFloat("y", .5f);
        bar.collapsed = state.getBoolean("collapsed");
        bar.applyGripState();
        return bar;
    }

    void savePractice(android.os.Bundle state) {
        state.putFloat("x",fractionX);
        state.putFloat("y",fractionY);
        state.putBoolean("collapsed",collapsed);
    }

    private ArrowQuickControls(Context context, AttributeSet attrs, int style, boolean practice) {
        super(context, attrs, style);
        setOrientation(HORIZONTAL);
        setClickable(true);
        setFocusable(false);
        setElevation(dp(20));
        setBackground(pill(0xeb251421, dp(20)));
        settings = practice ? null : new ArrowToolbarSettings(context);
        preferences = practice ? null : settings.prefs;
        if (!practice) {
            fractionX = preferences.getFloat("x", 1f);
            fractionY = preferences.getFloat("y", 0f);
            collapsed = preferences.getBoolean("collapsed", false);
        }
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        handle = button(R.id.arrow_control_handle, R.drawable.arrow_drag_handle, R.string.arrow_move_controls);
        menu = button(R.id.arrow_menu, R.drawable.ar_menu, R.string.arrow_open_menu);
        addView(handle,new LayoutParams(dp(48),dp(48)));
        actionRow = new LinearLayout(context);
        scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.addView(actionRow,new HorizontalScrollView.LayoutParams(-2,-1));
        addView(scroller,new LayoutParams(0,dp(48),1));
        configure=button(R.id.arrow_settings,R.drawable.arrow_settings,R.string.arrow_configure);
        configure.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        addView(configure,new LayoutParams(dp(48),dp(48)));
        configure.setOnClickListener(v -> openSettings());
        menu.setOnClickListener(v -> listener.onAction("menu",null));
        bindGrip();
        handle.setOnClickListener(v -> {
            if (collapsed) toggleCollapsed();
            else resetPosition();
        });
        handle.setOnLongClickListener(v -> {
            toggleCollapsed();
            return true;
        });
        // The grip owns the touch sequence, including the system long-press timeout.
        if (Build.VERSION.SDK_INT >= 26) handle.setTooltipText(null);
        if (practice) {
            handle.setFocusable(true);
            menu.setFocusable(true);
            configure.setFocusable(true);
            collapsedOpacity=.64f;
        }
        applyGripState();
        reload();
    }

    // The drag recognizer explicitly calls performClick and performLongClick.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void bindGrip(){handle.setOnTouchListener(this::moveHandle);}

    private void toggleCollapsed() {
        collapsed = !collapsed;
        if (preferences != null) preferences.edit().putBoolean("collapsed", collapsed).apply();
        applyGripState();
    }

    private void applyGripState() {
        scroller.setVisibility(collapsed ? GONE : VISIBLE);
        configure.setVisibility(collapsed ? GONE : VISIBLE);
        handle.setContentDescription(getResources().getString(
                collapsed ? R.string.arrow_expand_controls : R.string.arrow_move_controls));
        updateOpacity();
    }

    private void updateOpacity() {
        boolean touching = pointerId != -1 && !held;
        setAlpha(touching ? 1f : collapsed ? collapsedOpacity : opacity);
        handle.setAlpha(collapsed || touching ? 1f : GRIP_ALPHA);
    }

    private final Runnable holdGrip = this::onGripHold;
    private void onGripHold() {
        if (pointerId == -1 || dragging || !isShown()) return;
        held = true;
        handle.setPressed(false);
        handle.performLongClick();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private GradientDrawable pill(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    private ImageButton button(int id, int icon, int description) {
        ImageButton button = new ImageButton(getContext());
        button.setId(id);
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(ArrowStyle.TEXT));
        button.setContentDescription(getResources().getString(description));
        button.setFocusable(false); // Keep typing and physical-controller focus on the stream.
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44f29abb), null, pill(Color.WHITE, dp(24))));
        if (Build.VERSION.SDK_INT >= 26) button.setTooltipText(getResources().getString(description));
        return button;
    }

    public void setActions(Runnable openMenu, Runnable toggleKeyboard) {
        setActionListener((action,shortcut)->{if("menu".equals(action)) openMenu.run(); else if("keyboard".equals(action)) toggleKeyboard.run();});
    }
    public void setActionListener(ActionListener listener) { this.listener=listener; }
    public boolean includesZoom() { return settings != null && settings.visible("zoom"); }
    public void setActiveStates(boolean zoom, boolean cover) {
        mark("zoom",zoom);
        mark("cover",cover);
    }
    public void mark(String key, boolean on) {
        if (on) active.add(key); else active.remove(key);
        ImageButton b=buttons.get(key);
        if(b!=null && b.isSelected()!=on) markActive(b,on);
    }
    private void markActive(ImageButton b,boolean on) {
        b.setSelected(on);
        // The bar under the icon shows it too, not only the color.
        b.setBackground(on ? new ArrowStyle(getContext()).current(true,ArrowStyle.PANEL) :
                new RippleDrawable(ColorStateList.valueOf(0x44f29abb),null,pill(Color.WHITE,dp(24))));
    }
    public void openSettings() { if (settings != null) editor().show(); }
    private int nextMonitor=2;
    public void setNextMonitor(int next){
        if(next<1||next>12)return;
        nextMonitor=next;
        ImageButton b=buttons.get("monitors");
        if(b==null)return;
        String detail=getResources().getString(R.string.ar_cycle_next,next);
        b.setImageResource(ArrowActions.displayIcon(next));
        b.setContentDescription(detail);
        if(Build.VERSION.SDK_INT>=26)b.setTooltipText(detail);
    }
    private ArrowToolbarEditor editor() {
        return new ArrowToolbarEditor(getContext(),settings,()->{reload();listener.onAction("settings",null);},
                ()->listener.onAction("cover_status",null),()->listener.onAction("controller_options",null),
                ()->listener.onAction("cover_editor",null),()->listener.onAction("profiles",null));
    }
    private static int viewId(String id) {
        switch(id) {
            case "keyboard": return R.id.arrow_keyboard;
            case "zoom": return R.id.arrow_zoom;
            case "cover": return R.id.arrow_cover;
            case "gamepad": return R.id.arrow_gamepad;
            case "profiles": return R.id.arrow_profiles;
            default: return View.NO_ID;
        }
    }
    private void addIcon(ImageButton b) {
        actionRow.addView(b,new LayoutParams(dp(buttonSize),dp(buttonSize)));
        desiredWidth+=dp(buttonSize);
    }
    public void reload() {
        actionRow.removeAllViews();
        buttons.clear();
        if (settings == null) {
            desiredWidth=dp(2*buttonSize);
            addIcon(menu);
            return;
        }
        buttonSize=settings.appearance(0);
        opacity=settings.appearance(1)/100f;
        collapsedOpacity=settings.appearance(2)/100f;
        desiredWidth=dp(2*buttonSize);
        updateOpacity();
        addIcon(menu);
        java.util.List<ArrowShortcut> keys=settings.shortcuts();
        for(String id:settings.pins(keys.size())) {
            ImageButton b;
            if(id.startsWith("slot")){
                final int n=id.charAt(4)-'0';
                ArrowShortcut key=keys.get(n);
                b=button(View.NO_ID,ArrowActions.symbol(key,n),R.string.ar_shortcut);
                String description=key.label+" · "+key.chord+". "+getResources().getString(R.string.ar_hold);
                b.setContentDescription(description);
                if(Build.VERSION.SDK_INT>=26)b.setTooltipText(description);
                b.setTag(key.chord);
                b.setOnClickListener(v->listener.onAction("shortcut",key));
                b.setOnLongClickListener(v->{
                    new ArrowShortcutEditor(getContext(),settings,this::reload).edit(n);return true;
                });
            } else if(ArrowActions.number(id)!=0){
                int display=ArrowActions.number(id);
                b=button(View.NO_ID,ArrowActions.displayIcon(display),R.string.ar_monitors);
                b.setTag(id);
                String label=getResources().getString(R.string.arrow_monitor_number,display);
                b.setContentDescription(label);
                if(Build.VERSION.SDK_INT>=26)b.setTooltipText(label);
                b.setOnClickListener(v->listener.onAction(id,null));
            } else {
                b=button(viewId(id),ArrowActions.icon(id),ArrowActions.title(id));
                b.setTag(id);
                b.setOnClickListener(v->listener.onAction(id,null));
                if(id.equals("monitors")){
                    b.setOnClickListener(v->listener.onAction("cycle",null));
                    b.setOnLongClickListener(v->{listener.onAction("monitors",null);return true;});
                }
                if(id.equals("gamepad")||id.equals("cover")){
                    b.setOnLongClickListener(v->{listener.onAction(id.equals("gamepad")?"controller_options":"cover_editor",null);return true;});
                }
            }
            buttons.put(id,b);
            if(active.contains(id)) markActive(b,true);
            addIcon(b);
        }
        setNextMonitor(nextMonitor);
        requestLayout();post(reposition);
    }
    private void size(View v,int side){
        v.getLayoutParams().width=side;v.getLayoutParams().height=side;
        int pad=side/4;
        v.setPadding(pad,pad,pad,pad);
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int max = MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE :
                Math.max(0,MeasureSpec.getSize(widthSpec)-dp(16));
        int side = Math.min(dp(buttonSize),max/3);
        size(handle,side);size(configure,side);
        scroller.getLayoutParams().height=side;
        for(int i=0;i<actionRow.getChildCount();i++)size(actionRow.getChildAt(i),side);
        int width = collapsed ? side : Math.min(max,desiredWidth);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),heightSpec);
    }

    private boolean moveHandle(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                removeCallbacks(holdGrip);
                pointerId = event.getPointerId(0);
                downX = event.getRawX(); downY = event.getRawY();
                initialX = getX(); initialY = getY();
                dragging = held = false;
                view.setPressed(true);
                updateOpacity();
                postDelayed(holdGrip, ViewConfiguration.getLongPressTimeout());
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pointerId == -1 || held || event.findPointerIndex(pointerId) != 0) return true;
                float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                if (!dragging && Math.hypot(dx, dy) > touchSlop) {
                    removeCallbacks(holdGrip);
                    dragging = true;
                }
                if (dragging) moveTo(initialX + dx, initialY + dy);
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == pointerId) finishDrag(false);
                return true;
            case MotionEvent.ACTION_UP:
                if (pointerId != -1) {
                    boolean clicked = !dragging && !held;
                    finishDrag(dragging);
                    if (clicked) view.performClick();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                finishDrag(false);
                return true;
            default:
                return true;
        }
    }

    private float[] bounds() {
        int left = 0, top = 0, right = 0, bottom = 0;
        // Tutorial bounds belong to an inset-safe practice area inside the page.
        if (settings != null && Build.VERSION.SDK_INT >= 23) {
            WindowInsets insets = getRootWindowInsets();
            if (insets != null) {
                left = insets.getStableInsetLeft(); top = insets.getStableInsetTop();
                right = insets.getStableInsetRight(); bottom = insets.getStableInsetBottom();
                if (Build.VERSION.SDK_INT >= 30) {
                    bottom = Math.max(bottom, insets.getInsets(WindowInsets.Type.ime()).bottom);
                }
                if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                    left = Math.max(left, insets.getDisplayCutout().getSafeInsetLeft());
                    top = Math.max(top, insets.getDisplayCutout().getSafeInsetTop());
                    right = Math.max(right, insets.getDisplayCutout().getSafeInsetRight());
                    bottom = Math.max(bottom, insets.getDisplayCutout().getSafeInsetBottom());
                }
            }
        }
        float maxX = Math.max(0, container.getWidth() - getWidth() - right - dp(8));
        float maxY = Math.max(0, container.getHeight() - getHeight() - bottom - dp(8));
        return new float[]{Math.min(left + dp(8), maxX), Math.min(top + dp(8), maxY), maxX, maxY};
    }

    private static float clamp(float value, float low, float high) { return Math.max(low, Math.min(high, value)); }

    private void moveTo(float x, float y) {
        if (container == null || container.getWidth() == 0 || getWidth() == 0) return;
        float[] b = bounds();
        setX(clamp(x, b[0], b[2])); setY(clamp(y, b[1], b[3]));
    }

    private void place() {
        if (container == null || container.getWidth() == 0 || getWidth() == 0) return;
        float[] b = bounds();
        setX(b[0] + clamp(fractionX, 0, 1) * (b[2] - b[0]));
        setY(b[1] + clamp(fractionY, 0, 1) * (b[3] - b[1]));
    }

    private void finishDrag(boolean save) {
        removeCallbacks(holdGrip);
        if (save && container != null) {
            float[] b = bounds();
            fractionX = b[2] > b[0] ? (getX() - b[0]) / (b[2] - b[0]) : 0;
            fractionY = b[3] > b[1] ? (getY() - b[1]) / (b[3] - b[1]) : 0;
            if (preferences != null) preferences.edit().putFloat("x", fractionX).putFloat("y", fractionY).apply();
        }
        pointerId = -1; dragging = held = false; handle.setPressed(false);
        updateOpacity();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        place();
    }

    public void resetPosition() {
        fractionX = 1; fractionY = 0;
        if (preferences != null) preferences.edit().remove("x").remove("y").apply();
        place();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getParent() instanceof View) {
            container = (View) getParent(); container.addOnLayoutChangeListener(containerLayout);
        }
        post(reposition);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (changed && !dragging) place();
    }
    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE && handle != null && pointerId != -1) finishDrag(false);
    }
    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus && pointerId != -1) finishDrag(false);
    }
    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        post(reposition);
        return super.onApplyWindowInsets(insets);
    }
    @Override protected void onDetachedFromWindow() {
        if (pointerId != -1) finishDrag(false);
        removeCallbacks(reposition);
        if (container != null) container.removeOnLayoutChangeListener(containerLayout);
        container = null;
        super.onDetachedFromWindow();
    }
}
