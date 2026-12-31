package com.limelight.grid;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.limelight.PcView;
import com.limelight.R;
import com.limelight.ui.ArrowPcState;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.Collections;
import java.util.Comparator;

public class PcGridAdapter extends GenericGridAdapter<PcView.ComputerObject> {

    public PcGridAdapter(Context context, PreferenceConfiguration prefs) {
        super(context, getLayoutIdForPreferences(prefs));
    }

    private static int getLayoutIdForPreferences(PreferenceConfiguration prefs) {
        return R.layout.pc_grid_item;
    }

    public void updateLayoutWithPreferences(Context context, PreferenceConfiguration prefs) {
        // This will trigger the view to reload with the new layout
        setLayoutId(getLayoutIdForPreferences(prefs));
    }

    public void addComputer(PcView.ComputerObject computer) {
        itemList.add(computer);
        sortList();
    }

    private void sortList() {
        Collections.sort(itemList, new Comparator<PcView.ComputerObject>() {
            @Override
            public int compare(PcView.ComputerObject lhs, PcView.ComputerObject rhs) {
                return lhs.details.name.toLowerCase().compareTo(rhs.details.name.toLowerCase());
            }
        });
    }

    public boolean removeComputer(PcView.ComputerObject computer) {
        return itemList.remove(computer);
    }

    private View measuringCard;
    private int cardMinimum;

    @Override
    public View getView(int i, View convertView, ViewGroup parent) {
        View card = bindCard(i, convertView, parent);
        GridView grid = parent instanceof GridView ? (GridView) parent : null;
        int columns = grid == null ? 1 : grid.getNumColumns();
        // GridView advances by the last card's height, even if a sibling wraps.
        // Measure only this row. Reuse one detached card and reset recycled heights on folds.
        if (convertView == null) cardMinimum = card.getMinimumHeight();
        int height = cardMinimum;
        if (columns > 1 && grid.getColumnWidth() > 0) {
            int start = i - i % columns;
            int end = Math.min(start + columns, getCount());
            for (int j = start; j < end; j++) {
                if (j == i) continue;
                measuringCard = bindCard(j, measuringCard, parent);
                measuringCard.measure(View.MeasureSpec.makeMeasureSpec(grid.getColumnWidth(), View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                height = Math.max(height, measuringCard.getMeasuredHeight());
            }
        }
        card.setMinimumHeight(height);
        return card;
    }

    private View bindCard(int i, View convertView, ViewGroup viewGroup) {
        View card = super.getView(i, convertView, viewGroup);
        // Large text and narrow windows need the full width for the name, so the action moves below.
        float density = context.getResources().getDisplayMetrics().density;
        int width = viewGroup instanceof GridView ? ((GridView) viewGroup).getColumnWidth() : viewGroup.getWidth();
        boolean below = width > 0 && width / density / context.getResources().getConfiguration().fontScale < 300;
        card.findViewById(R.id.pc_action).setVisibility(below ? View.GONE : View.VISIBLE);
        card.findViewById(R.id.pc_action_below).setVisibility(below ? View.VISIBLE : View.GONE);
        return card;
    }

    @Override
    public void populateView(View parentView, ImageView imgView, RelativeLayout gridMask, ProgressBar prgView, TextView txtView, ImageView overlayView, PcView.ComputerObject obj) {
        ArrowPcState state = ArrowPcState.of(obj.details);
        boolean checking = state == ArrowPcState.CHECKING;
        imgView.setImageResource(R.drawable.ar_display);
        imgView.setVisibility(checking ? View.INVISIBLE : View.VISIBLE);
        prgView.setVisibility(checking ? View.VISIBLE : View.INVISIBLE);
        txtView.setText(obj.details.name);

        TextView words = parentView.findViewById(R.id.pc_state);
        words.setText(state.label);
        Drawable dot = androidx.appcompat.content.res.AppCompatResources.getDrawable(context,
                state.online() ? R.drawable.ar_state_on : R.drawable.ar_state_off);
        words.setCompoundDrawablesRelativeWithIntrinsicBounds(checking ? null : dot, null, null, null);

        String action = context.getString(state.action);
        for (int id : new int[]{R.id.pc_action, R.id.pc_action_below}) {
            TextView button = parentView.findViewById(id);
            button.setText(action);
            button.setBackgroundResource(state.online() ? R.drawable.ar_card_primary : R.drawable.ar_card_secondary);
            button.setTextColor(androidx.core.content.ContextCompat.getColor(context,
                    state.online() ? R.color.ar_surface : R.color.ar_text));
        }
        parentView.setContentDescription(context.getString(R.string.ar_pc_described,
                obj.details.name, context.getString(state.label), action));
        View more = parentView.findViewById(R.id.pc_more);
        more.setContentDescription(context.getString(R.string.ar_pc_more, obj.details.name));
        // The same menu as holding the card.
        more.setOnClickListener(v -> parentView.showContextMenu());
    }
}
