package com.limelight.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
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
    private LinearLayout column() {
        LinearLayout layout=new LinearLayout(context); layout.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(20*context.getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad/2,pad,pad/2); return layout;
    }
    public void show() {
        LinearLayout content=column(); ScrollView scroll=new ScrollView(context); scroll.addView(content);
        TextView help=new TextView(context); help.setText(R.string.arrow_toolbar_help);
        content.addView(help);
        Button order=new Button(context);order.setText(R.string.ar_order);content.addView(order);
        order.setOnClickListener(v->{
            LinearLayout tools=column();
            ScrollView scroller=new ScrollView(context);scroller.addView(tools);
            ArrowToolbarOrder arrangement=new ArrowToolbarOrder(context,settings,changed,scroller);
            TextView message=new TextView(context);message.setText(R.string.ar_drag);tools.addView(message);
            TextView pinned=new TextView(context);pinned.setText(R.string.ar_shown);tools.addView(pinned);
            tools.addView(arrangement.items);arrangement.refresh();
            new AlertDialog.Builder(context).setTitle(R.string.ar_order).setView(scroller).setPositiveButton(R.string.ar_done,null).show();
        });
        TextView appearance=new TextView(context);appearance.setText(R.string.ar_appearance);content.addView(appearance);
        new ArrowToolbarOrder(context,settings,changed,scroll).sliders(content);
        Button profilesButton=new Button(context);profilesButton.setText(R.string.ar_profiles);
        content.addView(profilesButton);
        Button layout=new Button(context);layout.setText(R.string.ar_controller_options);
        content.addView(layout);
        Button cover = new Button(context);
        cover.setText(R.string.ar_cover_editor);
        content.addView(cover);
        Button status=new Button(context); status.setText(R.string.ar_cover_status);
        status.setOnClickListener(v->coverStatus.run()); content.addView(status);
        AlertDialog options=new AlertDialog.Builder(context).setTitle(R.string.ar_toolbar).setView(scroll)
            .setPositiveButton(R.string.ar_done,null).show();
        profilesButton.setOnClickListener(v->{options.dismiss();profiles.run();});
        layout.setOnClickListener(v->{options.dismiss();controllerOptions.run();});
        cover.setOnClickListener(v->{options.dismiss();coverEditor.run();});
    }
}
