package com.limelight.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

/** Four cards, side by side as space and text size allow. It only knows the choice and saves nothing. */
final class ArrowStartChooser extends ViewGroup {
    private final ArrowStyle look;
    private Runnable changed = () -> {};
    private final LinearLayout[] cards = new LinearLayout[ArrowStart.values().length];
    final ArrowStartPreview[] previews = new ArrowStartPreview[cards.length];
    ArrowStart chosen = ArrowStart.HANDHELD, base = ArrowStart.HANDHELD;
    private int columns;

    ArrowStartChooser(Context context) {
        super(context);
        look = new ArrowStyle(context);
        for (ArrowStart start : ArrowStart.values()) {
            LinearLayout card = look.layout(false), words = look.layout(true);
            card.setTag("start." + start.name());
            card.setPadding(look.dp(8), look.dp(8), look.dp(8), look.dp(8));
            TextView title = look.text(context.getString(start.title), 15, ArrowStyle.TEXT);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setPadding(look.dp(2), look.dp(3), 0, 0);
            TextView help = look.text(context.getString(start.help), 13, ArrowStyle.MUTED);
            help.setPadding(look.dp(2), look.dp(1), 0, look.dp(2));
            words.addView(title);
            words.addView(help);
            card.addView(previews[start.ordinal()] = new ArrowStartPreview(context));
            card.addView(words);
            card.setContentDescription(context.getString(com.limelight.R.string.ar_start_named, title.getText(), help.getText()));
            card.setFocusable(true);
            card.setOnClickListener(v -> choose(start));
            ViewCompat.setAccessibilityDelegate(card, new AccessibilityDelegateCompat() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfoCompat info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName("android.widget.RadioButton");
                    info.setCheckable(true);
                    info.setChecked(start == chosen);
                }
            });
            addView(cards[start.ordinal()] = card);
        }
        refresh();
    }

    ArrowStartChooser show(ArrowProfileMenu.Screens window, Runnable changed) {
        this.changed = changed;
        for (ArrowStart start : ArrowStart.values()) previews[start.ordinal()].of(start, window);
        return this;
    }

    void choose(ArrowStart start) {
        chosen = start;
        refresh();
        changed.run();
    }
    /** What Custom starts from and how much of the screen the video gets, as the pictures show them. */
    void show(ArrowStart base, int percent) {
        this.base = base;
        for (ArrowStartPreview p : previews) p.show(base, percent);
    }
    private void refresh() {
        for (ArrowStart start : ArrowStart.values()) {
            View card = cards[start.ordinal()];
            boolean on = start == chosen;
            card.setSelected(on);
            card.setBackground(look.target(on ? ArrowStyle.ACCENT : ArrowStyle.TILE, ArrowStyle.PANEL));
            LinearLayout words = (LinearLayout) ((LinearLayout) card).getChildAt(1);
            ((TextView) words.getChildAt(0)).setTextColor(on ? ArrowStyle.INK : ArrowStyle.TEXT);
            ((TextView) words.getChildAt(1)).setTextColor(on ? ArrowStyle.INK : ArrowStyle.MUTED);
        }
    }

    private void arrange(int count) {
        if (count == columns) return;
        columns = count;
        for (LinearLayout card : cards) {
            // One below the other, the picture goes beside its words.
            card.setOrientation(count == 1 ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            card.setGravity(count == 1 ? Gravity.CENTER_VERTICAL : Gravity.TOP);
            card.getChildAt(0).setLayoutParams(new LinearLayout.LayoutParams(count == 1 ? look.dp(104) : -1, -2));
            LinearLayout.LayoutParams words = count == 1 ? look.flex() : new LinearLayout.LayoutParams(-1, -2);
            words.setMarginStart(count == 1 ? look.dp(8) : 0);
            card.getChildAt(1).setLayoutParams(words);
        }
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), gap = look.dp(6);
        float space = width / getResources().getDisplayMetrics().density / getResources().getConfiguration().fontScale;
        arrange(space >= 520 ? 4 : space >= 250 ? 2 : 1);
        int each = (width - gap * (columns - 1)) / columns, height = 0;
        for (int row = 0; row < cards.length; row += columns) {
            int tall = 0;
            for (int n = row; n < row + columns; n++) {
                cards[n].measure(MeasureSpec.makeMeasureSpec(each, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                tall = Math.max(tall, cards[n].getMeasuredHeight());
            }
            for (int n = row; n < row + columns; n++)
                cards[n].measure(MeasureSpec.makeMeasureSpec(each, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(tall, MeasureSpec.EXACTLY));
            height += tall + (row > 0 ? gap : 0);
        }
        setMeasuredDimension(width, height);
    }
    @Override protected void onLayout(boolean moved, int l, int t, int r, int b) {
        int gap = look.dp(6), y = 0;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int n = 0; n < cards.length; n++) {
            int column = n % columns, w = cards[n].getMeasuredWidth(), h = cards[n].getMeasuredHeight();
            if (n > 0 && column == 0) y += cards[n - 1].getMeasuredHeight() + gap;
            int x = (rtl ? columns - 1 - column : column) * (w + gap);
            cards[n].layout(x, y, x + w, y + h);
        }
    }
}
