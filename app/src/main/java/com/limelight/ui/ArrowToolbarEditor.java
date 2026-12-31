package com.limelight.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.limelight.R;

/** Strip ordering, visibility and access to the two layout editors. */
public final class ArrowToolbarEditor {
    private final Context context;
    private final ArrowToolbarSettings settings;
    private final Runnable changed, coverStatus, controllerOptions, coverEditor, profiles;
    public ArrowToolbarEditor(Context context, ArrowToolbarSettings settings, Runnable changed, Runnable coverStatus, Runnable controllerOptions, Runnable coverEditor, Runnable profiles) {
        this.profiles=profiles;
        this.coverEditor=coverEditor;
        this.context=context; this.settings=settings; this.changed=changed; this.coverStatus=coverStatus; this.controllerOptions=controllerOptions;
    }
    public void show() {
        ArrowStyle look=new ArrowStyle(context);
        LinearLayout content=look.layout(true);
        ScrollView scroll=look.scroll(content);
        content.addView(look.text(context.getString(R.string.arrow_toolbar_help),14,ArrowStyle.MUTED));
        look.add(content,look.row(R.drawable.arrow_drag_handle,context.getString(R.string.ar_order),this::order));
        content.addView(look.section(context.getString(R.string.ar_appearance)));
        new ArrowToolbarOrder(context,settings,changed,scroll).sliders(content);
        content.addView(look.section(context.getString(R.string.ar_controls)));
        AlertDialog[] options={null};
        look.add(content,look.row(R.drawable.ar_profiles,context.getString(R.string.ar_profiles),()->leave(options,profiles)));
        look.add(content,look.row(R.drawable.ar_edit,context.getString(R.string.ar_controller_options),()->leave(options,controllerOptions)));
        look.add(content,look.row(R.drawable.ar_rear_edit,context.getString(R.string.ar_cover_editor),()->leave(options,coverEditor)));
        look.add(content,look.row(R.drawable.ar_stats,context.getString(R.string.ar_cover_status),coverStatus));
        options[0]=new AlertDialog.Builder(context).setTitle(R.string.ar_toolbar).setView(scroll)
            .setPositiveButton(R.string.ar_done,null).show();
    }
    private static void leave(AlertDialog[] options,Runnable next) {
        options[0].dismiss();next.run();
    }
    private void order() {
        ArrowStyle look=new ArrowStyle(context);
        LinearLayout tools=look.layout(true);
        ScrollView scroller=look.scroll(tools);
        ArrowToolbarOrder arrangement=new ArrowToolbarOrder(context,settings,changed,scroller);
        tools.addView(look.text(context.getString(R.string.ar_drag),14,ArrowStyle.MUTED));
        tools.addView(look.section(context.getString(R.string.ar_shown)));
        tools.addView(arrangement.items);arrangement.refresh();
        new AlertDialog.Builder(context).setTitle(R.string.ar_order).setView(scroller).setPositiveButton(R.string.ar_done,null).show();
    }
}
