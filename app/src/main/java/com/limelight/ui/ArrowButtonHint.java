package com.limelight.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.limelight.R;

/** Long-press help for navigation icons. Never attach to a grip or a button with a hold action. */
public final class ArrowButtonHint {
    private ArrowButtonHint() {}

    public static void bind(Activity screen, View... buttons) {
        for (View button : buttons) {
            // Keep pointer-hover help. Touch holds are handled inside the app window.
            if (Build.VERSION.SDK_INT >= 26) button.setTooltipText(button.getContentDescription());
            button.setOnLongClickListener(anchor -> {
                show(screen,anchor);
                return true;
            });
        }
    }

    private static void show(Activity screen, View anchor) {
        FrameLayout host = screen.findViewById(android.R.id.content);
        if (!anchor.isShown() || host == null || host.getWidth() == 0 || host.getHeight() == 0) return;
        View previous = host.findViewById(R.id.arrow_button_hint);
        if (previous != null) host.removeView(previous);

        ArrowStyle style = new ArrowStyle(screen);
        TextView label = style.text(anchor.getContentDescription().toString(),15,ArrowStyle.TEXT);
        label.setId(R.id.arrow_button_hint);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setGravity(Gravity.CENTER);
        label.setPadding(style.dp(14),style.dp(9),style.dp(14),style.dp(9));
        GradientDrawable fill = style.shape(ArrowStyle.TILE,12);
        fill.setStroke(style.dp(1),ArrowStyle.ACCENT);
        label.setBackground(fill);
        label.setElevation(style.dp(16));
        label.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        // Stay inside the content insets, even for the rightmost icon on a folded phone.
        int gap = style.dp(10);
        int width = host.getWidth()-host.getPaddingLeft()-host.getPaddingRight();
        int height = host.getHeight()-host.getPaddingTop()-host.getPaddingBottom();
        if (width <= 2*gap || height <= 2*gap) return;
        label.measure(View.MeasureSpec.makeMeasureSpec(width-2*gap,View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(height-2*gap,View.MeasureSpec.AT_MOST));
        int[] start = new int[2], point = new int[2];
        host.getLocationInWindow(start);
        anchor.getLocationInWindow(point);
        int x = point[0]-start[0]-host.getPaddingLeft()+anchor.getWidth()/2;
        int y = point[1]-start[1]-host.getPaddingTop();
        int w = label.getMeasuredWidth(), h = label.getMeasuredHeight();
        int left = Math.max(gap,Math.min(width-w-gap,x-w/2));
        int below = y+anchor.getHeight()+gap;
        int top = below+h+gap <= height ? below : y-h-gap;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w,h,Gravity.START|Gravity.TOP);
        lp.setMarginStart(host.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL ? width-w-left : left);
        lp.topMargin = Math.max(gap,Math.min(height-h-gap,top));
        host.addView(label,lp);

        int timeout = 3000;
        if (Build.VERSION.SDK_INT >= 29) {
            AccessibilityManager accessibility = screen.getSystemService(AccessibilityManager.class);
            if (accessibility != null) timeout = accessibility.getRecommendedTimeoutMillis(timeout,
                    AccessibilityManager.FLAG_CONTENT_TEXT);
        }
        // Remove only this label. A second hold may already have replaced it.
        label.postDelayed(() -> {
            if (label.getParent() == host) host.removeView(label);
        },timeout);
    }
}
